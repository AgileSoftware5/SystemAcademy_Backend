package io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources;

public record MfaStatusResource(boolean enabled, int recoveryCodesLeft) {
}
