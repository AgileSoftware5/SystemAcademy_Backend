package io.github.agilesoftware5.systemacademy.notifications.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

@ConfigurationProperties(prefix = "app.notifications")
public record NotificationsProperties(
        @DefaultValue("LOG") Mode mode,
        @DefaultValue("local") String environment,
        String apiKey,
        @DefaultValue("Criteria") String fromName,
        @DefaultValue("criteria@angelanampa.dev") String fromAddress,
        @DefaultValue("") String subjectPrefix,
        @DefaultValue List<String> allowedRecipients,
        @DefaultValue("3") int retryMaxAttempts,
        @DefaultValue("500") long retryBackoffMillis,
        @DefaultValue("10") int timeoutSeconds,
        @DefaultValue("http://localhost:4200") String frontendBaseUrl,
        @DefaultValue("") String adminInbox,
        @DefaultValue("") String replyTo
) {

    public enum Mode { LOG, RESEND }

    public NotificationsProperties {
        if (mode == Mode.RESEND && (apiKey == null || apiKey.isBlank())) {
            throw new IllegalStateException("RESEND_API_KEY es obligatoria con app.notifications.mode=RESEND");
        }
        if (mode == Mode.LOG && isProduction(environment)) {
            throw new IllegalStateException("app.notifications.mode=LOG no está permitido en producción");
        }
        if (frontendBaseUrl == null || !frontendBaseUrl.matches("^https?://[^\\s/]+.*$")) {
            throw new IllegalStateException("app.notifications.frontend-base-url debe ser una URL http(s)");
        }
        if (isProduction(environment) && !frontendBaseUrl.startsWith("https://")) {
            throw new IllegalStateException("app.notifications.frontend-base-url debe usar https en producción");
        }
        if (retryMaxAttempts < 1) {
            throw new IllegalStateException("app.notifications.retry-max-attempts debe ser al menos 1");
        }
    }

    public boolean local() {
        return "local".equalsIgnoreCase(environment);
    }

    public boolean production() {
        return isProduction(environment);
    }

    public String fromHeader() {
        return fromName + " <" + fromAddress + ">";
    }

    private static boolean isProduction(String environment) {
        return "prod".equalsIgnoreCase(environment);
    }
}
