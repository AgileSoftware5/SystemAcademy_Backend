package io.github.agilesoftware5.systemacademy.shared.domain.events;

import java.time.Instant;
import java.util.UUID;

public record InstitutionValidatedEvent(UUID institutionId, String institutionName, String ownerFullName, String ownerEmail, Instant validatedAt) {
}
