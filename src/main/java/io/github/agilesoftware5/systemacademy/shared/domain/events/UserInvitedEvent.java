package io.github.agilesoftware5.systemacademy.shared.domain.events;

import java.time.Instant;
import java.util.UUID;

/** Se creó (o se reenvió) una invitación para definir la contraseña. El token en claro solo viaja en memoria hasta el correo. */
public record UserInvitedEvent(UUID userId, UUID tokenId, String email, String fullName, String inviterLabel, String rawToken, Instant expiresAt) {

    @Override
    public String toString() {
        return "UserInvitedEvent[userId=" + userId + ", tokenId=" + tokenId + "]";
    }
}
