package io.github.agilesoftware5.systemacademy.notifications.domain.services;

import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.DeliveryOutcome;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailMessage;

public interface EmailSender {

    DeliveryOutcome send(EmailMessage message);
}
