package com.parking_service.parking_service.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates unified {@code SP_AUTH} sessions into {@link AccountPrincipal}
 * with {@code ROLE_CUSTOMER}, {@code ROLE_PARKING_OWNER}, or {@code ROLE_ADMIN}.
 */
public class AccountTokenAuthenticationFilter extends OncePerRequestFilter {

    private static final Set<String> ALLOWED_ACCOUNT_TYPES = Set.of("CUSTOMER", "PARKING_OWNER", "ADMIN");

    private final RedisSessionService sessionService;

    public AccountTokenAuthenticationFilter(RedisSessionService sessionService) {
        this.sessionService = sessionService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String token = AuthCookieSupport.resolveToken(request, AuthCookieSupport.AUTH_COOKIE);
        if (token != null) {
            RedisSessionService.AccountSessionData session = sessionService.getSession(token);
            if (session != null && session.accountId() != null && session.accountType() != null) {
                String accountType = session.accountType().trim().toUpperCase(Locale.ROOT);
                if (ALLOWED_ACCOUNT_TYPES.contains(accountType)) {
                    sessionService.touchSession(token, session.accountId());
                    AccountPrincipal principal = new AccountPrincipal(session.accountId(), accountType);
                    UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                            principal,
                            token,
                            List.of(new SimpleGrantedAuthority("ROLE_" + accountType)));
                    auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            }
        }
        filterChain.doFilter(request, response);
    }
}
