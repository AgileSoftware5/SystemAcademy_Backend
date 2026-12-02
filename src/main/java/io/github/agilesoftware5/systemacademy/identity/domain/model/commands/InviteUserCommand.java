package io.github.agilesoftware5.systemacademy.identity.domain.model.commands;

import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Role;

public record InviteUserCommand(String email, String fullName, Role role, String inviterLabel) {
}
