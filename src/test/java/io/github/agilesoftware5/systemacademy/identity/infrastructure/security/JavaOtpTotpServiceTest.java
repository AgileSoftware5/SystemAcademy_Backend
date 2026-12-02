package io.github.agilesoftware5.systemacademy.identity.infrastructure.security;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** Vectores de RFC 6238 Apéndice B con HMAC-SHA1. Los de 8 dígitos terminan en el código de 6 que usamos. */
class JavaOtpTotpServiceTest {

    private static final byte[] RFC_SECRET = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);
    private final JavaOtpTotpService totp = new JavaOtpTotpService();

    @Test
    void matchesTheRfc6238TestVectors() {
        assertThat(totp.matchingStep(RFC_SECRET, "287082", Instant.ofEpochSecond(59))).hasValue(1);
        assertThat(totp.matchingStep(RFC_SECRET, "081804", Instant.ofEpochSecond(1111111109L))).hasValue(37037036L);
        assertThat(totp.matchingStep(RFC_SECRET, "050471", Instant.ofEpochSecond(1111111111L))).hasValue(37037037L);
        assertThat(totp.matchingStep(RFC_SECRET, "005924", Instant.ofEpochSecond(1234567890L))).hasValue(41152263L);
        assertThat(totp.matchingStep(RFC_SECRET, "279037", Instant.ofEpochSecond(2000000000L))).hasValue(66666666L);
        assertThat(totp.matchingStep(RFC_SECRET, "353130", Instant.ofEpochSecond(20000000000L))).hasValue(666666666L);
    }

    @Test
    void theStepIsThirtySecondsLong() {
        assertThat(totp.currentStep(Instant.ofEpochSecond(59))).isEqualTo(1);
        assertThat(totp.currentStep(Instant.ofEpochSecond(60))).isEqualTo(2);
        assertThat(totp.currentStep(Instant.ofEpochSecond(89))).isEqualTo(2);
    }

    @Test
    void acceptsTheCurrentCodeAndTheImmediatelyPreviousOne() {
        long at = 1234567890L;

        assertThat(totp.matchingStep(RFC_SECRET, "005924", Instant.ofEpochSecond(at))).hasValue(41152263L);
        assertThat(totp.matchingStep(RFC_SECRET, "005924", Instant.ofEpochSecond(at + 30))).hasValue(41152263L);
    }

    @Test
    void rejectsACodeTwoStepsOldOrAFutureOne() {
        assertThat(totp.matchingStep(RFC_SECRET, "005924", Instant.ofEpochSecond(1234567890L + 60))).isEmpty();
        assertThat(totp.matchingStep(RFC_SECRET, "005924", Instant.ofEpochSecond(1234567890L - 30))).isEmpty();
    }

    @Test
    void rejectsMalformedCodes() {
        long t = 1234567890L;
        for (String code : new String[]{null, "", "12345", "1234567", "abcdef", "00592 ", " 005924", "005924\n"}) {
            assertThat(totp.matchingStep(RFC_SECRET, code, Instant.ofEpochSecond(t))).as(String.valueOf(code)).isEmpty();
        }
    }

    @Test
    void newSecretsAreTwentyRandomBytes() {
        var first = totp.newSecret();
        var second = totp.newSecret();

        assertThat(first).hasSize(20);
        assertThat(first).isNotEqualTo(second);
    }
}
