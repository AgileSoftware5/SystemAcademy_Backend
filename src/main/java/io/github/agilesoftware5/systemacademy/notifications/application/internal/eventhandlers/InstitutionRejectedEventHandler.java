package io.github.agilesoftware5.systemacademy.notifications.application.internal.eventhandlers;

import io.github.agilesoftware5.systemacademy.notifications.application.commandservices.SendEmailCommandService;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.commands.SendEmailCommand;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailTemplate;
import io.github.agilesoftware5.systemacademy.notifications.domain.services.NotificationRecipients;
import io.github.agilesoftware5.systemacademy.shared.domain.events.InstitutionRejectedEvent;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;

@Component
public class InstitutionRejectedEventHandler {

    private static final String NO_REASON = "No se indicó un motivo.";

    private final SendEmailCommandService emails;
    private final NotificationRecipients recipients;

    public InstitutionRejectedEventHandler(SendEmailCommandService emails, NotificationRecipients recipients) {
        this.emails = emails;
        this.recipients = recipients;
    }

    @Async("notificationsExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(InstitutionRejectedEvent event) {
        String reason = event.reason() == null || event.reason().isBlank() ? NO_REASON : event.reason().trim();
        emails.handle(new SendEmailCommand(EmailTemplate.INSTITUTION_REJECTED, event.ownerEmail(), Map.of(
                "fullName", event.ownerFullName(),
                "institutionName", event.institutionName(),
                "reason", reason,
                "supportLine", SupportLine.of(recipients)),
                "institution-rejected/" + event.institutionId() + "/" + event.decidedAt().toEpochMilli(),
                recipients.replyTo().orElse(null)));
    }
}
