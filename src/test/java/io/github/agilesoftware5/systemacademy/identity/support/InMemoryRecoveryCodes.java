package io.github.agilesoftware5.systemacademy.identity.support;

import io.github.agilesoftware5.systemacademy.identity.domain.repositories.RecoveryCodeRepository;

import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class InMemoryRecoveryCodes implements RecoveryCodeRepository {

    private final Map<UUID, Set<String>> unused = new HashMap<>();

    @Override
    public void replaceAll(UUID userId, List<String> codeHashes, Instant now) {
        unused.put(userId, new HashSet<>(codeHashes));
    }

    @Override
    public boolean consume(UUID userId, String codeHash, Instant now) {
        var codes = unused.get(userId);
        return codes != null && codes.remove(codeHash);
    }

    @Override
    public int remaining(UUID userId) {
        var codes = unused.get(userId);
        return codes == null ? 0 : codes.size();
    }

    @Override
    public void deleteAll(UUID userId) {
        unused.remove(userId);
    }
}
