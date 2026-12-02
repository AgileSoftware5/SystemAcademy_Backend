package io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources;

/** El login necesita el código de la app autenticadora. El desafío no sirve como sesión y vence en minutos. */
public record MfaRequiredResource(boolean mfaRequired, String challengeToken) {

    @Override
    public String toString() {
        return "MfaRequiredResource[...]";
    }
}
