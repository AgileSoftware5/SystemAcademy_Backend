package io.github.agilesoftware5.systemacademy.shared.infrastructure.botcheck;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "app.bot-protection")
public record BotProtectionProperties(
        @DefaultValue("OFF") Mode mode,
        String secret,
        String expectedHostname,
        @DefaultValue("5") int timeoutSeconds
) {

    public enum Mode { OFF, TURNSTILE }

    public BotProtectionProperties {
        if (mode == Mode.TURNSTILE && (secret == null || secret.isBlank())) {
            throw new IllegalStateException("TURNSTILE_SECRET_KEY es obligatoria con app.bot-protection.mode=TURNSTILE");
        }
    }
}
