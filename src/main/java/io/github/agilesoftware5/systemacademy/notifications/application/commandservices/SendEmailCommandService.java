package io.github.agilesoftware5.systemacademy.notifications.application.commandservices;

import io.github.agilesoftware5.systemacademy.notifications.domain.model.commands.SendEmailCommand;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.DeliveryOutcome;

public interface SendEmailCommandService {

    DeliveryOutcome handle(SendEmailCommand command);
}
