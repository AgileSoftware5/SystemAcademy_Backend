package io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects;

import java.time.Instant;
import java.util.UUID;

/** Secreto TOTP de una cuenta, siempre cifrado. Hasta que la persona confirma un código está pendiente y no se exige al iniciar sesión. */
public record MfaCredential(UUID userId, String encryptedSecret, Instant enabledAt, long lastUsedStep) {

    public boolean isEnabled() {
        return enabledAt != null;
    }
}
