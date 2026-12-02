package io.github.agilesoftware5.systemacademy.identity.infrastructure.security;

import com.eatthepath.otp.TimeBasedOneTimePasswordGenerator;
import io.github.agilesoftware5.systemacademy.identity.domain.services.TotpService;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.OptionalLong;
import javax.crypto.spec.SecretKeySpec;

/** TOTP de RFC 6238 con HMAC-SHA1, 6 dígitos y pasos de 30 s. Acepta el paso actual y uno anterior. */
@Component
public class JavaOtpTotpService implements TotpService {

    private static final int SECRET_BYTES = 20;
    private static final long STEP_SECONDS = 30;

    private final TimeBasedOneTimePasswordGenerator generator = new TimeBasedOneTimePasswordGenerator(Duration.ofSeconds(STEP_SECONDS), 6);
    private final SecureRandom random = new SecureRandom();

    @Override
    public byte[] newSecret() {
        byte[] secret = new byte[SECRET_BYTES];
        random.nextBytes(secret);
        return secret;
    }

    @Override
    public String toBase32(byte[] secret) {
        return Base32.encode(secret);
    }

    @Override
    public long currentStep(Instant now) {
        return Math.floorDiv(now.getEpochSecond(), STEP_SECONDS);
    }

    @Override
    public OptionalLong matchingStep(byte[] secret, String code, Instant now) {
        if (code == null || !code.matches("\\d{6}")) {
            return OptionalLong.empty();
        }
        var key = new SecretKeySpec(secret, generator.getAlgorithm());
        long current = currentStep(now);
        OptionalLong match = OptionalLong.empty();
        for (long step = current; step >= current - 1; step--) {
            String expected = generate(key, step);
            if (MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), code.getBytes(StandardCharsets.UTF_8)) && match.isEmpty()) {
                match = OptionalLong.of(step);
            }
        }
        return match;
    }

    private String generate(SecretKeySpec key, long step) {
        try {
            return generator.generateOneTimePasswordString(key, Instant.ofEpochSecond(step * STEP_SECONDS));
        } catch (InvalidKeyException ex) {
            throw new IllegalStateException("secreto TOTP inválido", ex);
        }
    }
}
