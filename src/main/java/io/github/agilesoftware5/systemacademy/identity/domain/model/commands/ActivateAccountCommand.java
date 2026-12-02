package io.github.agilesoftware5.systemacademy.identity.domain.model.commands;

public record ActivateAccountCommand(String token, String rawPassword) {
}
