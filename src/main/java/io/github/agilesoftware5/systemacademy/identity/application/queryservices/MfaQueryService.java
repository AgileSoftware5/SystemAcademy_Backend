package io.github.agilesoftware5.systemacademy.identity.application.queryservices;

import java.util.UUID;

public interface MfaQueryService {

    record MfaStatus(boolean enabled, int recoveryCodesLeft) {
    }

    MfaStatus status(UUID userId);
}
