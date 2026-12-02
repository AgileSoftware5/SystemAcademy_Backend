package io.github.agilesoftware5.systemacademy.identity.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.Base64;

@ConfigurationProperties(prefix = "app.mfa")
public record MfaProperties(
        String encryptionKey,
        @DefaultValue("Criteria") String issuer,
        @DefaultValue("5") int challengeMinutes
) {

    public MfaProperties {
        if (encryptionKey == null || encryptionKey.isBlank()) {
            throw new IllegalStateException("MFA_ENCRYPTION_KEY es obligatoria (32 bytes en base64)");
        }
        try {
            if (Base64.getDecoder().decode(encryptionKey.trim()).length != 32) {
                throw new IllegalStateException("MFA_ENCRYPTION_KEY debe ser de 32 bytes en base64");
            }
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("MFA_ENCRYPTION_KEY no es base64 válido", ex);
        }
        if (challengeMinutes < 1) {
            throw new IllegalStateException("app.mfa.challenge-minutes debe ser al menos 1");
        }
    }

    public byte[] keyBytes() {
        return Base64.getDecoder().decode(encryptionKey.trim());
    }
}
