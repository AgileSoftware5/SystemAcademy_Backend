package io.github.agilesoftware5.systemacademy.identity.infrastructure.security;

import io.github.agilesoftware5.systemacademy.identity.domain.services.MfaChallengeIssuer;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.config.MfaProperties;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
public class JwtMfaChallengeIssuer implements MfaChallengeIssuer {

    private final JwtService jwtService;
    private final MfaProperties properties;

    public JwtMfaChallengeIssuer(JwtService jwtService, MfaProperties properties) {
        this.jwtService = jwtService;
        this.properties = properties;
    }

    @Override
    public String issue(UUID userId) {
        return jwtService.generateMfaChallenge(userId.toString(), properties.challengeMinutes());
    }

    @Override
    public Optional<UUID> verify(String challengeToken) {
        try {
            var claims = jwtService.parse(challengeToken);
            if (!JwtService.isMfaChallenge(claims)) {
                return Optional.empty();
            }
            return Optional.of(UUID.fromString(claims.getSubject()));
        } catch (RuntimeException ex) {
            return Optional.empty();
        }
    }
}
