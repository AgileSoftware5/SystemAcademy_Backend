package io.github.agilesoftware5.systemacademy.notifications.application.internal.eventhandlers;

import io.github.agilesoftware5.systemacademy.notifications.application.commandservices.SendEmailCommandService;
import io.github.agilesoftware5.systemacademy.notifications.application.internal.ValidityText;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.commands.SendEmailCommand;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailTemplate;
import io.github.agilesoftware5.systemacademy.notifications.domain.services.ActionLinks;
import io.github.agilesoftware5.systemacademy.shared.domain.events.UserInvitedEvent;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;

@Component
public class UserInvitedEventHandler {

    private final SendEmailCommandService emails;
    private final ActionLinks links;
    private final Clock clock;

    public UserInvitedEventHandler(SendEmailCommandService emails, ActionLinks links, Clock clock) {
        this.emails = emails;
        this.links = links;
        this.clock = clock;
    }

    @Async("notificationsExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(UserInvitedEvent event) {
        String intro = event.inviterLabel() == null || event.inviterLabel().isBlank()
                ? "Se creó una cuenta para ti en Criteria."
                : event.inviterLabel().trim() + " creó una cuenta para ti en Criteria.";
        emails.handle(new SendEmailCommand(EmailTemplate.ACTIVATE_ACCOUNT, event.email(), Map.of(
                "fullName", event.fullName(),
                "intro", intro,
                "actionUrl", links.activation(event.rawToken()),
                "validity", ValidityText.of(Duration.between(clock.instant(), event.expiresAt()))),
                "activate/" + event.tokenId(), null));
    }
}
