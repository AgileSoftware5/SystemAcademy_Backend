package io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources;

import jakarta.validation.constraints.NotBlank;

public record MfaPasswordCodeResource(@NotBlank String password, @NotBlank String code) {

    @Override
    public String toString() {
        return "MfaPasswordCodeResource[...]";
    }
}
