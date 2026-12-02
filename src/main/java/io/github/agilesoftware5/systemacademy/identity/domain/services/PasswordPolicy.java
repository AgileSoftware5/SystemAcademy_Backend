package io.github.agilesoftware5.systemacademy.identity.domain.services;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

/** Política de contraseñas nuevas: largo en lugar de reglas de composición, y un tope que respeta el límite de 72 bytes de bcrypt. */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 15;
    public static final int MAX_BYTES = 72;

    private PasswordPolicy() {
    }

    public static Optional<String> violation(String rawPassword) {
        if (rawPassword == null || rawPassword.codePointCount(0, rawPassword.length()) < MIN_LENGTH) {
            return Optional.of("la contraseña debe tener al menos " + MIN_LENGTH + " caracteres");
        }
        if (rawPassword.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            return Optional.of("la contraseña es demasiado larga (máximo " + MAX_BYTES + " bytes)");
        }
        if (rawPassword.isBlank()) {
            return Optional.of("la contraseña no puede estar vacía");
        }
        return Optional.empty();
    }
}
