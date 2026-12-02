package io.github.agilesoftware5.systemacademy.notifications.application;

import io.github.agilesoftware5.systemacademy.notifications.application.internal.commandservices.SendEmailCommandServiceImpl;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.commands.SendEmailCommand;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.DeliveryOutcome;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.DeliveryOutcome.DeliveryStatus;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailDeliveryRecord;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailMessage;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailTemplate;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.rendering.MustacheEmailTemplateRenderer;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SendEmailCommandServiceImplTest {

    private final List<EmailMessage> sent = new ArrayList<>();
    private final List<EmailDeliveryRecord> recorded = new ArrayList<>();
    private boolean logFails;

    private final SendEmailCommandServiceImpl service = new SendEmailCommandServiceImpl(
            new MustacheEmailTemplateRenderer("https://criteria.angelanampa.dev"),
            message -> {
                sent.add(message);
                return DeliveryOutcome.sent("msg-9");
            },
            record -> {
                if (logFails) {
                    throw new IllegalStateException("db caída");
                }
                recorded.add(record);
            },
            Clock.fixed(Instant.parse("2026-12-02T10:00:00Z"), ZoneOffset.UTC));

    private static final Map<String, String> VARIABLES =
            Map.of("fullName", "Ana", "intro", "Se creó una cuenta.", "validity", "7 días", "actionUrl", "https://x.test/a");

    private static SendEmailCommand command(String recipient, Map<String, String> variables) {
        return new SendEmailCommand(EmailTemplate.ACTIVATE_ACCOUNT, recipient, variables, "activate/42", null);
    }

    @Test
    void rendersSendsAndRecordsTheDelivery() {
        var outcome = service.handle(command("ana@example.com", VARIABLES));

        assertThat(outcome.isSent()).isTrue();
        assertThat(sent).hasSize(1);
        assertThat(sent.get(0).subject()).isEqualTo("Activa tu cuenta en Criteria");
        assertThat(sent.get(0).tags()).containsEntry("template", "activate-account");
        assertThat(recorded).singleElement().satisfies(r -> {
            assertThat(r.recipient()).isEqualTo("ana@example.com");
            assertThat(r.outcome().providerId()).isEqualTo("msg-9");
            assertThat(r.createdAt()).isEqualTo(Instant.parse("2026-12-02T10:00:00Z"));
        });
    }

    @Test
    void anInvalidRecipientFailsWithoutCallingTheProviderAndIsRecorded() {
        var outcome = service.handle(command("no-es-correo", VARIABLES));

        assertThat(outcome.status()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(sent).isEmpty();
        assertThat(recorded).hasSize(1);
    }

    @Test
    void aMissingVariableFailsWithoutCallingTheProvider() {
        var outcome = service.handle(command("ana@example.com", Map.of("fullName", "Ana")));

        assertThat(outcome.status()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(sent).isEmpty();
    }

    @Test
    void aFailingDeliveryLogNeverBreaksTheSend() {
        logFails = true;

        var outcome = service.handle(command("ana@example.com", VARIABLES));

        assertThat(outcome.isSent()).isTrue();
    }
}
