package ecommerce.controller.impl;

import org.springframework.security.access.prepost.PreAuthorize;
import ecommerce.config.JwtService;
import ecommerce.controller.UserController;
import ecommerce.dto.GenericResponseDto;
import ecommerce.dto.LoginResponse;
import ecommerce.dto.UserDto;
import ecommerce.dto.auth.ChangePasswordRequest;
import ecommerce.dto.pageResponse.UserResponse;
import ecommerce.service.AuthService;
import ecommerce.service.UserService;
import ecommerce.service.impl.TokenBlacklistService;
import ecommerce.utils.TokenUtil;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/user")
@RequiredArgsConstructor
public class UserControllerImpl implements UserController {

    @org.springframework.beans.factory.annotation.Value("${app.cookie-secure:true}")
    private boolean cookieSecure;

    private final UserService userService;
    private final JwtService jwtService;
    private final TokenBlacklistService tokenBlacklistService;
    private final AuthService authService;

    @Override
    @PreAuthorize("@perm.has(authentication, 2)")
    @PostMapping("/add")
    public ResponseEntity<?> add(@Valid @RequestBody UserDto userDto) {

        UserDto user = userService.add(userDto);
        return new ResponseEntity<>(user, HttpStatus.CREATED);
    }

    @Override
    @GetMapping("/get")
    public ResponseEntity<?> getById(HttpServletRequest servletRequest) {
        UserDto user = userService.getById(servletRequest);
        return new ResponseEntity<>(GenericResponseDto.success("Fetch successfully", user, HttpStatus.OK.value()), HttpStatus.OK);
    }

    @Override
    @PreAuthorize("@perm.has(authentication, 1)")
    @GetMapping("/get/all")
    public ResponseEntity<?> getAll(@RequestParam(defaultValue = "0") int pageNo,
                                    @RequestParam(defaultValue = "10") int pageSize,
                                    @RequestParam(defaultValue = "id") String sortBy) {

        UserResponse  response = userService.getAll(pageNo, pageSize, sortBy);
        return new ResponseEntity<>(response, HttpStatus.OK);
    }

    @Override
    @PutMapping("/update")
    public ResponseEntity<?> update(@RequestBody @Valid UserDto userDto, HttpServletRequest servletRequest) {
        UserDto updateUser = userService.update(userDto, servletRequest);
        return new ResponseEntity<>(GenericResponseDto.success("Account updated successfully", updateUser, HttpStatus.OK.value()), HttpStatus.OK);
    }

    @Override
    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(@Valid @RequestBody ChangePasswordRequest request, HttpServletRequest servletRequest) {
        userService.changePassword(request, servletRequest);
        return new ResponseEntity<>(GenericResponseDto.success("Password changed successfully.", null, HttpStatus.OK.value()), HttpStatus.OK);
    }

    @Override
    @GetMapping("/password-status")
    public ResponseEntity<?> passwordStatus(HttpServletRequest servletRequest) {
        boolean hasPassword = userService.hasOwnPassword(servletRequest);
        return new ResponseEntity<>(GenericResponseDto.success("Password status fetched.", Map.of("hasPassword", hasPassword), HttpStatus.OK.value()), HttpStatus.OK);
    }

    @Override
    @PreAuthorize("@perm.has(authentication, 1)")
    @GetMapping("/search")
    public ResponseEntity<?> search(@RequestParam(defaultValue = "0") int pageNo,
                                    @RequestParam(defaultValue = "10") int pageSize,
                                    @RequestParam(defaultValue = "id") String sortBy,
                                    @RequestParam(defaultValue = "") String query) {

        UserResponse user = userService.search(pageNo, pageSize, sortBy, query);
        return new ResponseEntity<>(user, HttpStatus.OK);
    }

    @PostMapping("/logout")
    @Override
    public ResponseEntity<?> logout(HttpServletRequest request, HttpServletResponse servletResponse) {
        String token = null;
        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if ("accessToken".equals(cookie.getName())) {
                    token = cookie.getValue();
                    break;
                }
            }
        }

        if (token != null && token.startsWith("Bearer ")) {
            String jwt = token.substring(7);
            String jti = jwtService.extractJti(jwt);
            tokenBlacklistService.blacklistToken(jti);
            return new ResponseEntity<>(GenericResponseDto.success("Successfully logged out.", null, HttpStatus.OK.value()), HttpStatus.OK);
        }

        ResponseCookie cleanAccess = ResponseCookie.from("accessToken", "")
                .httpOnly(true).secure(cookieSecure).path("/").maxAge(0).build();

        ResponseCookie cleanRefresh = ResponseCookie.from("refreshToken", "")
                .httpOnly(true).secure(cookieSecure).path("/api/v1/user/refreshAccessToken").maxAge(0).build();

        // Add "Set-Cookie" headers to the response
        servletResponse.addHeader(HttpHeaders.SET_COOKIE, cleanAccess.toString());
        servletResponse.addHeader(HttpHeaders.SET_COOKIE, cleanRefresh.toString());
        return new ResponseEntity<>(GenericResponseDto.error("Forbidden", "Access token required.", HttpStatus.FORBIDDEN.value()), HttpStatus.FORBIDDEN);
    }

    @PostMapping("/refreshAccessToken")
    public ResponseEntity<?> refreshToken(
            HttpServletRequest request, HttpServletResponse servletResponse
    ) {
        LoginResponse response = authService.refreshToken(request, servletResponse);
        if (response == null) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(null);
        }
        return new ResponseEntity<>(GenericResponseDto.success("Access token generated", response, HttpStatus.OK.value()), HttpStatus.OK);
    }
}
