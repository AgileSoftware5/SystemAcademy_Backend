package io.github.agilesoftware5.systemacademy.shared.application.botcheck;

public interface BotCheck {

    /** Confirma que la petición viene de una persona. Sin token válido devuelve false. */
    boolean passes(String token, String clientIp);
}
