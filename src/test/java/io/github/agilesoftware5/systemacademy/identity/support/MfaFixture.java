package io.github.agilesoftware5.systemacademy.identity.support;

import com.eatthepath.otp.TimeBasedOneTimePasswordGenerator;
import io.github.agilesoftware5.systemacademy.identity.application.internal.MfaVerifier;
import io.github.agilesoftware5.systemacademy.identity.application.internal.commandservices.LoginCommandServiceImpl;
import io.github.agilesoftware5.systemacademy.identity.application.internal.commandservices.MfaCommandServiceImpl;
import io.github.agilesoftware5.systemacademy.identity.application.internal.commandservices.VerifyMfaLoginCommandServiceImpl;
import io.github.agilesoftware5.systemacademy.identity.domain.model.aggregates.User;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.EnableMfaCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.SetupMfaCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.services.MfaChallengeIssuer;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.config.MfaProperties;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.security.AesGcmMfaSecretCipher;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.security.JavaOtpTotpService;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.security.SecureRecoveryCodes;
import io.github.agilesoftware5.systemacademy.shared.infrastructure.ratelimit.InMemoryRateLimiter;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.spec.SecretKeySpec;

public class MfaFixture {

    public static final String KEY = "bG9jYWwtb25seS1tZmEta2V5LTMyLWJ5dGVzLXh4eHg=";

    public final CredentialFixture base = new CredentialFixture();
    public final InMemoryMfaCredentials credentials = new InMemoryMfaCredentials();
    public final InMemoryRecoveryCodes recoveryRepository = new InMemoryRecoveryCodes();
    public final JavaOtpTotpService totp = new JavaOtpTotpService();
    public final SecureRecoveryCodes codes = new SecureRecoveryCodes();
    public final AesGcmMfaSecretCipher cipher = new AesGcmMfaSecretCipher(new MfaProperties(KEY, "Criteria", 5));
    public final InMemoryRateLimiter rateLimiter = new InMemoryRateLimiter(base.clock);
    public final MfaVerifier verifier = new MfaVerifier(credentials, recoveryRepository, cipher, totp, codes, rateLimiter, base.clock);

    private final Map<String, UUID> challenges = new HashMap<>();
    public final MfaChallengeIssuer challengeIssuer = new MfaChallengeIssuer() {
        @Override
        public String issue(UUID userId) {
            String token = "challenge-" + challenges.size();
            challenges.put(token, userId);
            return token;
        }

        @Override
        public Optional<UUID> verify(String challengeToken) {
            return Optional.ofNullable(challenges.get(challengeToken));
        }
    };

    public final MfaCommandServiceImpl mfa = new MfaCommandServiceImpl(base.users, credentials, recoveryRepository, cipher, totp, codes, verifier,
            base.encoder, base.events, base.clock, "Criteria");
    public final VerifyMfaLoginCommandServiceImpl verifyLogin = new VerifyMfaLoginCommandServiceImpl(challengeIssuer, base.users, verifier, user -> "jwt-" + user.getId());
    public final LoginCommandServiceImpl login = new LoginCommandServiceImpl(base.users, base.encoder, user -> "jwt-" + user.getId(), credentials, challengeIssuer);

    private final TimeBasedOneTimePasswordGenerator generator = new TimeBasedOneTimePasswordGenerator();

    /** El código que mostraría la app autenticadora en este instante. */
    public String codeNow(UUID userId) {
        return codeAt(userId, base.clock.instant());
    }

    public String codeAt(UUID userId, Instant at) {
        byte[] secret = cipher.decrypt(credentials.find(userId).orElseThrow().encryptedSecret(), userId);
        try {
            return generator.generateOneTimePasswordString(new SecretKeySpec(secret, generator.getAlgorithm()), at);
        } catch (java.security.InvalidKeyException ex) {
            throw new AssertionError(ex);
        }
    }

    public User activeUser() {
        return base.activeUser("ana@colegio.edu");
    }

    /** Activa el segundo factor y devuelve los códigos de recuperación. */
    public List<String> enableFor(User user) {
        var setup = mfa.setup(new SetupMfaCommand(user.getId()));
        if (setup.isFailure()) {
            throw new AssertionError(setup.getError().message());
        }
        var enabled = mfa.enable(new EnableMfaCommand(user.getId(), codeNow(user.getId())));
        if (enabled.isFailure()) {
            throw new AssertionError(enabled.getError().message());
        }
        base.clock.advance(Duration.ofSeconds(60));
        return enabled.getValue();
    }
}
