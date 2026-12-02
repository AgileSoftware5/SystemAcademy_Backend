package io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources;

public record MfaSetupResource(String secret, String otpauthUri) {

    @Override
    public String toString() {
        return "MfaSetupResource[...]";
    }
}
