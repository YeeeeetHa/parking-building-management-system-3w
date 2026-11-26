package com.parking_service.parking_service.common.security;

import com.parking_service.parking_service.common.config.AppProperties;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/**
 * Verifies Google Identity Services RS256 ID tokens using Spring Security OAuth2 JOSE {@link NimbusJwtDecoder}.
 */
@Service
@RequiredArgsConstructor
public class GoogleIdTokenService {

    private static final String GOOGLE_CERTS_URI = "https://www.googleapis.com/oauth2/v3/certs";

    private final AppProperties appProperties;

    private volatile JwtDecoder decoder;

    public String configuredClientId() {
        String id = appProperties.getGoogle().getClientId();
        return id == null ? "" : id.trim();
    }

    public String verifyAndExtractEmail(String idToken, String expectedNonce) {
        String clientId = configuredClientId();
        if (clientId.isEmpty()) {
            throw new IllegalStateException("Google sign-in is not configured.");
        }
        if (idToken == null || idToken.trim().isEmpty() || idToken.length() > 10_000) {
            throw new SecurityException("Invalid Google credential.");
        }
        Jwt jwt;
        try {
            jwt = getOrCreateDecoder(clientId).decode(idToken.trim());
        } catch (JwtException ex) {
            throw new SecurityException("Google credential verification failed: " + ex.getMessage(), ex);
        }

        if (expectedNonce != null && !expectedNonce.trim().isEmpty()) {
            String tokenNonce = jwt.getClaimAsString("nonce");
            if (!expectedNonce.trim().equals(tokenNonce)) {
                throw new SecurityException("Google credential nonce does not match anticipated state.");
            }
        }

        String email = jwt.getClaimAsString("email");
        if (email == null || email.trim().isEmpty()) {
            throw new SecurityException("Google credential email claim is missing.");
        }
        return email.trim();
    }

    private JwtDecoder getOrCreateDecoder(String clientId) {
        JwtDecoder current = this.decoder;
        if (current != null) {
            return current;
        }
        NimbusJwtDecoder nimbus = NimbusJwtDecoder.withJwkSetUri(GOOGLE_CERTS_URI).build();
        OAuth2TokenValidator<Jwt> validator = new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(),
                jwt -> validateGoogleClaims(jwt, clientId));
        nimbus.setJwtValidator(validator);
        this.decoder = nimbus;
        return nimbus;
    }

    private OAuth2TokenValidatorResult validateGoogleClaims(Jwt jwt, String clientId) {
        String issuer = jwt.getIssuer() != null ? jwt.getIssuer().toString() : jwt.getClaimAsString("iss");
        List<String> audience = jwt.getAudience();
        Boolean emailVerified = jwt.getClaimAsBoolean("email_verified");
        String email = jwt.getClaimAsString("email");

        boolean validIssuer = "https://accounts.google.com".equals(issuer) || "accounts.google.com".equals(issuer);
        boolean validAudience = audience != null && audience.contains(clientId);
        boolean verified = Boolean.TRUE.equals(emailVerified) && email != null && !email.isBlank();

        if (!validIssuer || !validAudience || !verified) {
            return OAuth2TokenValidatorResult.failure(
                    new OAuth2Error("invalid_token", "Google credential claims are invalid", null));
        }
        return OAuth2TokenValidatorResult.success();
    }
}
