package io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources;

import jakarta.validation.constraints.NotBlank;

public record VerifyMfaLoginResource(@NotBlank String challengeToken, @NotBlank String code) {

    @Override
    public String toString() {
        return "VerifyMfaLoginResource[...]";
    }
}
