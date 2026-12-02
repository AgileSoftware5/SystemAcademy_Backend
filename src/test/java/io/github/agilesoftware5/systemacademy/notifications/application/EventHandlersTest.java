package io.github.agilesoftware5.systemacademy.notifications.application;

import io.github.agilesoftware5.systemacademy.notifications.application.internal.eventhandlers.PasswordChangedEventHandler;
import io.github.agilesoftware5.systemacademy.notifications.application.internal.eventhandlers.PasswordResetRequestedEventHandler;
import io.github.agilesoftware5.systemacademy.notifications.application.internal.eventhandlers.UserInvitedEventHandler;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.commands.SendEmailCommand;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.DeliveryOutcome;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailTemplate;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.config.FrontendActionLinks;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.config.NotificationsProperties;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.config.NotificationsProperties.Mode;
import io.github.agilesoftware5.systemacademy.shared.domain.events.PasswordChangedEvent;
import io.github.agilesoftware5.systemacademy.shared.domain.events.PasswordResetRequestedEvent;
import io.github.agilesoftware5.systemacademy.shared.domain.events.UserInvitedEvent;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class EventHandlersTest {

    private static final Instant NOW = Instant.parse("2026-12-02T15:00:00Z");

    private final List<SendEmailCommand> sent = new ArrayList<>();
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final FrontendActionLinks links = new FrontendActionLinks(new NotificationsProperties(
            Mode.LOG, "local", null, "Criteria", "criteria@angelanampa.dev", "", List.of(), 3, 500, 10, "https://criteria.angelanampa.dev/", "", ""));

    private final UserInvitedEventHandler invited = new UserInvitedEventHandler(command -> {
        sent.add(command);
        return DeliveryOutcome.sent("id");
    }, links, clock);
    private final PasswordResetRequestedEventHandler resetRequested = new PasswordResetRequestedEventHandler(command -> {
        sent.add(command);
        return DeliveryOutcome.sent("id");
    }, links, clock);
    private final PasswordChangedEventHandler changed = new PasswordChangedEventHandler(command -> {
        sent.add(command);
        return DeliveryOutcome.sent("id");
    }, links);

    @Test
    void anInvitationEmailCarriesTheActivationLinkTheInviterAndTheValidity() {
        var tokenId = UUID.randomUUID();

        invited.on(new UserInvitedEvent(UUID.randomUUID(), tokenId, "ana@colegio.edu", "Ana Pérez", "Colegio San Martín", "abc-DEF_123",
                NOW.plusSeconds(7 * 24 * 3600)));

        var command = sent.get(0);
        assertThat(command.template()).isEqualTo(EmailTemplate.ACTIVATE_ACCOUNT);
        assertThat(command.recipient()).isEqualTo("ana@colegio.edu");
        assertThat(command.idempotencyKey()).isEqualTo("activate/" + tokenId);
        assertThat(command.variables()).containsEntry("fullName", "Ana Pérez")
                .containsEntry("intro", "Colegio San Martín creó una cuenta para ti en Criteria.")
                .containsEntry("actionUrl", "https://criteria.angelanampa.dev/activate?token=abc-DEF_123")
                .containsEntry("validity", "7 días");
    }

    @Test
    void withoutAnInviterTheIntroIsGeneric() {
        invited.on(new UserInvitedEvent(UUID.randomUUID(), UUID.randomUUID(), "ana@colegio.edu", "Ana", null, "t", NOW.plusSeconds(3600)));

        assertThat(sent.get(0).variables()).containsEntry("intro", "Se creó una cuenta para ti en Criteria.");
    }

    @Test
    void aResetEmailCarriesTheResetLinkAndThirtyMinutes() {
        var tokenId = UUID.randomUUID();

        resetRequested.on(new PasswordResetRequestedEvent(UUID.randomUUID(), tokenId, "ana@colegio.edu", "Ana", "tok", NOW.plusSeconds(30 * 60)));

        var command = sent.get(0);
        assertThat(command.template()).isEqualTo(EmailTemplate.PASSWORD_RESET);
        assertThat(command.idempotencyKey()).isEqualTo("reset/" + tokenId);
        assertThat(command.variables()).containsEntry("actionUrl", "https://criteria.angelanampa.dev/reset-password?token=tok")
                .containsEntry("validity", "30 minutos");
    }

    @Test
    void aPasswordChangedEmailShowsTheLimaTimeAndTheRecoveryLinkButNeverAToken() {
        var userId = UUID.randomUUID();

        changed.on(new PasswordChangedEvent(userId, "ana@colegio.edu", "Ana", Instant.parse("2026-12-02T15:30:00Z")));

        var command = sent.get(0);
        assertThat(command.template()).isEqualTo(EmailTemplate.PASSWORD_CHANGED);
        assertThat(command.variables()).containsEntry("changedAt", "2 de diciembre de 2026, 10:30 (hora de Lima)")
                .containsEntry("recoverUrl", "https://criteria.angelanampa.dev/forgot-password");
        assertThat(command.idempotencyKey()).isEqualTo("password-changed/" + userId + "/" + Instant.parse("2026-12-02T15:30:00Z").toEpochMilli());
        assertThat(command.variables().values()).noneMatch(v -> v.contains("token="));
    }

    @Test
    void theTokenIsUrlEncodedInTheLink() {
        resetRequested.on(new PasswordResetRequestedEvent(UUID.randomUUID(), UUID.randomUUID(), "a@b.co", "Ana", "a b&c=d", NOW.plusSeconds(60)));

        assertThat(sent.get(0).variables().get("actionUrl")).endsWith("/reset-password?token=a+b%26c%3Dd");
    }
}
