package io.github.agilesoftware5.systemacademy.notifications.infrastructure.config;

import io.github.agilesoftware5.systemacademy.notifications.domain.services.ActionLinks;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Component
public class FrontendActionLinks implements ActionLinks {

    private final String base;

    public FrontendActionLinks(NotificationsProperties properties) {
        String url = properties.frontendBaseUrl();
        this.base = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    @Override
    public String activation(String rawToken) {
        return base + "/activate?token=" + encode(rawToken);
    }

    @Override
    public String passwordReset(String rawToken) {
        return base + "/reset-password?token=" + encode(rawToken);
    }

    @Override
    public String forgotPassword() {
        return base + "/forgot-password";
    }

    @Override
    public String login() {
        return base + "/login";
    }

    @Override
    public String adminInstitutions() {
        return base + "/admin/institutions";
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
