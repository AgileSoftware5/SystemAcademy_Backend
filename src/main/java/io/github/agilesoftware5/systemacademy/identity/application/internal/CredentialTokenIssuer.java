package io.github.agilesoftware5.systemacademy.identity.application.internal;

import io.github.agilesoftware5.systemacademy.identity.domain.model.aggregates.User;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.CredentialPurpose;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.CredentialToken;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.CredentialTokenRepository;
import io.github.agilesoftware5.systemacademy.identity.domain.services.CredentialTokenCodec;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** Emite tokens de un solo uso: anula los pendientes del mismo propósito y guarda solo el hash del nuevo. */
@Component
public class CredentialTokenIssuer {

    static final int MAX_PER_HOUR = 3;

    public record Issued(CredentialToken token, String rawToken) {
    }

    private final CredentialTokenRepository tokens;
    private final CredentialTokenCodec codec;
    private final Clock clock;

    public CredentialTokenIssuer(CredentialTokenRepository tokens, CredentialTokenCodec codec, Clock clock) {
        this.tokens = tokens;
        this.codec = codec;
        this.clock = clock;
    }

    public boolean limitReached(User user, CredentialPurpose purpose) {
        Instant now = clock.instant();
        return tokens.countIssuedSince(user.getId(), purpose, now.minus(Duration.ofHours(1))) >= MAX_PER_HOUR;
    }

    public Issued issue(User user, CredentialPurpose purpose) {
        Instant now = clock.instant();
        tokens.invalidateOutstanding(user.getId(), purpose, now);
        String raw = codec.newRawToken();
        var token = CredentialToken.issue(user.getId(), purpose, codec.hash(raw), now);
        tokens.save(token);
        return new Issued(token, raw);
    }
}
