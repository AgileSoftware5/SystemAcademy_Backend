package io.github.agilesoftware5.systemacademy.notifications.domain.services;

public interface ActionLinks {

    String activation(String rawToken);

    String passwordReset(String rawToken);

    String forgotPassword();

    String login();

    String adminInstitutions();
}
