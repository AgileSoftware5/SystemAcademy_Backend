package io.github.agilesoftware5.systemacademy.notifications.application.internal.eventhandlers;

import io.github.agilesoftware5.systemacademy.notifications.domain.services.NotificationRecipients;

final class SupportLine {

    private SupportLine() {
    }

    static String of(NotificationRecipients recipients) {
        return recipients.replyTo()
                .map(address -> "Si tienes dudas, responde a este correo o escríbenos a " + address + ".")
                .orElse("Si tienes dudas, comunícate con el equipo de Criteria.");
    }
}
