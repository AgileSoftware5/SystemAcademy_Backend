package io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects;

/** Resultado de la contraseña: o ya hay sesión, o falta el código de la app autenticadora. */
public sealed interface LoginOutcome {

    record Authenticated(AuthenticatedSession session) implements LoginOutcome {
    }

    record MfaRequired(String challengeToken) implements LoginOutcome {

        @Override
        public String toString() {
            return "MfaRequired[...]";
        }
    }
}
