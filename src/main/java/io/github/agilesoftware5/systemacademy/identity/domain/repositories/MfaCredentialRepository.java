package io.github.agilesoftware5.systemacademy.identity.domain.repositories;

import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.MfaCredential;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface MfaCredentialRepository {

    Optional<MfaCredential> find(UUID userId);

    boolean isEnabled(UUID userId);

    /** Guarda un secreto pendiente (reemplaza otro pendiente). Devuelve false si la cuenta ya tiene el factor activo. */
    boolean savePending(UUID userId, String encryptedSecret, Instant now);

    /** Activa el factor una sola vez y registra el paso usado. */
    boolean enable(UUID userId, long step, Instant now);

    /** Marca un paso de tiempo como usado. Atómico: dos peticiones con el mismo código no pueden ganar las dos. */
    boolean markStepUsed(UUID userId, long step);

    void delete(UUID userId);
}
