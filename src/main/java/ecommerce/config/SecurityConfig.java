package ecommerce.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.LogoutConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthFilter;
    private final AuthenticationProvider authenticationProvider;

    @org.springframework.beans.factory.annotation.Value("${app.cors.allowed-origins:https://beautyhaat.com}")
    private String allowedOrigins;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .logout(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/v1/auth/**",
                                "/api/v1/location/**",
                                "/api/v1/home/**",
                                "/api/v1/user/refreshAccessToken",
                                "/api/v1/webhooks/**",
                                // Spring forwards every error (404 unknown URL, failures) to /error. While /error
                                // required a login, anonymous visitors, Googlebot and the SEO worker saw an empty
                                // "403 Forbidden" instead of the real 404/500. Boot only exposes the status here
                                // (no message or stack trace), so it is safe to leave public.
                                "/error").permitAll()
                        .requestMatchers(HttpMethod.GET,
                                "/api/v1/product/categories",
                                "/api/v1/product/search",
                                "/api/v1/product/subCategory/{categoryId}",
                                "/api/v1/product/brand",
                                "/api/v1/product/brandMenu",
                                "/api/v1/product/tag",
                                "/api/v1/product/filters",
                                "/api/v1/product/newestArrivals",
                                "/api/v1/product/detail/{productId}",
                                "/api/v1/product/detail/slug/{slug}",
                                "/api/v1/product/similar/{productId}",
                                "/api/v1/product/also-viewed/{productId}",
                                "/api/v1/product/recommended",
                                "/api/v1/review/product/{productId}",
                                "/api/v1/frequently-bought/get/product/{productId}",
                                "/sitemap.xml", "/robots.txt").permitAll()
                        .anyRequest().authenticated()
                )
                .sessionManagement(sess -> sess.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authenticationProvider(authenticationProvider)
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        // IMPORTANT: Set this to the origin of your frontend application
        configuration.setAllowedOrigins(java.util.Arrays.stream(allowedOrigins.split(",")).map(String::trim).filter(o -> !o.isEmpty()).toList());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Auth-Token"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
