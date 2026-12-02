package io.github.agilesoftware5.systemacademy.notifications.application.internal.eventhandlers;

import io.github.agilesoftware5.systemacademy.notifications.application.commandservices.SendEmailCommandService;
import io.github.agilesoftware5.systemacademy.notifications.application.internal.ValidityText;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.commands.SendEmailCommand;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailTemplate;
import io.github.agilesoftware5.systemacademy.notifications.domain.services.ActionLinks;
import io.github.agilesoftware5.systemacademy.shared.domain.events.PasswordResetRequestedEvent;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;

@Component
public class PasswordResetRequestedEventHandler {

    private final SendEmailCommandService emails;
    private final ActionLinks links;
    private final Clock clock;

    public PasswordResetRequestedEventHandler(SendEmailCommandService emails, ActionLinks links, Clock clock) {
        this.emails = emails;
        this.links = links;
        this.clock = clock;
    }

    @Async("notificationsExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(PasswordResetRequestedEvent event) {
        emails.handle(new SendEmailCommand(EmailTemplate.PASSWORD_RESET, event.email(), Map.of(
                "fullName", event.fullName(),
                "actionUrl", links.passwordReset(event.rawToken()),
                "validity", ValidityText.of(Duration.between(clock.instant(), event.expiresAt()))),
                "reset/" + event.tokenId(), null));
    }
}
