package io.github.agilesoftware5.systemacademy.identity.application.internal.commandservices;

import io.github.agilesoftware5.systemacademy.identity.application.commandservices.VerifyMfaLoginCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.internal.MfaVerifier;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.VerifyMfaLoginCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.AuthenticatedSession;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.MfaVerification;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.UserRepository;
import io.github.agilesoftware5.systemacademy.identity.domain.services.MfaChallengeIssuer;
import io.github.agilesoftware5.systemacademy.identity.domain.services.TokenIssuer;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationError;
import io.github.agilesoftware5.systemacademy.shared.domain.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class VerifyMfaLoginCommandServiceImpl implements VerifyMfaLoginCommandService {

    static final String EXPIRED = "La verificación venció. Inicia sesión de nuevo.";

    private static final Logger log = LoggerFactory.getLogger(VerifyMfaLoginCommandServiceImpl.class);

    private final MfaChallengeIssuer challenges;
    private final UserRepository users;
    private final MfaVerifier verifier;
    private final TokenIssuer tokenIssuer;

    public VerifyMfaLoginCommandServiceImpl(MfaChallengeIssuer challenges, UserRepository users, MfaVerifier verifier, TokenIssuer tokenIssuer) {
        this.challenges = challenges;
        this.users = users;
        this.verifier = verifier;
        this.tokenIssuer = tokenIssuer;
    }

    @Override
    public Result<AuthenticatedSession> handle(VerifyMfaLoginCommand command) {
        var userId = challenges.verify(command.challengeToken() == null ? "" : command.challengeToken());
        if (userId.isEmpty()) {
            return Result.failure(ApplicationError.validationError(EXPIRED));
        }
        if (!verifier.attemptAllowed(userId.get())) {
            log.warn("demasiados intentos de segundo factor userId={}", userId.get());
            return Result.failure(ApplicationError.tooManyRequests("demasiados intentos, espera unos minutos"));
        }
        var user = users.findById(userId.get()).filter(u -> u.isActive()).orElse(null);
        if (user == null) {
            return Result.failure(ApplicationError.validationError(EXPIRED));
        }
        MfaVerification verification = verifier.verify(user.getId(), command.code());
        if (!verification.accepted()) {
            log.warn("segundo factor incorrecto userId={}", user.getId());
            return Result.failure(ApplicationError.businessRuleViolation(MfaCommandServiceImpl.WRONG_CODE));
        }
        if (verification == MfaVerification.VALID_RECOVERY_CODE) {
            log.info("inicio de sesión con código de recuperación userId={}", user.getId());
        }
        return Result.success(new AuthenticatedSession(tokenIssuer.issue(user), user.getId(), user.getRole()));
    }
}
