package io.github.agilesoftware5.systemacademy.notifications.application.internal.eventhandlers;

import io.github.agilesoftware5.systemacademy.notifications.application.commandservices.SendEmailCommandService;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.commands.SendEmailCommand;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailTemplate;
import io.github.agilesoftware5.systemacademy.notifications.domain.services.ActionLinks;
import io.github.agilesoftware5.systemacademy.notifications.domain.services.NotificationRecipients;
import io.github.agilesoftware5.systemacademy.shared.domain.events.InstitutionValidatedEvent;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;

@Component
public class InstitutionValidatedEventHandler {

    private final SendEmailCommandService emails;
    private final ActionLinks links;
    private final NotificationRecipients recipients;

    public InstitutionValidatedEventHandler(SendEmailCommandService emails, ActionLinks links, NotificationRecipients recipients) {
        this.emails = emails;
        this.links = links;
        this.recipients = recipients;
    }

    @Async("notificationsExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(InstitutionValidatedEvent event) {
        emails.handle(new SendEmailCommand(EmailTemplate.INSTITUTION_VALIDATED, event.ownerEmail(), Map.of(
                "fullName", event.ownerFullName(),
                "institutionName", event.institutionName(),
                "loginUrl", links.login(),
                "supportLine", SupportLine.of(recipients)),
                "institution-validated/" + event.institutionId() + "/" + event.validatedAt().toEpochMilli(),
                recipients.replyTo().orElse(null)));
    }
}
