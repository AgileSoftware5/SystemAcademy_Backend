package io.github.agilesoftware5.systemacademy.identity.application.internal.commandservices;

import io.github.agilesoftware5.systemacademy.identity.application.commandservices.MfaCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.internal.MfaVerifier;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.DisableMfaCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.EnableMfaCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.RegenerateRecoveryCodesCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.SetupMfaCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.MfaSetup;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.OtpAuthUri;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.MfaCredentialRepository;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.RecoveryCodeRepository;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.UserRepository;
import io.github.agilesoftware5.systemacademy.identity.domain.services.MfaSecretCipher;
import io.github.agilesoftware5.systemacademy.identity.domain.services.PasswordEncoder;
import io.github.agilesoftware5.systemacademy.identity.domain.services.RecoveryCodes;
import io.github.agilesoftware5.systemacademy.identity.domain.services.TotpService;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationError;
import io.github.agilesoftware5.systemacademy.shared.domain.Result;
import io.github.agilesoftware5.systemacademy.shared.domain.events.MfaChangedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

@Service
public class MfaCommandServiceImpl implements MfaCommandService {

    static final int RECOVERY_CODE_COUNT = 10;
    static final String WRONG_CODE = "el código no es correcto";
    static final String WRONG_PASSWORD = "la contraseña no es correcta";

    private static final Logger log = LoggerFactory.getLogger(MfaCommandServiceImpl.class);

    private final UserRepository users;
    private final MfaCredentialRepository credentials;
    private final RecoveryCodeRepository recoveryRepository;
    private final MfaSecretCipher cipher;
    private final TotpService totp;
    private final RecoveryCodes codes;
    private final MfaVerifier verifier;
    private final PasswordEncoder encoder;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final String issuer;

    public MfaCommandServiceImpl(UserRepository users, MfaCredentialRepository credentials, RecoveryCodeRepository recoveryRepository,
                                 MfaSecretCipher cipher, TotpService totp, RecoveryCodes codes, MfaVerifier verifier, PasswordEncoder encoder,
                                 ApplicationEventPublisher events, Clock clock, @Value("${app.mfa.issuer:Criteria}") String issuer) {
        this.users = users;
        this.credentials = credentials;
        this.recoveryRepository = recoveryRepository;
        this.cipher = cipher;
        this.totp = totp;
        this.codes = codes;
        this.verifier = verifier;
        this.encoder = encoder;
        this.events = events;
        this.clock = clock;
        this.issuer = issuer;
    }

    @Override
    @Transactional
    public Result<MfaSetup> setup(SetupMfaCommand command) {
        var user = users.findById(command.userId()).orElse(null);
        if (user == null) {
            return Result.failure(ApplicationError.notFound("usuario no encontrado"));
        }
        byte[] secret = totp.newSecret();
        if (!credentials.savePending(user.getId(), cipher.encrypt(secret, user.getId()), clock.instant())) {
            return Result.failure(ApplicationError.conflict("la verificación en dos pasos ya está activa"));
        }
        String base32 = totp.toBase32(secret);
        return Result.success(new MfaSetup(base32, OtpAuthUri.totp(issuer, user.getEmail().value(), base32)));
    }

    @Override
    @Transactional
    public Result<List<String>> enable(EnableMfaCommand command) {
        var user = users.findById(command.userId()).orElse(null);
        if (user == null) {
            return Result.failure(ApplicationError.notFound("usuario no encontrado"));
        }
        if (!verifier.attemptAllowed(user.getId())) {
            return Result.failure(tooMany());
        }
        var pending = credentials.find(user.getId()).filter(c -> !c.isEnabled()).orElse(null);
        if (pending == null) {
            return Result.failure(ApplicationError.businessRuleViolation("primero genera el código QR para activar la verificación"));
        }
        var now = clock.instant();
        var step = totp.matchingStep(cipher.decrypt(pending.encryptedSecret(), user.getId()), command.code() == null ? "" : command.code().trim(), now);
        if (step.isEmpty() || !credentials.enable(user.getId(), step.getAsLong(), now)) {
            verifier.recordFailure(user.getId());
            return Result.failure(ApplicationError.businessRuleViolation(WRONG_CODE));
        }
        List<String> recovery = newRecoveryCodes(user.getId());
        events.publishEvent(new MfaChangedEvent(user.getId(), user.getEmail().value(), user.getFullName(), true, now));
        log.info("verificación en dos pasos activada userId={}", user.getId());
        return Result.success(recovery);
    }

    @Override
    @Transactional
    public Result<Void> disable(DisableMfaCommand command) {
        var checked = reauthenticate(command.userId(), command.password(), command.code());
        if (checked.isFailure()) {
            return Result.failure(checked.getError());
        }
        var user = checked.getValue();
        credentials.delete(user.getId());
        recoveryRepository.deleteAll(user.getId());
        events.publishEvent(new MfaChangedEvent(user.getId(), user.getEmail().value(), user.getFullName(), false, clock.instant()));
        log.info("verificación en dos pasos desactivada userId={}", user.getId());
        return Result.success(null);
    }

    @Override
    @Transactional
    public Result<List<String>> regenerateRecoveryCodes(RegenerateRecoveryCodesCommand command) {
        var checked = reauthenticate(command.userId(), command.password(), command.code());
        if (checked.isFailure()) {
            return Result.failure(checked.getError());
        }
        return Result.success(newRecoveryCodes(checked.getValue().getId()));
    }

    /** Cambiar el segundo factor exige contraseña y un código vigente: una sesión robada no basta. */
    private Result<io.github.agilesoftware5.systemacademy.identity.domain.model.aggregates.User> reauthenticate(UUID userId, String password, String code) {
        var user = users.findById(userId).orElse(null);
        if (user == null) {
            return Result.failure(ApplicationError.notFound("usuario no encontrado"));
        }
        if (!verifier.attemptAllowed(userId)) {
            return Result.failure(tooMany());
        }
        if (!user.hasPassword() || password == null || !encoder.matches(password, user.getPasswordHash())) {
            verifier.recordFailure(userId);
            return Result.failure(ApplicationError.businessRuleViolation(WRONG_PASSWORD));
        }
        if (!verifier.verify(userId, code).accepted()) {
            return Result.failure(ApplicationError.businessRuleViolation(WRONG_CODE));
        }
        return Result.success(user);
    }

    private List<String> newRecoveryCodes(UUID userId) {
        List<String> plain = codes.generate(RECOVERY_CODE_COUNT);
        recoveryRepository.replaceAll(userId, plain.stream().map(c -> codes.hash(codes.normalize(c))).toList(), clock.instant());
        return plain;
    }

    private static ApplicationError tooMany() {
        return ApplicationError.tooManyRequests("demasiados intentos, espera unos minutos");
    }
}
