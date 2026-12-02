package io.github.agilesoftware5.systemacademy.identity.application.commandservices;

import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.RequestPasswordResetCommand;

/** No devuelve nada a propósito: quien llama no debe poder saber si el correo existe. */
public interface RequestPasswordResetCommandService {

    void handle(RequestPasswordResetCommand command);
}
