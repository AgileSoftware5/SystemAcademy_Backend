package io.github.agilesoftware5.systemacademy.identity.infrastructure.security;

import io.github.agilesoftware5.systemacademy.identity.infrastructure.config.MfaProperties;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class JwtMfaChallengeIssuerTest {

    private static final String KEY = "bG9jYWwtb25seS1tZmEta2V5LTMyLWJ5dGVzLXh4eHg=";
    private final JwtService jwt = new JwtService(new JwtProperties("test-only-secret-with-at-least-32-characters", 60));
    private final JwtMfaChallengeIssuer issuer = new JwtMfaChallengeIssuer(jwt, new MfaProperties(KEY, "Criteria", 5));

    @Test
    void aChallengeVerifiesBackToItsUser() {
        var user = UUID.randomUUID();

        assertThat(issuer.verify(issuer.issue(user))).contains(user);
    }

    @Test
    void aSessionTokenIsNotAChallenge() {
        String session = jwt.generate(UUID.randomUUID().toString(), "TEACHER");

        assertThat(issuer.verify(session)).isEmpty();
    }

    @Test
    void garbageAndTamperedTokensAreRejected() {
        String token = issuer.issue(UUID.randomUUID());

        assertThat(issuer.verify("basura")).isEmpty();
        assertThat(issuer.verify("")).isEmpty();
        assertThat(issuer.verify(token.substring(0, token.length() - 3) + "abc")).isEmpty();
    }

    @Test
    void anExpiredChallengeIsRejected() {
        String expired = jwt.generateMfaChallenge(UUID.randomUUID().toString(), -1);

        assertThat(issuer.verify(expired)).isEmpty();
    }

    @Test
    void aChallengeSignedWithAnotherKeyIsRejected() {
        var other = new JwtService(new JwtProperties("another-secret-with-at-least-32-characters!!", 60));

        assertThat(issuer.verify(other.generateMfaChallenge(UUID.randomUUID().toString(), 5))).isEmpty();
    }
}
