package io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects;

import java.util.Map;
import java.util.regex.Pattern;

public record EmailMessage(
        String to,
        String subject,
        String html,
        String text,
        String idempotencyKey,
        String replyTo,
        Map<String, String> tags
) {

    private static final Pattern ADDRESS = Pattern.compile("^[^@\\s<>,;]+@[^@\\s<>,;]+\\.[^@\\s<>,;]+$");
    private static final int MAX_IDEMPOTENCY_KEY = 256;

    public EmailMessage {
        to = requireAddress(to, "to");
        subject = requireText(subject, "subject");
        html = requireText(html, "html");
        text = requireText(text, "text");
        idempotencyKey = requireText(idempotencyKey, "idempotencyKey");
        if (idempotencyKey.length() > MAX_IDEMPOTENCY_KEY) {
            throw new IllegalArgumentException("idempotencyKey admite hasta " + MAX_IDEMPOTENCY_KEY + " caracteres");
        }
        replyTo = replyTo == null || replyTo.isBlank() ? null : requireAddress(replyTo, "replyTo");
        tags = tags == null ? Map.of() : Map.copyOf(tags);
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " no puede estar vacío");
        }
        return value;
    }

    private static String requireAddress(String value, String field) {
        String trimmed = requireText(value, field).trim();
        if (!ADDRESS.matcher(trimmed).matches()) {
            throw new IllegalArgumentException(field + " no es un correo válido");
        }
        return trimmed;
    }
}
