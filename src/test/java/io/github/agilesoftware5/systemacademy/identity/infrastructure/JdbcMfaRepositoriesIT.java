package io.github.agilesoftware5.systemacademy.identity.infrastructure;

import io.github.agilesoftware5.systemacademy.identity.infrastructure.persistence.adapters.JdbcMfaCredentialRepository;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.persistence.adapters.JdbcRecoveryCodeRepository;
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

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers(disabledWithoutDocker = true)
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.flyway.enabled=true")
@Import({JdbcMfaCredentialRepository.class, JdbcRecoveryCodeRepository.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class JdbcMfaRepositoriesIT {

    private static final Instant NOW = Instant.parse("2026-12-02T15:00:00Z");

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16.4-alpine");

    @Autowired
    JdbcMfaCredentialRepository credentials;
    @Autowired
    JdbcRecoveryCodeRepository recoveryCodes;
    @Autowired
    JdbcClient jdbc;

    private UUID userId;

    @BeforeEach
    void createUser() {
        userId = UUID.randomUUID();
        jdbc.sql("insert into users (id, created_at, updated_at, email, full_name, password_hash, role, status) values (:id, now(), now(), :e, 'Ana', 'h', 'TEACHER', 'ACTIVE')")
                .param("id", userId).param("e", userId + "@colegio.edu").update();
    }

    private int race(int attempts, java.util.concurrent.Callable<Boolean> action) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(attempts);
        CountDownLatch start = new CountDownLatch(1);
        var futures = new ArrayList<Future<Boolean>>();
        for (int i = 0; i < attempts; i++) {
            futures.add(pool.submit(() -> {
                start.await();
                return action.call();
            }));
        }
        start.countDown();
        int winners = 0;
        for (var future : futures) {
            if (future.get()) {
                winners++;
            }
        }
        pool.shutdown();
        return winners;
    }

    @Test
    void aPendingSecretIsNotEnabledAndCanBeReplaced() {
        assertThat(credentials.savePending(userId, "v1:a:b", NOW)).isTrue();
        assertThat(credentials.isEnabled(userId)).isFalse();

        assertThat(credentials.savePending(userId, "v1:c:d", NOW)).isTrue();
        assertThat(credentials.find(userId).orElseThrow().encryptedSecret()).isEqualTo("v1:c:d");
    }

    @Test
    void anEnabledFactorIsNeverOverwrittenByANewSetup() {
        credentials.savePending(userId, "v1:a:b", NOW);
        credentials.enable(userId, 100, NOW);

        assertThat(credentials.savePending(userId, "v1:otro:otro", NOW)).isFalse();
        assertThat(credentials.find(userId).orElseThrow().encryptedSecret()).isEqualTo("v1:a:b");
    }

    @Test
    void theFactorIsEnabledOnlyOnce() throws Exception {
        credentials.savePending(userId, "v1:a:b", NOW);

        int winners = race(20, () -> credentials.enable(userId, 5, NOW));

        assertThat(winners).isEqualTo(1);
        assertThat(credentials.isEnabled(userId)).isTrue();
    }

    @Test
    void aTimeStepCanBeUsedByExactlyOneOfTwentyConcurrentRequests() throws Exception {
        credentials.savePending(userId, "v1:a:b", NOW);
        credentials.enable(userId, 10, NOW);

        int winners = race(20, () -> credentials.markStepUsed(userId, 11));

        assertThat(winners).isEqualTo(1);
        assertThat(credentials.find(userId).orElseThrow().lastUsedStep()).isEqualTo(11);
    }

    @Test
    void anOlderOrEqualStepIsRejected() {
        credentials.savePending(userId, "v1:a:b", NOW);
        credentials.enable(userId, 10, NOW);

        assertThat(credentials.markStepUsed(userId, 10)).isFalse();
        assertThat(credentials.markStepUsed(userId, 9)).isFalse();
        assertThat(credentials.markStepUsed(userId, 11)).isTrue();
    }

    @Test
    void aPendingFactorCannotRegisterSteps() {
        credentials.savePending(userId, "v1:a:b", NOW);

        assertThat(credentials.markStepUsed(userId, 5)).isFalse();
    }

    @Test
    void aRecoveryCodeCanBeConsumedByExactlyOneOfTwentyConcurrentRequests() throws Exception {
        recoveryCodes.replaceAll(userId, List.of("a".repeat(64), "b".repeat(64)), NOW);

        int winners = race(20, () -> recoveryCodes.consume(userId, "a".repeat(64), NOW));

        assertThat(winners).isEqualTo(1);
        assertThat(recoveryCodes.remaining(userId)).isEqualTo(1);
    }

    @Test
    void replacingTheCodesDiscardsTheOldOnes() {
        recoveryCodes.replaceAll(userId, List.of("a".repeat(64)), NOW);
        recoveryCodes.replaceAll(userId, List.of("c".repeat(64), "d".repeat(64)), NOW);

        assertThat(recoveryCodes.consume(userId, "a".repeat(64), NOW)).isFalse();
        assertThat(recoveryCodes.remaining(userId)).isEqualTo(2);
    }

    @Test
    void aUnknownCodeIsNotConsumed() {
        recoveryCodes.replaceAll(userId, List.of("a".repeat(64)), NOW);

        assertThat(recoveryCodes.consume(userId, "z".repeat(64), NOW)).isFalse();
    }

    @Test
    void deletingTheUserRemovesTheFactorAndTheCodes() {
        credentials.savePending(userId, "v1:a:b", NOW);
        recoveryCodes.replaceAll(userId, List.of("a".repeat(64)), NOW);

        jdbc.sql("delete from users where id = :id").param("id", userId).update();

        assertThat(jdbc.sql("select count(*) from mfa_credentials where user_id = :id").param("id", userId).query(Integer.class).single()).isZero();
        assertThat(jdbc.sql("select count(*) from mfa_recovery_codes where user_id = :id").param("id", userId).query(Integer.class).single()).isZero();
    }
}
