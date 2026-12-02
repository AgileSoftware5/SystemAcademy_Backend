package io.github.agilesoftware5.systemacademy.notifications.application.internal.eventhandlers;

import io.github.agilesoftware5.systemacademy.notifications.application.commandservices.SendEmailCommandService;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.commands.SendEmailCommand;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailTemplate;
import io.github.agilesoftware5.systemacademy.notifications.domain.services.ActionLinks;
import io.github.agilesoftware5.systemacademy.notifications.domain.services.NotificationRecipients;
import io.github.agilesoftware5.systemacademy.shared.domain.events.InstitutionRegisteredEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;

@Component
public class InstitutionRegisteredEventHandler {

    private static final Logger log = LoggerFactory.getLogger(InstitutionRegisteredEventHandler.class);
    private static final Map<String, String> KINDS = Map.of(
            "COLEGIO", "Colegio", "INSTITUTO", "Instituto", "UNIVERSIDAD", "Universidad", "ACADEMIA", "Academia", "OTRO", "Otro");

    private final SendEmailCommandService emails;
    private final ActionLinks links;
    private final NotificationRecipients recipients;

    public InstitutionRegisteredEventHandler(SendEmailCommandService emails, ActionLinks links, NotificationRecipients recipients) {
        this.emails = emails;
        this.links = links;
        this.recipients = recipients;
    }

    @Async("notificationsExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(InstitutionRegisteredEvent event) {
        var inbox = recipients.adminInbox();
        if (inbox.isEmpty()) {
            log.warn("nueva institución sin aviso al administrador: no hay bandeja configurada (NOTIFICATIONS_ADMIN_INBOX) institución={}", event.institutionId());
            return;
        }
        emails.handle(new SendEmailCommand(EmailTemplate.INSTITUTION_PENDING_ADMIN, inbox.get(), Map.of(
                "institutionName", event.institutionName(),
                "kind", KINDS.getOrDefault(event.kind(), "Otro"),
                "ownerFullName", event.ownerFullName(),
                "ownerEmail", event.ownerEmail(),
                "reviewUrl", links.adminInstitutions()),
                "institution-pending/" + event.institutionId(), null));
    }
}
