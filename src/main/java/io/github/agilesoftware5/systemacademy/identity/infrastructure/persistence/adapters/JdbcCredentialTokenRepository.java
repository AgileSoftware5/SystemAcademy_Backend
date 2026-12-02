package io.github.agilesoftware5.systemacademy.identity.infrastructure.persistence.adapters;

import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.CredentialPurpose;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.CredentialToken;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.CredentialTokenRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcCredentialTokenRepository implements CredentialTokenRepository {

    private final JdbcTemplate jdbc;

    public JdbcCredentialTokenRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(CredentialToken token) {
        jdbc.update("""
                INSERT INTO credential_tokens (id, user_id, purpose, token_hash, expires_at, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                token.id(), token.userId(), token.purpose().name(), token.tokenHash(),
                Timestamp.from(token.expiresAt()), Timestamp.from(token.createdAt()));
    }

    @Override
    public Optional<UUID> consume(String tokenHash, CredentialPurpose purpose, Instant now) {
        List<UUID> owners = jdbc.queryForList("""
                UPDATE credential_tokens SET used_at = ?
                WHERE token_hash = ? AND purpose = ? AND used_at IS NULL AND expires_at > ?
                RETURNING user_id
                """, UUID.class, Timestamp.from(now), tokenHash, purpose.name(), Timestamp.from(now));
        return owners.stream().findFirst();
    }

    @Override
    public int invalidateOutstanding(UUID userId, CredentialPurpose purpose, Instant now) {
        return jdbc.update("""
                UPDATE credential_tokens SET used_at = ?
                WHERE user_id = ? AND purpose = ? AND used_at IS NULL
                """, Timestamp.from(now), userId, purpose.name());
    }

    @Override
    public int countIssuedSince(UUID userId, CredentialPurpose purpose, Instant since) {
        Integer count = jdbc.queryForObject("""
                SELECT count(*) FROM credential_tokens WHERE user_id = ? AND purpose = ? AND created_at >= ?
                """, Integer.class, userId, purpose.name(), Timestamp.from(since));
        return count == null ? 0 : count;
    }
}
