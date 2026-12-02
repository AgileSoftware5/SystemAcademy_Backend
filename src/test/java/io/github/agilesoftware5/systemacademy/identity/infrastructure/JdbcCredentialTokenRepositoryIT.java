package io.github.agilesoftware5.systemacademy.identity.infrastructure;

import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.CredentialPurpose;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.CredentialToken;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.persistence.adapters.JdbcCredentialTokenRepository;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.security.SecureCredentialTokenCodec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers(disabledWithoutDocker = true)
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.flyway.enabled=true")
@Import(JdbcCredentialTokenRepository.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class JdbcCredentialTokenRepositoryIT {

    private static final Instant NOW = Instant.parse("2026-12-02T15:00:00Z");

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16.4-alpine");

    @Autowired
    JdbcCredentialTokenRepository tokens;

    @Autowired
    JdbcClient jdbc;

    private final SecureCredentialTokenCodec codec = new SecureCredentialTokenCodec();
    private UUID userId;

    @BeforeEach
    void createUser() {
        userId = UUID.randomUUID();
        jdbc.sql("""
                insert into users (id, created_at, updated_at, email, full_name, password_hash, role, status)
                values (:id, now(), now(), :email, 'Ana', null, 'TEACHER', 'PENDING_ACTIVATION')
                """).param("id", userId).param("email", userId + "@colegio.edu").update();
    }

    private String issue(CredentialPurpose purpose, Instant createdAt) {
        String raw = codec.newRawToken();
        tokens.save(CredentialToken.issue(userId, purpose, codec.hash(raw), createdAt));
        return raw;
    }

    @Test
    void aTokenIsConsumedOnceAndReturnsItsOwner() {
        String raw = issue(CredentialPurpose.ACTIVATION, NOW);

        assertThat(tokens.consume(codec.hash(raw), CredentialPurpose.ACTIVATION, NOW.plusSeconds(5))).contains(userId);
        assertThat(tokens.consume(codec.hash(raw), CredentialPurpose.ACTIVATION, NOW.plusSeconds(6))).isEmpty();
    }

    @Test
    void twentyConcurrentAttemptsOnTheSameLinkYieldExactlyOneWinner() throws Exception {
        String hash = codec.hash(issue(CredentialPurpose.PASSWORD_RESET, NOW));
        int attempts = 20;
        ExecutorService pool = Executors.newFixedThreadPool(attempts);
        CountDownLatch start = new CountDownLatch(1);
        var futures = new ArrayList<Future<Optional<UUID>>>();
        for (int i = 0; i < attempts; i++) {
            futures.add(pool.submit(() -> {
                start.await();
                return tokens.consume(hash, CredentialPurpose.PASSWORD_RESET, NOW.plusSeconds(1));
            }));
        }
        start.countDown();
        long winners = 0;
        for (var future : futures) {
            if (future.get().isPresent()) {
                winners++;
            }
        }
        pool.shutdown();

        assertThat(winners).isEqualTo(1);
        assertThat(jdbc.sql("select count(*) from credential_tokens where token_hash = :h and used_at is not null").param("h", hash)
                .query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void anExpiredTokenIsNotConsumedAndStaysUsable() {
        String raw = issue(CredentialPurpose.PASSWORD_RESET, NOW);
        Instant afterExpiry = NOW.plus(CredentialPurpose.PASSWORD_RESET.validity()).plusSeconds(1);

        assertThat(tokens.consume(codec.hash(raw), CredentialPurpose.PASSWORD_RESET, afterExpiry)).isEmpty();
    }

    @Test
    void aTokenOfAnotherPurposeIsNotConsumed() {
        String raw = issue(CredentialPurpose.ACTIVATION, NOW);

        assertThat(tokens.consume(codec.hash(raw), CredentialPurpose.PASSWORD_RESET, NOW.plusSeconds(1))).isEmpty();
        assertThat(tokens.consume(codec.hash(raw), CredentialPurpose.ACTIVATION, NOW.plusSeconds(1))).contains(userId);
    }

    @Test
    void anUnknownTokenIsNotConsumed() {
        assertThat(tokens.consume(codec.hash("inventado"), CredentialPurpose.ACTIVATION, NOW)).isEmpty();
    }

    @Test
    void invalidatingOutstandingTokensOnlyAffectsTheSameUserAndPurpose() {
        String activation = issue(CredentialPurpose.ACTIVATION, NOW);
        String reset = issue(CredentialPurpose.PASSWORD_RESET, NOW);

        assertThat(tokens.invalidateOutstanding(userId, CredentialPurpose.ACTIVATION, NOW.plusSeconds(1))).isEqualTo(1);

        assertThat(tokens.consume(codec.hash(activation), CredentialPurpose.ACTIVATION, NOW.plusSeconds(2))).isEmpty();
        assertThat(tokens.consume(codec.hash(reset), CredentialPurpose.PASSWORD_RESET, NOW.plusSeconds(2))).contains(userId);
    }

    @Test
    void countsOnlyTheTokensIssuedWithinTheWindow() {
        issue(CredentialPurpose.PASSWORD_RESET, NOW.minus(Duration.ofHours(2)));
        issue(CredentialPurpose.PASSWORD_RESET, NOW.minus(Duration.ofMinutes(30)));
        issue(CredentialPurpose.PASSWORD_RESET, NOW);
        issue(CredentialPurpose.ACTIVATION, NOW);

        assertThat(tokens.countIssuedSince(userId, CredentialPurpose.PASSWORD_RESET, NOW.minus(Duration.ofHours(1)))).isEqualTo(2);
    }

    @Test
    void deletingAUserRemovesItsTokens() {
        issue(CredentialPurpose.ACTIVATION, NOW);

        jdbc.sql("delete from users where id = :id").param("id", userId).update();

        assertThat(jdbc.sql("select count(*) from credential_tokens where user_id = :id").param("id", userId).query(Integer.class).single()).isZero();
    }

    @Test
    void theDatabaseNeverAllowsAnActiveAccountWithoutPassword() {
        assertThatThrownBy(() -> jdbc.sql("update users set status = 'ACTIVE' where id = :id").param("id", userId).update())
                .hasMessageContaining("users_active_has_password_check");
    }
}
