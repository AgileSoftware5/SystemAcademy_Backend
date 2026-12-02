package io.github.agilesoftware5.systemacademy.notifications.infrastructure.sender;

import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.DeliveryOutcome;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailMessage;
import io.github.agilesoftware5.systemacademy.notifications.domain.services.EmailSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class LoggingEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailSender.class);

    @Override
    public DeliveryOutcome send(EmailMessage message) {
        log.info("correo (modo log) para={} asunto={}\n{}", message.to(), message.subject(), message.text());
        return DeliveryOutcome.suppressed("modo log: no se envió");
    }
}
