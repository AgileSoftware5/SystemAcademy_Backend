package io.github.agilesoftware5.systemacademy.notifications.infrastructure;

import com.resend.core.exception.ResendException;
import com.resend.core.net.RequestOptions;
import com.resend.services.emails.model.CreateEmailOptions;
import com.resend.services.emails.model.CreateEmailResponse;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.DeliveryOutcome.DeliveryStatus;
import io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects.EmailMessage;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.config.NotificationsProperties;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.config.NotificationsProperties.Mode;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.sender.ResendEmailSender;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ResendEmailSenderTest {

    private final List<CreateEmailOptions> sentOptions = new ArrayList<>();
    private final List<RequestOptions> sentRequests = new ArrayList<>();
    private final List<Long> sleeps = new ArrayList<>();
    private final List<ResendException> failures = new ArrayList<>();

    private final NotificationsProperties properties = new NotificationsProperties(
            Mode.RESEND, "dev", "re_test", "Criteria Dev", "criteria-dev@angelanampa.dev", "[DEV] ", List.of(), 3, 10, 5, "https://criteria.test", "", "");

    private ResendEmailSender sender() {
        return new ResendEmailSender((options, request) -> {
            sentOptions.add(options);
            sentRequests.add(request);
            if (!failures.isEmpty()) {
                throw failures.remove(0);
            }
            return new CreateEmailResponse("msg-1");
        }, properties, sleeps::add);
    }

    private static EmailMessage message() {
        return new EmailMessage("ana@example.com", "Activa tu cuenta", "<p>hola</p>", "hola", "activate/42", "soporte@example.com",
                Map.of("template", "activate-account"));
    }

    private static ResendException error(int status, String name) {
        return new ResendException("error", status, "{\"name\":\"" + name + "\",\"message\":\"m\"}");
    }

    @Test
    void buildsTheRequestFromTheEnvironmentConfiguration() {
        var outcome = sender().send(message());

        assertThat(outcome.status()).isEqualTo(DeliveryStatus.SENT);
        assertThat(outcome.providerId()).isEqualTo("msg-1");
        var options = sentOptions.get(0);
        assertThat(options.getFrom()).isEqualTo("Criteria Dev <criteria-dev@angelanampa.dev>");
        assertThat(options.getSubject()).isEqualTo("[DEV] Activa tu cuenta");
        assertThat(options.getTo()).containsExactly("ana@example.com");
        assertThat(options.getReplyTo()).containsExactly("soporte@example.com");
        assertThat(options.getTags()).extracting(t -> t.getName() + "=" + t.getValue())
                .containsExactlyInAnyOrder("env=dev", "template=activate-account");
        assertThat(sentRequests.get(0).getIdempotencyKey()).isEqualTo("activate/42");
    }

    @Test
    void retriesTransientFailuresWithBackoff() {
        failures.add(error(500, "application_error"));
        failures.add(error(429, "rate_limit_exceeded"));

        var outcome = sender().send(message());

        assertThat(outcome.isSent()).isTrue();
        assertThat(sentOptions).hasSize(3);
        assertThat(sleeps).hasSize(2);
        assertThat(sleeps.get(1)).isGreaterThan(sleeps.get(0) / 2);
        assertThat(sentRequests).extracting(RequestOptions::getIdempotencyKey).containsOnly("activate/42");
    }

    @Test
    void retriesWhenAnotherRequestHoldsTheSameIdempotencyKey() {
        failures.add(error(409, "concurrent_idempotent_requests"));

        assertThat(sender().send(message()).isSent()).isTrue();
    }

    @Test
    void doesNotRetryClientErrors() {
        failures.add(error(422, "invalid_parameter"));

        var outcome = sender().send(message());

        assertThat(outcome.status()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(outcome.detail()).isEqualTo("422 invalid_parameter");
        assertThat(sentOptions).hasSize(1);
        assertThat(sleeps).isEmpty();
    }

    @Test
    void doesNotRetryWhenTheQuotaIsExhausted() {
        failures.add(error(429, "daily_quota_exceeded"));

        var outcome = sender().send(message());

        assertThat(outcome.status()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(sentOptions).hasSize(1);
    }

    @Test
    void doesNotRetryAConflictingPayloadForTheSameKey() {
        failures.add(error(409, "invalid_idempotent_request"));

        assertThat(sender().send(message()).status()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(sentOptions).hasSize(1);
    }

    @Test
    void givesUpAfterTheConfiguredAttempts() {
        failures.add(error(503, "service_unavailable"));
        failures.add(error(503, "service_unavailable"));
        failures.add(error(503, "service_unavailable"));

        var outcome = sender().send(message());

        assertThat(outcome.status()).isEqualTo(DeliveryStatus.FAILED);
        assertThat(sentOptions).hasSize(3);
    }

    @Test
    void treatsAnErrorWithoutStatusAsANetworkFailureAndRetries() {
        failures.add(new ResendException("timeout", new RuntimeException("timeout")));

        assertThat(sender().send(message()).isSent()).isTrue();
        assertThat(sentOptions).hasSize(2);
    }
}
