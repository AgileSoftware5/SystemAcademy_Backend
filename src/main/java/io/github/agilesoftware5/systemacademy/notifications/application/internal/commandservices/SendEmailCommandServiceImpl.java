package io.github.agilesoftware5.systemacademy.notifications.application.internal.commandservices;

import io.github.agilesoftware5.systemacademy.notifications.application.commandservices.SendEmailCommandService;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.commands.SendEmailCommand;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.DeliveryOutcome;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailDeliveryRecord;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailMessage;
import io.github.agilesoftware5.systemacademy.notifications.domain.repositories.EmailDeliveryLog;
import io.github.agilesoftware5.systemacademy.notifications.domain.services.EmailSender;
import io.github.agilesoftware5.systemacademy.notifications.domain.services.EmailTemplateRenderer;
import io.github.agilesoftware5.systemacademy.notifications.domain.services.TemplateRenderingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Map;
import java.util.UUID;

@Service
public class SendEmailCommandServiceImpl implements SendEmailCommandService {

    private static final Logger log = LoggerFactory.getLogger(SendEmailCommandServiceImpl.class);

    private final EmailTemplateRenderer renderer;
    private final EmailSender sender;
    private final EmailDeliveryLog deliveryLog;
    private final Clock clock;

    public SendEmailCommandServiceImpl(EmailTemplateRenderer renderer, EmailSender sender, EmailDeliveryLog deliveryLog, Clock clock) {
        this.renderer = renderer;
        this.sender = sender;
        this.deliveryLog = deliveryLog;
        this.clock = clock;
    }

    @Override
    public DeliveryOutcome handle(SendEmailCommand command) {
        DeliveryOutcome outcome = deliver(command);
        record(command, outcome);
        return outcome;
    }

    private DeliveryOutcome deliver(SendEmailCommand command) {
        try {
            var rendered = renderer.render(command.template(), command.variables());
            var message = new EmailMessage(command.recipient(), rendered.subject(), rendered.html(), rendered.text(),
                    command.idempotencyKey(), command.replyTo(), Map.of("template", command.template().resource()));
            return sender.send(message);
        } catch (IllegalArgumentException | TemplateRenderingException ex) {
            log.warn("correo no enviado plantilla={}: {}", command.template(), ex.getMessage());
            return DeliveryOutcome.failed(ex.getMessage());
        }
    }

    private void record(SendEmailCommand command, DeliveryOutcome outcome) {
        try {
            deliveryLog.record(new EmailDeliveryRecord(UUID.randomUUID(), command.template(), command.recipient(),
                    command.idempotencyKey(), outcome, clock.instant()));
        } catch (RuntimeException ex) {
            log.warn("no se pudo registrar el envío plantilla={} estado={}", command.template(), outcome.status(), ex);
        }
    }
}
