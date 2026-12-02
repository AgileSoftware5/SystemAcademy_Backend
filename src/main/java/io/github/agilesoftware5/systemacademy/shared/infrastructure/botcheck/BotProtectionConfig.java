package io.github.agilesoftware5.systemacademy.shared.infrastructure.botcheck;

import io.github.agilesoftware5.systemacademy.shared.application.botcheck.BotCheck;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(BotProtectionProperties.class)
public class BotProtectionConfig {

    private static final Logger log = LoggerFactory.getLogger(BotProtectionConfig.class);

    @Bean
    public BotCheck botCheck(BotProtectionProperties properties) {
        if (properties.mode() == BotProtectionProperties.Mode.TURNSTILE) {
            return TurnstileBotCheck.create(properties);
        }
        log.warn("protección anti-bots desactivada (app.bot-protection.mode=OFF): el registro público solo queda limitado por intentos");
        return (token, clientIp) -> true;
    }
}
