package io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects;

import java.time.Duration;

public enum CredentialPurpose {
    ACTIVATION(Duration.ofDays(7)),
    PASSWORD_RESET(Duration.ofMinutes(30));

    private final Duration validity;

    CredentialPurpose(Duration validity) {
        this.validity = validity;
    }

    public Duration validity() {
        return validity;
    }
}
