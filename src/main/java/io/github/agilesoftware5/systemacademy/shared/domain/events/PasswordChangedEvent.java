package io.github.agilesoftware5.systemacademy.shared.domain.events;

import java.time.Instant;
import java.util.UUID;

public record PasswordChangedEvent(UUID userId, String email, String fullName, Instant changedAt) {
}
