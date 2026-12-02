package io.github.agilesoftware5.systemacademy.notifications.infrastructure;

import com.resend.Resend;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.DeliveryOutcome.DeliveryStatus;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailMessage;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailTemplate;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.config.NotificationsProperties;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.config.NotificationsProperties.Mode;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.rendering.MustacheEmailTemplateRenderer;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.sender.ResendEmailSender;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "RESEND_API_KEY", matches = "re_.+")
class ResendLiveSmokeIT {

    private static final Map<EmailTemplate, Map<String, String>> SAMPLE = Map.of(
            EmailTemplate.ACTIVATE_ACCOUNT, Map.of("fullName", "Prueba de humo", "intro", "Colegio de prueba creó una cuenta para ti en Criteria.",
                    "actionUrl", "https://criteria.angelanampa.dev/activate?token=prueba", "validity", "7 días"),
            EmailTemplate.PASSWORD_RESET, Map.of("fullName", "Prueba de humo",
                    "actionUrl", "https://criteria.angelanampa.dev/reset-password?token=prueba", "validity", "30 minutos"),
            EmailTemplate.PASSWORD_CHANGED, Map.of("fullName", "Prueba de humo", "changedAt", "2 de diciembre de 2026, 10:30 (hora de Lima)",
                    "recoverUrl", "https://criteria.angelanampa.dev/forgot-password"),
            EmailTemplate.MFA_CHANGED, Map.of("fullName", "Prueba de humo", "changeText", "Activaste la verificación en dos pasos.",
                    "changedAt", "2 de diciembre de 2026, 10:30 (hora de Lima)", "recoverUrl", "https://criteria.angelanampa.dev/forgot-password"),
            EmailTemplate.INSTITUTION_PENDING_ADMIN, Map.of("institutionName", "Colegio de prueba", "kind", "Colegio", "ownerFullName", "Prueba de humo",
                    "ownerEmail", "prueba@example.com", "reviewUrl", "https://criteria.angelanampa.dev/admin/institutions"),
            EmailTemplate.INSTITUTION_VALIDATED, Map.of("fullName", "Prueba de humo", "institutionName", "Colegio de prueba",
                    "loginUrl", "https://criteria.angelanampa.dev/login", "supportLine", "Si tienes dudas, comunícate con el equipo de Criteria."),
            EmailTemplate.INSTITUTION_REJECTED, Map.of("fullName", "Prueba de humo", "institutionName", "Colegio de prueba",
                    "reason", "Faltan datos de contacto", "supportLine", "Si tienes dudas, comunícate con el equipo de Criteria."));

    @Test
    void resendAcceptsEveryTemplateFromTheVerifiedDomain() {
        var properties = new NotificationsProperties(Mode.RESEND, "dev", System.getenv("RESEND_API_KEY"), "Criteria Dev",
                "criteria-dev@angelanampa.dev", "[DEV] ", List.of(), 1, 500, 15, "https://criteria.angelanampa.dev", "", "");
        var sender = new ResendEmailSender(new Resend(properties.apiKey()).emails()::send, properties, millis -> { });
        var renderer = new MustacheEmailTemplateRenderer("https://criteria.angelanampa.dev");

        String recipient = System.getenv().getOrDefault("RESEND_TEST_RECIPIENT", "delivered@resend.dev");
        String only = System.getenv().getOrDefault("RESEND_TEST_TEMPLATES", "");
        for (EmailTemplate template : EmailTemplate.values()) {
            if (!only.isBlank() && !List.of(only.split(",")).contains(template.name())) {
                continue;
            }
            var rendered = renderer.render(template, SAMPLE.get(template));

            var outcome = sender.send(new EmailMessage(recipient, rendered.subject(), rendered.html(), rendered.text(),
                    "live-smoke/" + template + "/" + UUID.randomUUID(), null, Map.of("template", template.resource())));

            assertThat(outcome.status()).as(template + ": " + outcome.detail()).isEqualTo(DeliveryStatus.SENT);
            assertThat(outcome.providerId()).isNotBlank();
        }
    }
}
