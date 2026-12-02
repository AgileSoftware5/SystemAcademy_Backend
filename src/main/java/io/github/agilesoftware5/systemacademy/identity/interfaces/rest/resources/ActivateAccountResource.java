package io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources;

import jakarta.validation.constraints.NotBlank;

public record ActivateAccountResource(@NotBlank String token, @NotBlank String password) {

    @Override
    public String toString() {
        return "ActivateAccountResource[...]";
    }
}
