package io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects;

public enum MfaVerification {
    VALID_TOTP,
    VALID_RECOVERY_CODE,
    INVALID;

    public boolean accepted() {
        return this != INVALID;
    }
}
