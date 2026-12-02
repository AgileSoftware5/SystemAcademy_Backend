package io.github.agilesoftware5.systemacademy.identity.domain.repositories;

import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.CredentialPurpose;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.CredentialToken;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface CredentialTokenRepository {

    void save(CredentialToken token);

    /** Consume el token de forma atómica: solo una petición puede usarlo, y solo si no venció. Devuelve el usuario dueño. */
    Optional<UUID> consume(String tokenHash, CredentialPurpose purpose, Instant now);

    /** Anula los tokens aún sin usar de un usuario para un propósito, al emitir uno nuevo. */
    int invalidateOutstanding(UUID userId, CredentialPurpose purpose, Instant now);

    int countIssuedSince(UUID userId, CredentialPurpose purpose, Instant since);
}
