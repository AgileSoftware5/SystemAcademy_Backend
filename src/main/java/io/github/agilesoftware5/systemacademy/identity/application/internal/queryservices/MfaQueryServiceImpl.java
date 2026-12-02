package io.github.agilesoftware5.systemacademy.identity.application.internal.queryservices;

import io.github.agilesoftware5.systemacademy.identity.application.queryservices.MfaQueryService;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.MfaCredentialRepository;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.RecoveryCodeRepository;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class MfaQueryServiceImpl implements MfaQueryService {

    private final MfaCredentialRepository credentials;
    private final RecoveryCodeRepository recoveryCodes;

    public MfaQueryServiceImpl(MfaCredentialRepository credentials, RecoveryCodeRepository recoveryCodes) {
        this.credentials = credentials;
        this.recoveryCodes = recoveryCodes;
    }

    @Override
    public MfaStatus status(UUID userId) {
        boolean enabled = credentials.isEnabled(userId);
        return new MfaStatus(enabled, enabled ? recoveryCodes.remaining(userId) : 0);
    }
}
