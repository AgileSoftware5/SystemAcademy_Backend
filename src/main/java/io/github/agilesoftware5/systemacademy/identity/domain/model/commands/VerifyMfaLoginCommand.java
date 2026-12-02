package io.github.agilesoftware5.systemacademy.identity.domain.model.commands;

public record VerifyMfaLoginCommand(String challengeToken, String code) {

    @Override
    public String toString() {
        return "VerifyMfaLoginCommand[...]";
    }
}
