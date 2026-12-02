package io.github.agilesoftware5.systemacademy.identity.support;

import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.CredentialPurpose;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.CredentialToken;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.CredentialTokenRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class InMemoryCredentialTokens implements CredentialTokenRepository {

    private record Stored(CredentialToken token, Instant usedAt) {
    }

    private final List<Stored> stored = new ArrayList<>();

    @Override
    public void save(CredentialToken token) {
        stored.add(new Stored(token, null));
    }

    @Override
    public Optional<UUID> consume(String tokenHash, CredentialPurpose purpose, Instant now) {
        for (int i = 0; i < stored.size(); i++) {
            var current = stored.get(i);
            var token = current.token();
            if (token.tokenHash().equals(tokenHash) && token.purpose() == purpose && current.usedAt() == null && token.expiresAt().isAfter(now)) {
                stored.set(i, new Stored(token, now));
                return Optional.of(token.userId());
            }
        }
        return Optional.empty();
    }

    @Override
    public int invalidateOutstanding(UUID userId, CredentialPurpose purpose, Instant now) {
        int changed = 0;
        for (int i = 0; i < stored.size(); i++) {
            var current = stored.get(i);
            if (current.token().userId().equals(userId) && current.token().purpose() == purpose && current.usedAt() == null) {
                stored.set(i, new Stored(current.token(), now));
                changed++;
            }
        }
        return changed;
    }

    @Override
    public int countIssuedSince(UUID userId, CredentialPurpose purpose, Instant since) {
        return (int) stored.stream()
                .filter(s -> s.token().userId().equals(userId) && s.token().purpose() == purpose && !s.token().createdAt().isBefore(since))
                .count();
    }

    public long outstanding(UUID userId, CredentialPurpose purpose) {
        return stored.stream().filter(s -> s.token().userId().equals(userId) && s.token().purpose() == purpose && s.usedAt() == null).count();
    }
}
