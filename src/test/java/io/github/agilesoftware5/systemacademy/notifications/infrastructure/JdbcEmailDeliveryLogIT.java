package io.github.agilesoftware5.systemacademy.notifications.infrastructure;

import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.DeliveryOutcome;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailDeliveryRecord;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailTemplate;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.persistence.JdbcEmailDeliveryLog;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers(disabledWithoutDocker = true)
@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.flyway.enabled=true")
@Import(JdbcEmailDeliveryLog.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class JdbcEmailDeliveryLogIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16.4-alpine");

    @Autowired
    JdbcEmailDeliveryLog log;

    @Autowired
    JdbcClient jdbc;

    private static EmailDeliveryRecord record(UUID id, DeliveryOutcome outcome) {
        return new EmailDeliveryRecord(id, EmailTemplate.ACTIVATE_ACCOUNT, "ana@example.com", "activate/42", outcome, Instant.parse("2026-12-02T10:00:00Z"));
    }

    @Test
    void storesASentDelivery() {
        var id = UUID.randomUUID();

        log.record(record(id, DeliveryOutcome.sent("msg-1")));

        var row = jdbc.sql("select template, recipient, status, provider_id, detail from email_delivery where id = :id")
                .param("id", id).query().singleRow();
        assertThat(row).containsEntry("template", "ACTIVATE_ACCOUNT").containsEntry("recipient", "ana@example.com")
                .containsEntry("status", "SENT").containsEntry("provider_id", "msg-1");
        assertThat(row.get("detail")).isNull();
    }

    @Test
    void truncatesALongFailureDetailInsteadOfFailingTheInsert() {
        var id = UUID.randomUUID();

        log.record(record(id, DeliveryOutcome.failed("x".repeat(600))));

        assertThat(jdbc.sql("select length(detail) from email_delivery where id = :id").param("id", id).query(Integer.class).single()).isEqualTo(255);
    }

    @Test
    void rejectsAnUnknownStatusAtTheDatabaseLevel() {
        assertThatThrownBy(() -> jdbc.sql("insert into email_delivery (id, template, recipient, idempotency_key, status, created_at) values (:id, 'T', 'a@b.c', 'k', 'MAYBE', now())")
                .param("id", UUID.randomUUID()).update()).isNotNull();
    }
}
