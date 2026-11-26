package com.parking_service.parking_service.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.junit.jupiter.api.Test;

class LegacyCompatiblePasswordEncoderTest {

    private final LegacyCompatiblePasswordEncoder encoder = new LegacyCompatiblePasswordEncoder();

    @Test
    void encodesWithBcryptAndDoesNotNeedUpgrade() {
        String encoded = encoder.encode("SecretPass123!");
        assertThat(encoded).startsWith("$2");
        assertThat(encoder.matches("SecretPass123!", encoded)).isTrue();
        assertThat(encoder.matches("WrongPass", encoded)).isFalse();
        assertThat(encoder.upgradeEncoding(encoded)).isFalse();
    }

    @Test
    void verifiesLegacyPbkdf2AndFlagsUpgrade() throws Exception {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        PBEKeySpec spec = new PBEKeySpec("Admin@123".toCharArray(), salt, 120_000, 256);
        byte[] derived = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        String legacyHash = "PBKDF2$120000$"
                + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(derived);

        assertThat(encoder.matches("Admin@123", legacyHash)).isTrue();
        assertThat(encoder.matches("wrong", legacyHash)).isFalse();
        assertThat(encoder.upgradeEncoding(legacyHash)).isTrue();
    }

    @Test
    void verifiesLegacySha256HexAndPlaintextSeedPasswords() throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] digest = md.digest("legacy123".getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte b : digest) {
            hex.append(String.format("%02X", b));
        }

        assertThat(encoder.matches("legacy123", hex.toString())).isTrue();
        assertThat(encoder.upgradeEncoding(hex.toString())).isTrue();

        assertThat(encoder.matches("987654", "987654")).isTrue();
        assertThat(encoder.matches("987655", "987654")).isFalse();
        assertThat(encoder.upgradeEncoding("987654")).isTrue();
    }
}
