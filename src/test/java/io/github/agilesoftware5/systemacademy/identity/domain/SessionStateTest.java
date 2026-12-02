package io.github.agilesoftware5.systemacademy.identity.domain;

import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.SessionState;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class SessionStateTest {

    private static final Instant CHANGED = Instant.parse("2026-12-02T15:00:30.500Z");

    @Test
    void anInactiveAccountNeverAcceptsASession() {
        assertThat(new SessionState(false, null).accepts(Instant.now())).isFalse();
    }

    @Test
    void withoutAPasswordChangeAnyIssuedTokenIsAccepted() {
        assertThat(new SessionState(true, null).accepts(Instant.parse("2020-01-01T00:00:00Z"))).isTrue();
    }

    @Test
    void aTokenIssuedBeforeThePasswordChangeIsRejected() {
        assertThat(new SessionState(true, CHANGED).accepts(Instant.parse("2026-12-02T15:00:10Z"))).isFalse();
    }

    @Test
    void aTokenIssuedAfterThePasswordChangeIsAccepted() {
        assertThat(new SessionState(true, CHANGED).accepts(Instant.parse("2026-12-02T15:05:00Z"))).isTrue();
    }

    @Test
    void theSameSecondIsAcceptedBecauseTheTokenOnlyKeepsSeconds() {
        assertThat(new SessionState(true, CHANGED).accepts(Instant.parse("2026-12-02T15:00:30Z"))).isTrue();
    }
}
