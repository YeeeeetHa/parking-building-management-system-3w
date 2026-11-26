package com.parking_service.parking_service.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates staff/internal {@code /api/v1/**} requests using {@code SP_AUTH} tokens in Redis.
 */
@RequiredArgsConstructor
public class StaffTokenAuthenticationFilter extends OncePerRequestFilter {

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

        String token = AuthCookieSupport.resolveToken(request, AuthCookieSupport.STAFF_AUTH_COOKIE);
        RedisSessionService.StaffSessionData session = token == null ? null : sessionService.getStaffSession(token);
        if (token != null && session != null) {
            sessionService.touchStaffSession(token, session.staffId());
            String upperRole = session.role() == null
                    ? "STAFF"
                    : session.role().trim().toUpperCase(Locale.ROOT);
            StaffPrincipal principal = new StaffPrincipal(session.staffId(), upperRole, token);
            UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                    principal,
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + upperRole)));
            SecurityContextHolder.getContext().setAuthentication(auth);
        }

        filterChain.doFilter(request, response);
    }
}
