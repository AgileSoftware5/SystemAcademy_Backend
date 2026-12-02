package io.github.agilesoftware5.systemacademy.identity.application.internal;

import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.MfaVerification;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.MfaCredentialRepository;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.RecoveryCodeRepository;
import io.github.agilesoftware5.systemacademy.identity.domain.services.MfaSecretCipher;
import io.github.agilesoftware5.systemacademy.identity.domain.services.RecoveryCodes;
import io.github.agilesoftware5.systemacademy.identity.domain.services.TotpService;
import io.github.agilesoftware5.systemacademy.shared.application.ratelimit.RateLimiter;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.OptionalLong;
import java.util.UUID;

/** Comprueba el segundo factor: un código de la app (que no se puede repetir) o un código de recuperación (de un solo uso). */
@Component
public class MfaVerifier {

    static final int MAX_ATTEMPTS = 5;
    static final Duration WINDOW = Duration.ofMinutes(10);

    private final MfaCredentialRepository credentials;
    private final RecoveryCodeRepository recoveryCodes;
    private final MfaSecretCipher cipher;
    private final TotpService totp;
    private final RecoveryCodes codes;
    private final RateLimiter rateLimiter;
    private final Clock clock;

    public MfaVerifier(MfaCredentialRepository credentials, RecoveryCodeRepository recoveryCodes, MfaSecretCipher cipher, TotpService totp,
                       RecoveryCodes codes, RateLimiter rateLimiter, Clock clock) {
        this.credentials = credentials;
        this.recoveryCodes = recoveryCodes;
        this.cipher = cipher;
        this.totp = totp;
        this.codes = codes;
        this.rateLimiter = rateLimiter;
        this.clock = clock;
    }

    /** Límite de fallos por cuenta, no por IP: quien adivina códigos cambia de IP, no de cuenta. Los aciertos no cuentan. */
    public boolean attemptAllowed(UUID userId) {
        return !rateLimiter.isLimited(key(userId), MAX_ATTEMPTS, WINDOW);
    }

    public void recordFailure(UUID userId) {
        rateLimiter.tryAcquire(key(userId), MAX_ATTEMPTS, WINDOW);
    }

    private static String key(UUID userId) {
        return "mfa:" + userId;
    }

    public MfaVerification verify(UUID userId, String input) {
        var result = check(userId, input);
        if (result.accepted()) {
            rateLimiter.reset(key(userId));
        } else {
            recordFailure(userId);
        }
        return result;
    }

    private MfaVerification check(UUID userId, String input) {
        var credential = credentials.find(userId).filter(c -> c.isEnabled()).orElse(null);
        if (credential == null || input == null) {
            return MfaVerification.INVALID;
        }
        var now = clock.instant();
        if (codes.looksLikeRecoveryCode(input)) {
            return recoveryCodes.consume(userId, codes.hash(codes.normalize(input)), now) ? MfaVerification.VALID_RECOVERY_CODE : MfaVerification.INVALID;
        }
        OptionalLong step = totp.matchingStep(cipher.decrypt(credential.encryptedSecret(), userId), input.trim(), now);
        if (step.isPresent() && credentials.markStepUsed(userId, step.getAsLong())) {
            return MfaVerification.VALID_TOTP;
        }
        return MfaVerification.INVALID;
    }
}
