package io.github.agilesoftware5.systemacademy.identity.infrastructure.persistence.adapters;

import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.MfaCredential;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.MfaCredentialRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcMfaCredentialRepository implements MfaCredentialRepository {

    private final JdbcTemplate jdbc;

    public JdbcMfaCredentialRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<MfaCredential> find(UUID userId) {
        return jdbc.query("SELECT user_id, secret_encrypted, enabled_at, last_used_step FROM mfa_credentials WHERE user_id = ?",
                (rs, n) -> new MfaCredential(rs.getObject("user_id", UUID.class), rs.getString("secret_encrypted"),
                        rs.getTimestamp("enabled_at") == null ? null : rs.getTimestamp("enabled_at").toInstant(), rs.getLong("last_used_step")),
                userId).stream().findFirst();
    }

    @Override
    public boolean isEnabled(UUID userId) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM mfa_credentials WHERE user_id = ? AND enabled_at IS NOT NULL", Integer.class, userId);
        return count != null && count > 0;
    }

    @Override
    public boolean savePending(UUID userId, String encryptedSecret, Instant now) {
        return jdbc.update("""
                INSERT INTO mfa_credentials (user_id, secret_encrypted, enabled_at, last_used_step, created_at)
                VALUES (?, ?, NULL, -1, ?)
                ON CONFLICT (user_id) DO UPDATE SET secret_encrypted = EXCLUDED.secret_encrypted, last_used_step = -1, created_at = EXCLUDED.created_at
                WHERE mfa_credentials.enabled_at IS NULL
                """, userId, encryptedSecret, Timestamp.from(now)) > 0;
    }

    @Override
    public boolean enable(UUID userId, long step, Instant now) {
        return jdbc.update("UPDATE mfa_credentials SET enabled_at = ?, last_used_step = ? WHERE user_id = ? AND enabled_at IS NULL",
                Timestamp.from(now), step, userId) > 0;
    }

    @Override
    public boolean markStepUsed(UUID userId, long step) {
        return jdbc.update("UPDATE mfa_credentials SET last_used_step = ? WHERE user_id = ? AND enabled_at IS NOT NULL AND last_used_step < ?",
                step, userId, step) > 0;
    }

    @Override
    public void delete(UUID userId) {
        jdbc.update("DELETE FROM mfa_credentials WHERE user_id = ?", userId);
    }
}
