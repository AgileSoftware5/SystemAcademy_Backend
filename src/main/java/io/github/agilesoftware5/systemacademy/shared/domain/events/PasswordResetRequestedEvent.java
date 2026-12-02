package io.github.agilesoftware5.systemacademy.shared.domain.events;

import java.time.Instant;
import java.util.UUID;

public record PasswordResetRequestedEvent(UUID userId, UUID tokenId, String email, String fullName, String rawToken, Instant expiresAt) {

    @Override
    public String toString() {
        return "PasswordResetRequestedEvent[userId=" + userId + ", tokenId=" + tokenId + "]";
    }
}
