package io.github.agilesoftware5.systemacademy.identity.domain.model.commands;

import java.util.UUID;

public record SetupMfaCommand(UUID userId) {
}
