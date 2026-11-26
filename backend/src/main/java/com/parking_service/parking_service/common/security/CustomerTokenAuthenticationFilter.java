package com.parking_service.parking_service.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates {@code /api/v1/customer/**} requests using {@code SP_CUST_AUTH} tokens in Redis.
 */
@RequiredArgsConstructor
public class CustomerTokenAuthenticationFilter extends OncePerRequestFilter {

    private final RedisSessionService sessionService;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = AuthCookieSupport.resolveToken(request, AuthCookieSupport.CUST_AUTH_COOKIE);
        Integer customerId = token == null ? null : sessionService.getCustomerIdByToken(token);
        if (token != null && customerId != null && customerId > 0) {
            sessionService.touchCustomerSession(token, customerId);
            CustomerPrincipal principal = new CustomerPrincipal(customerId, token);
            UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                    principal,
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER")));
            SecurityContextHolder.getContext().setAuthentication(auth);
        }

        filterChain.doFilter(request, response);
    }
}
