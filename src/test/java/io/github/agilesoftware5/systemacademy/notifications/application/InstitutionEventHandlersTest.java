package io.github.agilesoftware5.systemacademy.notifications.application;

import io.github.agilesoftware5.systemacademy.notifications.application.internal.eventhandlers.InstitutionRegisteredEventHandler;
import io.github.agilesoftware5.systemacademy.notifications.application.internal.eventhandlers.InstitutionRejectedEventHandler;
import io.github.agilesoftware5.systemacademy.notifications.application.internal.eventhandlers.InstitutionValidatedEventHandler;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.commands.SendEmailCommand;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.DeliveryOutcome;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailTemplate;
import io.github.agilesoftware5.systemacademy.notifications.domain.services.NotificationRecipients;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.config.FrontendActionLinks;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.config.NotificationsProperties;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.config.NotificationsProperties.Mode;
import io.github.agilesoftware5.systemacademy.shared.domain.events.InstitutionRegisteredEvent;
import io.github.agilesoftware5.systemacademy.shared.domain.events.InstitutionRejectedEvent;
import io.github.agilesoftware5.systemacademy.shared.domain.events.InstitutionValidatedEvent;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class InstitutionEventHandlersTest {

    private static final Instant AT = Instant.parse("2026-12-02T15:00:00Z");

    private final List<SendEmailCommand> sent = new ArrayList<>();
    private final FrontendActionLinks links = new FrontendActionLinks(new NotificationsProperties(
            Mode.LOG, "local", null, "Criteria", "criteria@angelanampa.dev", "", List.of(), 3, 500, 10, "https://criteria.angelanampa.dev", "", ""));

    private static NotificationRecipients recipients(String inbox, String replyTo) {
        return new NotificationRecipients() {
            @Override
            public Optional<String> adminInbox() {
                return Optional.ofNullable(inbox);
            }

            @Override
            public Optional<String> replyTo() {
                return Optional.ofNullable(replyTo);
            }
        };
    }

    private InstitutionRegisteredEventHandler registered(String inbox) {
        return new InstitutionRegisteredEventHandler(command -> {
            sent.add(command);
            return DeliveryOutcome.sent("id");
        }, links, recipients(inbox, null));
    }

    private InstitutionValidatedEventHandler validated(String replyTo) {
        return new InstitutionValidatedEventHandler(command -> {
            sent.add(command);
            return DeliveryOutcome.sent("id");
        }, links, recipients(null, replyTo));
    }

    private InstitutionRejectedEventHandler rejected(String replyTo) {
        return new InstitutionRejectedEventHandler(command -> {
            sent.add(command);
            return DeliveryOutcome.sent("id");
        }, recipients(null, replyTo));
    }

    @Test
    void theAdminInboxIsToldAboutANewInstitution() {
        var id = UUID.randomUUID();

        registered("admin@criteria.test").on(new InstitutionRegisteredEvent(id, "Colegio Nuevo", "COLEGIO", "Rosa Díaz", "rosa@colegio.pe"));

        var command = sent.get(0);
        assertThat(command.template()).isEqualTo(EmailTemplate.INSTITUTION_PENDING_ADMIN);
        assertThat(command.recipient()).isEqualTo("admin@criteria.test");
        assertThat(command.idempotencyKey()).isEqualTo("institution-pending/" + id);
        assertThat(command.variables()).containsEntry("kind", "Colegio").containsEntry("ownerEmail", "rosa@colegio.pe")
                .containsEntry("reviewUrl", "https://criteria.angelanampa.dev/admin/institutions");
    }

    @Test
    void withoutAConfiguredInboxNothingIsSent() {
        registered(null).on(new InstitutionRegisteredEvent(UUID.randomUUID(), "Colegio Nuevo", "COLEGIO", "Rosa", "rosa@colegio.pe"));

        assertThat(sent).isEmpty();
    }

    @Test
    void anUnknownKindFallsBackToOtro() {
        registered("admin@criteria.test").on(new InstitutionRegisteredEvent(UUID.randomUUID(), "X", "RARO", "Rosa", "rosa@colegio.pe"));

        assertThat(sent.get(0).variables()).containsEntry("kind", "Otro");
    }

    @Test
    void theOwnerIsToldTheInstitutionWasValidatedWithTheSupportAddress() {
        var id = UUID.randomUUID();

        validated("soporte@criteria.test").on(new InstitutionValidatedEvent(id, "Colegio Nuevo", "Rosa Díaz", "rosa@colegio.pe", AT));

        var command = sent.get(0);
        assertThat(command.template()).isEqualTo(EmailTemplate.INSTITUTION_VALIDATED);
        assertThat(command.recipient()).isEqualTo("rosa@colegio.pe");
        assertThat(command.replyTo()).isEqualTo("soporte@criteria.test");
        assertThat(command.idempotencyKey()).isEqualTo("institution-validated/" + id + "/" + AT.toEpochMilli());
        assertThat(command.variables()).containsEntry("loginUrl", "https://criteria.angelanampa.dev/login");
        assertThat(command.variables().get("supportLine")).contains("soporte@criteria.test");
    }

    @Test
    void withoutASupportAddressTheEmailDoesNotPromiseOne() {
        validated(null).on(new InstitutionValidatedEvent(UUID.randomUUID(), "Colegio Nuevo", "Rosa", "rosa@colegio.pe", AT));

        assertThat(sent.get(0).replyTo()).isNull();
        assertThat(sent.get(0).variables().get("supportLine")).doesNotContain("@");
    }

    @Test
    void theRejectionCarriesTheReasonTheAdminWrote() {
        var id = UUID.randomUUID();

        rejected("soporte@criteria.test").on(new InstitutionRejectedEvent(id, "Colegio Nuevo", "Rosa", "rosa@colegio.pe", " Faltan datos de contacto ", AT));

        var command = sent.get(0);
        assertThat(command.template()).isEqualTo(EmailTemplate.INSTITUTION_REJECTED);
        assertThat(command.variables()).containsEntry("reason", "Faltan datos de contacto");
        assertThat(command.idempotencyKey()).isEqualTo("institution-rejected/" + id + "/" + AT.toEpochMilli());
    }

    @Test
    void aMissingReasonGetsAHonestPlaceholder() {
        rejected(null).on(new InstitutionRejectedEvent(UUID.randomUUID(), "Colegio Nuevo", "Rosa", "rosa@colegio.pe", null, AT));
        rejected(null).on(new InstitutionRejectedEvent(UUID.randomUUID(), "Colegio Nuevo", "Rosa", "rosa@colegio.pe", "  ", AT));

        assertThat(sent).extracting(c -> c.variables().get("reason")).containsOnly("No se indicó un motivo.");
    }
}
