package io.github.agilesoftware5.systemacademy.identity.infrastructure.persistence.adapters;

import io.github.agilesoftware5.systemacademy.identity.domain.repositories.RecoveryCodeRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public class JdbcRecoveryCodeRepository implements RecoveryCodeRepository {

    private final JdbcTemplate jdbc;

    public JdbcRecoveryCodeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void replaceAll(UUID userId, List<String> codeHashes, Instant now) {
        jdbc.update("DELETE FROM mfa_recovery_codes WHERE user_id = ?", userId);
        for (String hash : codeHashes) {
            jdbc.update("INSERT INTO mfa_recovery_codes (id, user_id, code_hash, created_at) VALUES (?, ?, ?, ?)",
                    UUID.randomUUID(), userId, hash, Timestamp.from(now));
        }
    }

    @Override
    public boolean consume(UUID userId, String codeHash, Instant now) {
        return jdbc.update("UPDATE mfa_recovery_codes SET used_at = ? WHERE user_id = ? AND code_hash = ? AND used_at IS NULL",
                Timestamp.from(now), userId, codeHash) > 0;
    }

    @Override
    public int remaining(UUID userId) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM mfa_recovery_codes WHERE user_id = ? AND used_at IS NULL", Integer.class, userId);
        return count == null ? 0 : count;
    }

    @Override
    public void deleteAll(UUID userId) {
        jdbc.update("DELETE FROM mfa_recovery_codes WHERE user_id = ?", userId);
    }
}
