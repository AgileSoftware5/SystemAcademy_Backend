package io.github.agilesoftware5.systemacademy.notifications.infrastructure.config;

import com.resend.Resend;
import io.github.agilesoftware5.systemacademy.notifications.domain.services.EmailSender;
import io.github.agilesoftware5.systemacademy.notifications.domain.services.EmailTemplateRenderer;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.rendering.MustacheEmailTemplateRenderer;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.sender.GuardedEmailSender;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.sender.LoggingEmailSender;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.sender.ResendEmailSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
@EnableConfigurationProperties(NotificationsProperties.class)
public class NotificationsConfig {

    private static final Logger log = LoggerFactory.getLogger(NotificationsConfig.class);

    @Bean
    public EmailTemplateRenderer emailTemplateRenderer(NotificationsProperties properties) {
        return new MustacheEmailTemplateRenderer(properties.frontendBaseUrl());
    }

    @Bean
    public EmailSender emailSender(NotificationsProperties properties) {
        if (properties.mode() == NotificationsProperties.Mode.LOG) {
            log.info("correos en modo log: no se envía nada");
            return new LoggingEmailSender();
        }
        var emails = new Resend(properties.apiKey()).emails();
        EmailSender resend = new ResendEmailSender(emails::send, properties, NotificationsConfig::sleep);
        if (properties.production()) {
            return resend;
        }
        log.info("correos con lista permitida ambiente={} permitidos={}", properties.environment(), properties.allowedRecipients().size());
        // En local, lo que no se puede enviar se imprime en la consola para poder seguir los enlaces sin una bandeja real.
        return properties.local()
                ? new GuardedEmailSender(resend, properties.allowedRecipients(), new LoggingEmailSender()::send)
                : new GuardedEmailSender(resend, properties.allowedRecipients());
    }

    @Bean(name = "notificationsExecutor")
    public Executor notificationsExecutor() {
        var executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("notifications-");
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(500);
        executor.setRejectedExecutionHandler((task, pool) -> log.error("cola de correos llena: correo descartado"));
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
