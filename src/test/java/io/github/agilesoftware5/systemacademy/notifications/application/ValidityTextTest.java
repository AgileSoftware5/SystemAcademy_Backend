package io.github.agilesoftware5.systemacademy.notifications.application;

import io.github.agilesoftware5.systemacademy.notifications.application.internal.ValidityText;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class ValidityTextTest {

    @Test
    void picksTheMostNaturalUnit() {
        assertThat(ValidityText.of(Duration.ofDays(7))).isEqualTo("7 días");
        assertThat(ValidityText.of(Duration.ofDays(7).minusMillis(40))).isEqualTo("7 días");
        assertThat(ValidityText.of(Duration.ofDays(1))).isEqualTo("1 día");
        assertThat(ValidityText.of(Duration.ofHours(3))).isEqualTo("3 horas");
        assertThat(ValidityText.of(Duration.ofHours(1))).isEqualTo("1 hora");
        assertThat(ValidityText.of(Duration.ofMinutes(30))).isEqualTo("30 minutos");
        assertThat(ValidityText.of(Duration.ofMinutes(30).minusMillis(30))).isEqualTo("30 minutos");
        assertThat(ValidityText.of(Duration.ofSeconds(20))).isEqualTo("1 minuto");
        assertThat(ValidityText.of(Duration.ofMinutes(-5))).isEqualTo("1 minuto");
    }
}
