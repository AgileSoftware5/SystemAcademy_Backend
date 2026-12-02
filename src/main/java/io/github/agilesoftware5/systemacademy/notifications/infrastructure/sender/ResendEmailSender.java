package io.github.agilesoftware5.systemacademy.notifications.infrastructure.sender;

import com.resend.core.exception.ResendException;
import com.resend.core.net.RequestOptions;
import com.resend.services.emails.model.CreateEmailOptions;
import com.resend.services.emails.model.CreateEmailResponse;
import com.resend.services.emails.model.Tag;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.DeliveryOutcome;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailMessage;
import io.github.agilesoftware5.systemacademy.notifications.domain.services.EmailSender;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.config.NotificationsProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongConsumer;

public class ResendEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(ResendEmailSender.class);
    private static final Set<String> NOT_RETRYABLE_429 = Set.of("daily_quota_exceeded", "monthly_quota_exceeded");

    @FunctionalInterface
    public interface EmailApi {
        CreateEmailResponse send(CreateEmailOptions options, RequestOptions requestOptions) throws ResendException;
    }

    private final EmailApi api;
    private final NotificationsProperties properties;
    private final LongConsumer sleeper;

    public ResendEmailSender(EmailApi api, NotificationsProperties properties, LongConsumer sleeper) {
        this.api = api;
        this.properties = properties;
        this.sleeper = sleeper;
    }

    @Override
    public DeliveryOutcome send(EmailMessage message) {
        var options = options(message);
        var requestOptions = RequestOptions.builder()
                .setIdempotencyKey(message.idempotencyKey())
                .timeout(Duration.ofSeconds(properties.timeoutSeconds()))
                .build();

        for (int attempt = 1; ; attempt++) {
            try {
                var response = api.send(options, requestOptions);
                return DeliveryOutcome.sent(response.getId());
            } catch (ResendException ex) {
                if (!isRetryable(ex) || attempt >= properties.retryMaxAttempts()) {
                    log.warn("Resend rechazó el correo estado={} error={} intento={}", ex.getStatusCode(), ex.getErrorName(), attempt);
                    return DeliveryOutcome.failed(describe(ex));
                }
                log.info("Resend falló de forma transitoria estado={} error={} intento={}: se reintenta", ex.getStatusCode(), ex.getErrorName(), attempt);
                sleeper.accept(backoff(attempt));
            }
        }
    }

    private CreateEmailOptions options(EmailMessage message) {
        var builder = CreateEmailOptions.builder()
                .from(properties.fromHeader())
                .to(message.to())
                .subject(properties.subjectPrefix() + message.subject())
                .html(message.html())
                .text(message.text())
                .tags(tags(message));
        if (message.replyTo() != null) {
            builder.replyTo(message.replyTo());
        }
        return builder.build();
    }

    private List<Tag> tags(EmailMessage message) {
        var tags = new java.util.ArrayList<Tag>();
        tags.add(Tag.builder().name("env").value(properties.environment()).build());
        message.tags().forEach((name, value) -> tags.add(Tag.builder().name(name).value(value).build()));
        return tags;
    }

    static boolean isRetryable(ResendException ex) {
        Integer status = ex.getStatusCode();
        if (status == null) {
            return true;
        }
        if (status == 429) {
            return !NOT_RETRYABLE_429.contains(ex.getErrorName());
        }
        if (status == 409) {
            return "concurrent_idempotent_requests".equals(ex.getErrorName());
        }
        return status >= 500;
    }

    private long backoff(int attempt) {
        long base = properties.retryBackoffMillis() * (1L << (attempt - 1));
        return base + ThreadLocalRandom.current().nextLong(base / 2 + 1);
    }

    private static String describe(ResendException ex) {
        String name = ex.getErrorName() == null ? "error_de_red" : ex.getErrorName();
        return ex.getStatusCode() == null ? name : ex.getStatusCode() + " " + name;
    }
}
