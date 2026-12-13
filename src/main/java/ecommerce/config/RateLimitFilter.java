package ecommerce.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import ecommerce.dto.GenericResponseDto;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Per-IP limits on the public endpoints that can be abused (password guessing, OTP/SMS flooding,
 * guest-token farming, contact-form spam). Everything else is untouched.
 */
@Component
@RequiredArgsConstructor
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long MIN = 60_000L;

    private final RateLimiter limiter;

    private record Rule(String path, int max, long windowMs) {}

    private static final Rule[] RULES = {
            new Rule("/api/v1/auth/login", 15, MIN),
            new Rule("/api/v1/auth/register", 5, 10 * MIN),
            new Rule("/api/v1/auth/forgot-password", 5, 10 * MIN),
            new Rule("/api/v1/auth/verify-otp", 15, 10 * MIN),
            new Rule("/api/v1/auth/reset-password", 15, 10 * MIN),
            new Rule("/api/v1/auth/guest", 20, MIN),
            new Rule("/api/v1/contact", 5, 10 * MIN),
            new Rule("/api/v1/checkout/coupons", 40, MIN),
    };

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain chain) throws ServletException, IOException {
        if ("POST".equals(request.getMethod()) || request.getRequestURI().startsWith("/api/v1/checkout/coupons")) {
            String uri = request.getRequestURI();
            for (Rule r : RULES) {
                if (uri.startsWith(r.path())) {
                    String key = "ip:" + r.path() + ":" + clientIp(request);
                    if (!limiter.tryAcquire(key, r.max(), r.windowMs())) {
                        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                        response.setHeader("Retry-After", String.valueOf(r.windowMs() / 1000));
                        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                        new ObjectMapper().writeValue(response.getOutputStream(),
                                GenericResponseDto.error("Too Many Requests",
                                        "Too many attempts. Please wait a few minutes and try again.",
                                        HttpStatus.TOO_MANY_REQUESTS.value()));
                        return;
                    }
                    break;
                }
            }
        }
        chain.doFilter(request, response);
    }

    /** Behind Cloudflare the real visitor address is in CF-Connecting-IP. */
    static String clientIp(HttpServletRequest request) {
        String cf = request.getHeader("CF-Connecting-IP");
        if (cf != null && !cf.isBlank()) return cf.trim();
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) return xff.split(",")[0].trim();
        return request.getRemoteAddr();
    }
}
