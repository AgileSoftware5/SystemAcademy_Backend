package io.github.agilesoftware5.systemacademy.notifications.infrastructure;

import io.github.agilesoftware5.systemacademy.notifications.infrastructure.config.NotificationsProperties;
import io.github.agilesoftware5.systemacademy.notifications.infrastructure.config.NotificationsProperties.Mode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationsPropertiesTest {

    private static NotificationsProperties with(Mode mode, String environment, String apiKey, int attempts) {
        return new NotificationsProperties(mode, environment, apiKey, "Criteria", "criteria@angelanampa.dev", "", List.of(), attempts, 500, 10, "https://criteria.test", "", "");
    }

    @Test
    void resendModeRequiresAnApiKey() {
        assertThatThrownBy(() -> with(Mode.RESEND, "dev", " ", 3)).isInstanceOf(IllegalStateException.class).hasMessageContaining("RESEND_API_KEY");
        assertThatThrownBy(() -> with(Mode.RESEND, "dev", null, 3)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void logModeIsRejectedInProduction() {
        assertThatThrownBy(() -> with(Mode.LOG, "prod", null, 3)).isInstanceOf(IllegalStateException.class).hasMessageContaining("producción");
    }

    @Test
    void requiresAtLeastOneAttempt() {
        assertThatThrownBy(() -> with(Mode.LOG, "local", null, 0)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void acceptsTheValidCombinations() {
        assertThat(with(Mode.LOG, "local", null, 3).production()).isFalse();
        assertThat(with(Mode.RESEND, "prod", "re_x", 3).production()).isTrue();
        assertThat(with(Mode.RESEND, "dev", "re_x", 1).fromHeader()).isEqualTo("Criteria <criteria@angelanampa.dev>");
    }

    @Test
    void theFrontendUrlMustBeHttpAndHttpsInProduction() {
        assertThatThrownBy(() -> new NotificationsProperties(Mode.RESEND, "prod", "re_x", "C", "c@angelanampa.dev", "", List.of(), 3, 500, 10, "http://criteria.test", "", ""))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("https");
        assertThatThrownBy(() -> new NotificationsProperties(Mode.LOG, "local", null, "C", "c@angelanampa.dev", "", List.of(), 3, 500, 10, "criteria.test", "", ""))
                .isInstanceOf(IllegalStateException.class);
        assertThat(new NotificationsProperties(Mode.LOG, "local", null, "C", "c@angelanampa.dev", "", List.of(), 3, 500, 10, "http://localhost:4200", "", "").frontendBaseUrl())
                .isEqualTo("http://localhost:4200");
    }

    @Test
    void knowsWhenItRunsLocally() {
        assertThat(with(Mode.LOG, "local", null, 3).local()).isTrue();
        assertThat(with(Mode.RESEND, "dev", "re_x", 3).local()).isFalse();
    }
}
