package io.github.agilesoftware5.systemacademy.notifications.domain.services;

import java.util.Optional;

public interface NotificationRecipients {

    /** Bandeja que recibe los avisos para administradores. Vacía si no se configuró. */
    Optional<String> adminInbox();

    /** Dirección a la que llegan las respuestas de las personas. Vacía si no se configuró. */
    Optional<String> replyTo();
}
