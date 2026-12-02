package io.github.agilesoftware5.systemacademy.identity.domain.model.commands;

import java.util.UUID;

public record RegenerateRecoveryCodesCommand(UUID userId, String password, String code) {

    @Override
    public String toString() {
        return "RegenerateRecoveryCodesCommand[...]";
    }
}
