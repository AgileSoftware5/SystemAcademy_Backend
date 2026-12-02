package io.github.agilesoftware5.systemacademy.identity.domain.services;

import java.util.Optional;
import java.util.UUID;

/** Prueba de que la contraseña ya fue correcta, válida pocos minutos y sin valor como sesión. */
public interface MfaChallengeIssuer {

    String issue(UUID userId);

    Optional<UUID> verify(String challengeToken);
}
