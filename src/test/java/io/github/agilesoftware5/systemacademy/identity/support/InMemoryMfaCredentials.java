package io.github.agilesoftware5.systemacademy.identity.support;

import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.MfaCredential;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.MfaCredentialRepository;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class InMemoryMfaCredentials implements MfaCredentialRepository {

    private final Map<UUID, MfaCredential> store = new HashMap<>();

    @Override
    public Optional<MfaCredential> find(UUID userId) {
        return Optional.ofNullable(store.get(userId));
    }

    @Override
    public boolean isEnabled(UUID userId) {
        return find(userId).map(MfaCredential::isEnabled).orElse(false);
    }

    @Override
    public boolean savePending(UUID userId, String encryptedSecret, Instant now) {
        if (isEnabled(userId)) {
            return false;
        }
        store.put(userId, new MfaCredential(userId, encryptedSecret, null, -1));
        return true;
    }

    @Override
    public boolean enable(UUID userId, long step, Instant now) {
        var current = store.get(userId);
        if (current == null || current.isEnabled()) {
            return false;
        }
        store.put(userId, new MfaCredential(userId, current.encryptedSecret(), now, step));
        return true;
    }

    @Override
    public boolean markStepUsed(UUID userId, long step) {
        var current = store.get(userId);
        if (current == null || !current.isEnabled() || current.lastUsedStep() >= step) {
            return false;
        }
        store.put(userId, new MfaCredential(userId, current.encryptedSecret(), current.enabledAt(), step));
        return true;
    }

    @Override
    public void delete(UUID userId) {
        store.remove(userId);
    }
}
