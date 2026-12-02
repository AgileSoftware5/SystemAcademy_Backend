package io.github.agilesoftware5.systemacademy.notifications.infrastructure;

import io.github.agilesoftware5.systemacademy.notifications.domain.services.EmailSender;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.config.NotificationsConfig;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.sender.GuardedEmailSender;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.sender.LoggingEmailSender;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.sender.ResendEmailSender;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationsConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(NotificationsConfig.class);

    @Test
    void defaultsToLogModeWithoutAnyConfiguration() {
        runner.run(context -> assertThat(context.getBean(EmailSender.class)).isInstanceOf(LoggingEmailSender.class));
    }

    @Test
    void emptyAllowedRecipientsBindsToAnEmptyList() {
        runner.withPropertyValues("app.notifications.allowed-recipients=").run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void nonProductionResendIsGuardedByTheAllowedList() {
        runner.withPropertyValues(
                "app.notifications.mode=RESEND",
                "app.notifications.environment=dev",
                "app.notifications.api-key=re_test",
                "app.notifications.allowed-recipients=luis@gmail.com,ana@gmail.com")
                .run(context -> assertThat(context.getBean(EmailSender.class)).isInstanceOf(GuardedEmailSender.class));
    }

    @Test
    void productionSendsStraightThroughResend() {
        runner.withPropertyValues(
                "app.notifications.mode=RESEND",
                "app.notifications.environment=prod",
                "app.notifications.api-key=re_test",
                "app.notifications.frontend-base-url=https://criteria.angelanampa.dev")
                .run(context -> assertThat(context.getBean(EmailSender.class)).isInstanceOf(ResendEmailSender.class));
    }

    @Test
    void startupFailsWhenResendHasNoApiKey() {
        runner.withPropertyValues("app.notifications.mode=RESEND", "app.notifications.environment=prod", "app.notifications.api-key=")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasRootCauseMessage("RESEND_API_KEY es obligatoria con app.notifications.mode=RESEND");
                });
    }

    @Test
    void startupFailsWhenLogModeRunsInProduction() {
        runner.withPropertyValues("app.notifications.mode=LOG", "app.notifications.environment=prod")
                .run(context -> assertThat(context).hasFailed());
    }
}
