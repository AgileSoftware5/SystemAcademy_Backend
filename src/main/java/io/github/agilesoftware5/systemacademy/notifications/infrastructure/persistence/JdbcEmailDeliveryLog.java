package io.github.agilesoftware5.systemacademy.notifications.infrastructure.persistence;

import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailDeliveryRecord;
import io.github.agilesoftware5.systemacademy.notifications.domain.repositories.EmailDeliveryLog;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;

@Repository
public class JdbcEmailDeliveryLog implements EmailDeliveryLog {

    private static final int DETAIL_MAX = 255;

    private final JdbcTemplate jdbc;

    public JdbcEmailDeliveryLog(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void record(EmailDeliveryRecord record) {
        jdbc.update("""
                INSERT INTO email_delivery (id, template, recipient, idempotency_key, status, provider_id, detail, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                record.id(), record.template().name(), record.recipient(), record.idempotencyKey(),
                record.outcome().status().name(), record.outcome().providerId(), truncate(record.outcome().detail()),
                Timestamp.from(record.createdAt()));
    }

    private static String truncate(String value) {
        return value == null || value.length() <= DETAIL_MAX ? value : value.substring(0, DETAIL_MAX);
    }
}
