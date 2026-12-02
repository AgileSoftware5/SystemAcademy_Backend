package io.github.agilesoftware5.systemacademy.notifications.infrastructure.config;

import io.github.agilesoftware5.systemacademy.notifications.domain.services.NotificationRecipients;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class ConfiguredNotificationRecipients implements NotificationRecipients {

    private final NotificationsProperties properties;

    public ConfiguredNotificationRecipients(NotificationsProperties properties) {
        this.properties = properties;
    }

    @Override
    public Optional<String> adminInbox() {
        return blankToEmpty(properties.adminInbox());
    }

    @Override
    public Optional<String> replyTo() {
        return blankToEmpty(properties.replyTo());
    }

    private static Optional<String> blankToEmpty(String value) {
        return value == null || value.isBlank() ? Optional.empty() : Optional.of(value.trim());
    }
}
