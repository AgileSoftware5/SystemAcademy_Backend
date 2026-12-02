package io.github.agilesoftware5.systemacademy.notifications.application.internal.eventhandlers;

import io.github.agilesoftware5.systemacademy.notifications.application.commandservices.SendEmailCommandService;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.commands.SendEmailCommand;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailTemplate;
import io.github.agilesoftware5.systemacademy.notifications.domain.services.ActionLinks;
import io.github.agilesoftware5.systemacademy.shared.domain.events.MfaChangedEvent;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

@Component
public class MfaChangedEventHandler {

    private static final DateTimeFormatter WHEN =
            DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy, HH:mm", Locale.of("es", "PE")).withZone(ZoneId.of("America/Lima"));

    private final SendEmailCommandService emails;
    private final ActionLinks links;

    public MfaChangedEventHandler(SendEmailCommandService emails, ActionLinks links) {
        this.emails = emails;
        this.links = links;
    }

    @Async("notificationsExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(MfaChangedEvent event) {
        String change = event.enabled()
                ? "Activaste la verificación en dos pasos: desde ahora, al iniciar sesión te pediremos un código de tu app autenticadora."
                : "Desactivaste la verificación en dos pasos: ya no te pediremos un código al iniciar sesión.";
        emails.handle(new SendEmailCommand(EmailTemplate.MFA_CHANGED, event.email(), Map.of(
                "fullName", event.fullName(),
                "changeText", change,
                "changedAt", WHEN.format(event.changedAt()) + " (hora de Lima)",
                "recoverUrl", links.forgotPassword()),
                "mfa-changed/" + event.userId() + "/" + event.changedAt().toEpochMilli(), null));
    }
}
