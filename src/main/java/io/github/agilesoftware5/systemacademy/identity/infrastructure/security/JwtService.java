package io.github.agilesoftware5.systemacademy.identity.infrastructure.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.Date;

/** Firma y valida tokens JWT. Único punto que conoce la librería jjwt. */
@Component
public class JwtService {

    private final SecretKey signingKey;
    private final long expirationMinutes;

    public JwtService(JwtProperties properties) {
        this.signingKey = Keys.hmacShaKeyFor(properties.secret().getBytes());
        this.expirationMinutes = properties.expirationMinutes();
    }

    public String generate(String subject, String role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(subject)
                .claim("role", role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expirationMinutes, ChronoUnit.MINUTES)))
                .signWith(signingKey)
                .compact();
    }

    static final String MFA_CHALLENGE_CLAIM = "mfa_challenge";

    /** Desafío de segundo factor: demuestra que la contraseña fue correcta, vence pronto y no sirve como sesión. */
    public String generateMfaChallenge(String subject, long validityMinutes) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(subject)
                .claim(MFA_CHALLENGE_CLAIM, true)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(validityMinutes, ChronoUnit.MINUTES)))
                .signWith(signingKey)
                .compact();
    }

    public static boolean isMfaChallenge(Claims claims) {
        return claims.get(MFA_CHALLENGE_CLAIM) != null;
    }

    public Claims parse(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
