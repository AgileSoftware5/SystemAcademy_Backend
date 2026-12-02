package io.github.agilesoftware5.systemacademy.identity.domain.model.commands;

public record ResetPasswordCommand(String token, String rawPassword) {
}
