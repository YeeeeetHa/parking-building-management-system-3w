package com.parking_service.parking_service.common.config;

import com.parking_service.parking_service.common.security.CustomerTokenAuthenticationFilter;
import com.parking_service.parking_service.common.security.RedisSessionService;
import com.parking_service.parking_service.common.security.StaffTokenAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Dual-realm Spring Security configuration preserving legacy public, customer, and staff boundaries.
 */
@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private static final String UNAUTHORIZED_JSON =
            "{\"success\":false,\"message\":\"Unauthorized\"}";
    private static final String FORBIDDEN_JSON =
            "{\"success\":false,\"error\":\"FORBIDDEN\",\"message\":\"You do not have permission to access this resource\"}";

    private final RedisSessionService sessionService;
    private final AppProperties appProperties;

    @Bean
    @Order(1)
    public SecurityFilterChain publicAndAuthFilterChain(HttpSecurity http) throws Exception {
        return baseConfig(http)
                .securityMatcher("/api/v1/auth/**", "/api/v1/public/**", "/uploads/**")
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain customerPortalFilterChain(HttpSecurity http) throws Exception {
        return baseConfig(http)
                .securityMatcher("/api/v1/customer/**")
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .anyRequest().hasRole("CUSTOMER"))
                .addFilterBefore(
                        new CustomerTokenAuthenticationFilter(sessionService),
                        UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) -> writeJson(res, 401, UNAUTHORIZED_JSON))
                        .accessDeniedHandler((req, res, e) -> writeJson(res, 403, FORBIDDEN_JSON)))
                .build();
    }

    @Bean
    @Order(3)
    public SecurityFilterChain staffApiFilterChain(HttpSecurity http) throws Exception {
        return baseConfig(http)
                .securityMatcher("/api/v1/**")
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(
                        new StaffTokenAuthenticationFilter(sessionService),
                        UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) -> writeJson(res, 401, UNAUTHORIZED_JSON))
                        .accessDeniedHandler((req, res, e) -> writeJson(res, 403, FORBIDDEN_JSON)))
                .build();
    }

    private HttpSecurity baseConfig(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable);
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        List<String> origins = appProperties.getCors().getAllowedOrigins();
        config.setAllowedOriginPatterns(origins == null || origins.isEmpty()
                ? List.of("http://localhost:5173")
                : origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    private static void writeJson(HttpServletResponse response, int status, String json) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(json);
    }
}
