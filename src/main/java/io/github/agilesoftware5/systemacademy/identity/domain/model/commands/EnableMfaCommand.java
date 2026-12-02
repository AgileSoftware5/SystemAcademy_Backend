package io.github.agilesoftware5.systemacademy.identity.domain.model.commands;

import java.util.UUID;

public record EnableMfaCommand(UUID userId, String code) {

    @Override
    public String toString() {
        return "EnableMfaCommand[...]";
    }
}
