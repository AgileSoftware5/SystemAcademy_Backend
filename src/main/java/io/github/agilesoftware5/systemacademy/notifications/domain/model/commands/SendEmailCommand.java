package io.github.agilesoftware5.systemacademy.notifications.domain.model.commands;

import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailTemplate;

import java.util.Map;

public record SendEmailCommand(
        EmailTemplate template,
        String recipient,
        Map<String, String> variables,
        String idempotencyKey,
        String replyTo
) {
}
