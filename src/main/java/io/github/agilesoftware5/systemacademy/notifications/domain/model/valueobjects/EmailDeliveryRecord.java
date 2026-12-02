package io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects;

import java.time.Instant;
import java.util.UUID;

public record EmailDeliveryRecord(
        UUID id,
        EmailTemplate template,
        String recipient,
        String idempotencyKey,
        DeliveryOutcome outcome,
        Instant createdAt
) {
}
