package io.github.agilesoftware5.systemacademy.notifications.application.internal.eventhandlers;

import io.github.agilesoftware5.systemacademy.notifications.domain.services.NotificationRecipients;

final class SupportLine {

    private SupportLine() {
    }

    static String of(NotificationRecipients recipients) {
        return recipients.replyTo()
                .map(address -> "¿Dudas? Escríbenos a " + address + ".")
                .orElse("¿Dudas? Contacta al equipo de Criteria.");
    }
}
