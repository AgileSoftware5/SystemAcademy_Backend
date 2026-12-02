package io.github.agilesoftware5.systemacademy.identity.interfaces.rest.resources;

import jakarta.validation.constraints.NotBlank;

public record ForgotPasswordResource(@NotBlank String email) {
}
