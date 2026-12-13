package ecommerce.service.impl;

import ecommerce.config.JwtService;
import ecommerce.config.RateLimiter;
import ecommerce.dto.*;
import ecommerce.entity.Role;
import ecommerce.entity.User;
import ecommerce.exceptionHandling.BadRequestException;
import ecommerce.exceptionHandling.ForbiddenException;
import ecommerce.exceptionHandling.UnauthorizedException;
import ecommerce.repository.UserRepository;
import ecommerce.service.ActivityService;
import ecommerce.service.AuthService;
import ecommerce.utils.ContactValidator;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;
import java.security.SecureRandom;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private final PasswordEncoder passwordEncoder;
    private final UserRepository userRepository;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final EmailService emailService;
    private final SmsService smsService;
    private final ActivityService activityService;
    private final RateLimiter rateLimiter;

    @org.springframework.beans.factory.annotation.Value("${app.cookie-secure:true}")
    private boolean cookieSecure;

    private static final SecureRandom OTP_RANDOM = new SecureRandom();
    private static final long TEN_MIN = 10 * 60_000L;
    private static final long FIFTEEN_MIN = 15 * 60_000L;

    @Override
    public RegistrationResponseDto register(RegistrationRequestDto requestDto) {
        ContactValidator.ContactType type = ContactValidator.identifyContactType(requestDto.getEmailOrPhone());

        // 1. Check if user already exists (Active or Unverified)
        Optional<User> existingUserOpt = userRepository.findByEmailOrPhone(requestDto.getEmailOrPhone(), requestDto.getEmailOrPhone());

        User user;
        if (existingUserOpt.isPresent()) {
            user = existingUserOpt.get();
            if (user.getStatus()) {
                // User exists and is already verified
                throw new BadRequestException("This email or phone number already exists.");
            }
            // If user exists but status is false, we just reuse the entity and generate a new OTP
        } else {
            user = new User();
        }

        // 2. Set user details
        user.setName(requestDto.getName());
        user.setPassword(passwordEncoder.encode(requestDto.getPassword()));

        user.getRoles().clear();
        user.getRoles().add(Role.USER);
        user.setStatus(false); // Make sure they are unverified

        switch (type) {
            case EMAIL:
                user.setEmail(requestDto.getEmailOrPhone());
                break;
            case PHONE:
                user.setPhone(requestDto.getEmailOrPhone());
                break;
            case INVALID:
                throw new BadRequestException("Invalid email or phone number format");
        }

        // 3. Generate and set OTP (max 3 codes per contact per 10 minutes: stops SMS/email flooding)
        limitOtpSend(requestDto.getEmailOrPhone());
        String otp = generateOtp();
        user.setOtp(otp);
        user.setOtpExpiry(LocalDateTime.now().plusMinutes(5)); // OTP valid for 5 minutes

        userRepository.save(user);
        activityService.logActivity(user.getId(), "User registered and OTP sent");

        String emailOrPhone = requestDto.getEmailOrPhone();

        if (emailOrPhone.contains("@")) {
            // It's an email
            emailService.sendOtpEmail(emailOrPhone, otp);
        } else {
            // It's a phone number
            smsService.sendOtpSms(emailOrPhone, otp);
        }

        return new RegistrationResponseDto("OTP sent to your contact method.");
    }

    public LoginResponse login(LoginRequest authenticationRequest, HttpServletResponse servletResponse) {

        var user = userRepository.findByEmailOrPhoneAndStatusIsTrue(authenticationRequest.getEmailOrPhone(), authenticationRequest.getEmailOrPhone()).orElseThrow(()->
                new BadRequestException("No account found. Please register first."));

        String failKey = "login-fail:" + normalize(authenticationRequest.getEmailOrPhone());
        if (rateLimiter.count(failKey, FIFTEEN_MIN) >= 8) {
            throw new BadRequestException("Too many failed attempts. Please wait 15 minutes or reset your password.");
        }

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            authenticationRequest.getEmailOrPhone(),
                            authenticationRequest.getPassword()
                    )
            );
        } catch (AuthenticationException e) {
            rateLimiter.record(failKey);
            throw e;
        }
        rateLimiter.clear(failKey);
        String userRole = authentication.getAuthorities().iterator().next().getAuthority();
        String name = authentication.getName();

        var jwtToken = jwtService.generateToken(user);
        var refreshToken = jwtService.generateRefreshToken(user);

        // C. Create HttpOnly Cookies
        // Access Token: Short lived (e.g., 15 mins), available to all paths ("/")
        ResponseCookie accessCookie = ResponseCookie.from("accessToken", jwtToken)
                .httpOnly(true)
                .secure(cookieSecure)
                .path("/")
                .maxAge(60 * 60) // 60 minutes
                .sameSite("Strict")
                .build();

        // Refresh Token: Long lived (e.g., 7 days), specific path only
        ResponseCookie refreshCookie = ResponseCookie.from("refreshToken", refreshToken)
                .httpOnly(true)
                .secure(cookieSecure)
                .path("/api/v1/user/refreshAccessToken") // Only sent to refresh endpoint
                .maxAge(28 * 24 * 60 * 60) // 28 days
                .sameSite("Strict")
                .build();

        // D. Add Cookies to Headers
        servletResponse.addHeader(HttpHeaders.SET_COOKIE, accessCookie.toString());
        servletResponse.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.toString());

        activityService.logActivity(user.getId(), "User logged in successfully");
        return LoginResponse.builder()
                .name(name)
                .role(userRole)
                .build();
    }

    @Override
    public LoginResponse refreshToken(HttpServletRequest request, HttpServletResponse servletResponse) {

        String refreshToken = null;

        if (request.getCookies() != null) {
            for (jakarta.servlet.http.Cookie cookie : request.getCookies()) {
                if ("refreshToken".equals(cookie.getName())) {
                    refreshToken = cookie.getValue();
                    break;
                }
            }
        }

        // If cookie is missing, throw exception
        if (refreshToken == null) {
            throw new UnauthorizedException("Refresh Token is missing from Cookies");
        }

        // --- 2. EXISTING LOGIC (Validate & Generate) ---
        final String username;
        try {
            username = jwtService.extractUsername(refreshToken);
        } catch (io.jsonwebtoken.JwtException | IllegalArgumentException e) {
            // old/forged/expired token (for example signed with the previous key): ask the client to log in again
            throw new UnauthorizedException("Session expired. Please log in again.");
        }

        if (username != null) {
            var userDetails = this.userRepository.findByEmailOrPhone(username, username)
                    .orElseThrow(() -> new BadRequestException("User not found"));

            if (jwtService.isTokenValid(refreshToken, userDetails)) {
                // Generate NEW Access Token
                var newAccessToken = jwtService.generateToken(userDetails);

                // --- 3. SET NEW ACCESS TOKEN COOKIE ---
                ResponseCookie newAccessCookie = ResponseCookie.from("accessToken", newAccessToken)
                        .httpOnly(true)
                        .secure(cookieSecure)
                        .path("/")
                        .maxAge(60 * 60) // 60 minutes
                        .sameSite("Strict")
                        .build();

                servletResponse.addHeader(HttpHeaders.SET_COOKIE, newAccessCookie.toString());

                // Return empty response (Browser has the cookie now)
                return LoginResponse.builder()
                        .name(userDetails.getName())
                        .role(userDetails.getRoles().iterator().next().name())
                        .build();

            } else {
                throw new ForbiddenException("Invalid Refresh Token");
            }
        } else {
            throw new BadRequestException("Invalid Token Claims");
        }
    }

    private String generateOtp() {
        // SecureRandom: a normal Random can be predicted from earlier codes.
        return String.valueOf(100000 + OTP_RANDOM.nextInt(900000));
    }

    private static String normalize(String v) {
        return v == null ? "" : v.trim().toLowerCase();
    }

    /** At most 3 OTP messages per contact per 10 minutes. */
    private void limitOtpSend(String contact) {
        if (!rateLimiter.tryAcquire("otp-send:" + normalize(contact), 3, TEN_MIN)) {
            throw new BadRequestException("Too many codes requested. Please wait 10 minutes and try again.");
        }
    }

    /** At most 5 code guesses per contact per 10 minutes; after that the current code is thrown away. */
    private void guardOtpAttempts(User user, String contact) {
        if (!rateLimiter.tryAcquire("otp-verify:" + normalize(contact), 5, TEN_MIN)) {
            user.setOtp(null);
            user.setOtpExpiry(null);
            userRepository.save(user);
            throw new BadRequestException("Too many wrong attempts. Please request a new code in a few minutes.");
        }
    }

    public String verifyRegistrationOtp(VerifyOtpRequest request) {
        // 1. Find the user
        User user = userRepository.findByEmailOrPhone(request.getEmailOrPhone(), request.getEmailOrPhone())
                .orElseThrow(() -> new BadRequestException("User not found."));

        // 2. Check if already verified
        if (user.getStatus()) {
            throw new BadRequestException("Account is already verified. Please login.");
        }

        guardOtpAttempts(user, request.getEmailOrPhone());

        // 3. Check OTP match
        if (user.getOtp() == null || !user.getOtp().equals(request.getOtp())) {
            throw new BadRequestException("Invalid OTP.");
        }

        // 4. Check OTP expiry
        if (user.getOtpExpiry().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("OTP has expired. Please request a new one.");
        }

        // 5. Verification Success: Activate user and clear OTP
        user.setStatus(true);
        user.setOtp(null);
        user.setOtpExpiry(null);
        userRepository.save(user);

        return "Account verified successfully.";
    }

    @Override
    public String forgotPassword(String emailOrPhone) {
        // Find the user
        Optional<User> userOptional = userRepository.findByEmailOrPhone(emailOrPhone, emailOrPhone);
        if (userOptional.isEmpty()) {
            throw new BadRequestException("Account not found with this email or phone.");
        }

        limitOtpSend(emailOrPhone);
        User user = userOptional.get();
        // Generate a new 6-digit OTP (assuming you have a generateOtp() helper method)
        String generatedOtp = generateOtp();

        // Save OTP to user (adjust field names based on your User entity)
        user.setOtp(generatedOtp);
        user.setOtpExpiry(LocalDateTime.now().plusMinutes(5)); // OTP valid for 5 minutes
        userRepository.save(user);

        // Send the OTP
        if (emailOrPhone.contains("@")) {
            emailService.sendOtpEmail(emailOrPhone, generatedOtp);
        } else {
            smsService.sendOtpSms(emailOrPhone, generatedOtp);
        }

        activityService.logActivity(user.getId(), "Password reset OTP sent");
        return "OTP sent to your email or phone.";
    }

    // 2. Verify OTP and Reset Password
    @Override
    public String resetPassword(String emailOrPhone, String otp, String newPassword) {
        User user = userRepository.findByEmailOrPhone(emailOrPhone, emailOrPhone)
                .orElseThrow(() -> new BadRequestException("Account not found."));

        guardOtpAttempts(user, emailOrPhone);

        // Verify OTP
        if (user.getOtp() == null || !user.getOtp().equals(otp) || user.getOtpExpiry() == null || user.getOtpExpiry().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Invalid or expired OTP.");
        }

        // Encode and set the new password
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setPasswordSetByUser(true);

        // Clear the OTP so it can't be used again
        user.setOtp(null);
        user.setOtpExpiry(null);
        userRepository.save(user);

        activityService.logActivity(user.getId(), "Password reset successfully");
        return "Password reset successfully. You can now login.";
    }

    @Override
    public LoginResponse generateGuestToken(HttpServletResponse servletResponse) {
        User guestUser = new User();

        String uniqueId = UUID.randomUUID().toString();
        String guestEmail = "guest_" + uniqueId + "@beautyhaat.internal";
        guestUser.setEmail(guestEmail);

        guestUser.setName("Guest");

        // 3. SATISFY @NotNull & @Pattern on Password
        // This raw string explicitly satisfies: 1 Upper, 1 Lower, 1 Number, 1 Special (#), and min-length 8
        String rawPatternCompliantPassword = "Guest123#" + uniqueId.substring(0, 5);
        guestUser.setPassword(passwordEncoder.encode(rawPatternCompliantPassword));

        // 4. Set Roles and Status
        guestUser.getRoles().add(Role.GUEST);
        guestUser.setStatus(false); // Remains unverified/guest

        // Leave phone, gender, dob as null (since they don't have @NotNull guards)
        userRepository.save(guestUser);

        // 5. Generate JWT tokens using the valid email string as the subject
        var jwtToken = jwtService.generateToken(guestUser);
        var refreshToken = jwtService.generateRefreshToken(guestUser);

        // 6. Create HttpOnly Cookies
        ResponseCookie accessCookie = ResponseCookie.from("accessToken", jwtToken)
                .httpOnly(true)
                .secure(cookieSecure)
                .path("/")
                .maxAge(60 * 60) //60 minutes
                .sameSite("Strict")
                .build();

        ResponseCookie refreshCookie = ResponseCookie.from("refreshToken", refreshToken)
                .httpOnly(true)
                .secure(cookieSecure)
                .path("/api/v1/user/refreshAccessToken")
                .maxAge(28 * 24 * 60 * 60) //28 days
                .sameSite("Strict")
                .build();

        servletResponse.addHeader(HttpHeaders.SET_COOKIE, accessCookie.toString());
        servletResponse.addHeader(HttpHeaders.SET_COOKIE, refreshCookie.toString());

        return LoginResponse.builder()
                .name(guestUser.getName())
                .role(Role.GUEST.name())
                .build();
    }

}
