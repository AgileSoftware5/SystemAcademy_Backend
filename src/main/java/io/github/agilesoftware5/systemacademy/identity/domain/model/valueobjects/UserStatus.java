package io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects;

/** Estado de la cuenta, independiente del rol. PENDING_ACTIVATION: invitada, aún sin contraseña. */
public enum UserStatus {
    ACTIVE,
    INACTIVE,
    SUSPENDED,
    PENDING_ACTIVATION
}
