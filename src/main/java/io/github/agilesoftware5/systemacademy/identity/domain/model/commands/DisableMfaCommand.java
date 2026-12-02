package io.github.agilesoftware5.systemacademy.identity.domain.model.commands;

import java.util.UUID;

public record DisableMfaCommand(UUID userId, String password, String code) {

    @Override
    public String toString() {
        return "DisableMfaCommand[...]";
    }
}
