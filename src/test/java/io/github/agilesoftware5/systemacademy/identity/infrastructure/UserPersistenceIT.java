package io.github.agilesoftware5.systemacademy.identity.infrastructure;

import io.github.agilesoftware5.systemacademy.identity.domain.model.aggregates.User;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Email;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Role;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.UserStatus;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.persistence.adapters.UserRepositoryAdapter;
import io.github.agilesoftware5.systemacademy.shared.infrastructure.config.JpaAuditingConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers(disabledWithoutDocker = true)
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {"spring.flyway.enabled=true", "spring.jpa.hibernate.ddl-auto=validate"})
@Import({UserRepositoryAdapter.class, JpaAuditingConfig.class})
class UserPersistenceIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16.4-alpine");

    @Autowired
    UserRepositoryAdapter users;

    @Test
    void aPendingUserIsStoredWithoutPasswordAndReadBackAsPending() {
        var saved = users.save(User.invite(new Email("pendiente@colegio.edu"), "Pendiente", Role.STUDENT));

        var loaded = users.findById(saved.getId()).orElseThrow();

        assertThat(loaded.getStatus()).isEqualTo(UserStatus.PENDING_ACTIVATION);
        assertThat(loaded.getPasswordHash()).isNull();
        assertThat(loaded.getPasswordChangedAt()).isNull();
        assertThat(users.findSessionState(saved.getId()).orElseThrow().active()).isFalse();
    }

    @Test
    void activatingPersistsThePasswordAndTheChangeInstant() {
        var user = users.save(User.invite(new Email("ana@colegio.edu"), "Ana", Role.TEACHER));
        var at = Instant.parse("2026-12-02T15:00:00Z");
        user.completeActivation("hash-bcrypt", at);

        users.save(user);

        var loaded = users.findById(user.getId()).orElseThrow();
        assertThat(loaded.isActive()).isTrue();
        assertThat(loaded.getPasswordHash()).isEqualTo("hash-bcrypt");
        assertThat(loaded.getPasswordChangedAt()).isEqualTo(at);
        var session = users.findSessionState(user.getId()).orElseThrow();
        assertThat(session.active()).isTrue();
        assertThat(session.passwordChangedAt()).isEqualTo(at);
    }

    @Test
    void anUnknownUserHasNoSessionState() {
        assertThat(users.findSessionState(java.util.UUID.randomUUID())).isEmpty();
    }

    @Test
    void emailsAreUniqueAcrossPendingAndActiveAccounts() {
        users.save(User.invite(new Email("repetido@colegio.edu"), "Uno", Role.STUDENT));

        assertThat(users.existsByEmail(new Email("repetido@colegio.edu"))).isTrue();
    }
}
