package io.github.agilesoftware5.systemacademy.identity.domain.repositories;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface RecoveryCodeRepository {

    void replaceAll(UUID userId, List<String> codeHashes, Instant now);

    /** Consume un código de un solo uso. Atómico. */
    boolean consume(UUID userId, String codeHash, Instant now);

    int remaining(UUID userId);

    void deleteAll(UUID userId);
}
