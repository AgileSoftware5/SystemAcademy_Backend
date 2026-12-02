package io.github.agilesoftware5.systemacademy.notifications.domain.services;

import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailTemplate;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.RenderedEmail;

import java.util.Map;

public interface EmailTemplateRenderer {

    RenderedEmail render(EmailTemplate template, Map<String, String> variables);
}
