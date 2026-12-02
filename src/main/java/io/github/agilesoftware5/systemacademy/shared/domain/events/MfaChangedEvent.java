package io.github.agilesoftware5.systemacademy.shared.domain.events;

import java.time.Instant;
import java.util.UUID;

/** La verificación en dos pasos se activó o se desactivó en una cuenta. */
public record MfaChangedEvent(UUID userId, String email, String fullName, boolean enabled, Instant changedAt) {
}
