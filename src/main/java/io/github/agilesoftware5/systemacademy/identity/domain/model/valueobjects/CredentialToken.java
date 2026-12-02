package io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Token de un solo uso para activar la cuenta o restablecer la contraseña. Solo existe su hash, nunca el valor en claro. */
public record CredentialToken(UUID id, UUID userId, CredentialPurpose purpose, String tokenHash, Instant expiresAt, Instant createdAt) {

    public CredentialToken {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(purpose, "purpose");
        Objects.requireNonNull(expiresAt, "expiresAt");
        Objects.requireNonNull(createdAt, "createdAt");
        if (tokenHash == null || tokenHash.length() != 64) {
            throw new IllegalArgumentException("tokenHash debe ser un SHA-256 en hexadecimal");
        }
    }

    public static CredentialToken issue(UUID userId, CredentialPurpose purpose, String tokenHash, Instant now) {
        return new CredentialToken(UUID.randomUUID(), userId, purpose, tokenHash, now.plus(purpose.validity()), now);
    }
}
