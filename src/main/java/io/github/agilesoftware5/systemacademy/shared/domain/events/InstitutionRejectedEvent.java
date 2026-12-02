package io.github.agilesoftware5.systemacademy.shared.domain.events;

import java.time.Instant;
import java.util.UUID;

public record InstitutionRejectedEvent(UUID institutionId, String institutionName, String ownerFullName, String ownerEmail, String reason, Instant decidedAt) {
}
