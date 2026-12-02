package io.github.agilesoftware5.systemacademy.identity.application.internal.commandservices;

import io.github.agilesoftware5.systemacademy.identity.application.commandservices.ResetPasswordCommandService;
import io.github.agilesoftware5.systemacademy.identity.domain.model.aggregates.User;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.ResetPasswordCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.CredentialPurpose;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.CredentialTokenRepository;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.UserRepository;
import io.github.agilesoftware5.systemacademy.identity.domain.services.CredentialTokenCodec;
import io.github.agilesoftware5.systemacademy.identity.domain.services.PasswordEncoder;
import io.github.agilesoftware5.systemacademy.identity.domain.services.PasswordPolicy;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationError;
import io.github.agilesoftware5.systemacademy.shared.domain.Result;
import io.github.agilesoftware5.systemacademy.shared.domain.events.PasswordChangedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
public class ResetPasswordCommandServiceImpl implements ResetPasswordCommandService {

    private static final Logger log = LoggerFactory.getLogger(ResetPasswordCommandServiceImpl.class);

    private final UserRepository users;
    private final CredentialTokenRepository tokens;
    private final CredentialTokenCodec codec;
    private final PasswordEncoder encoder;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ResetPasswordCommandServiceImpl(UserRepository users, CredentialTokenRepository tokens, CredentialTokenCodec codec,
                                           PasswordEncoder encoder, ApplicationEventPublisher events, Clock clock) {
        this.users = users;
        this.tokens = tokens;
        this.codec = codec;
        this.encoder = encoder;
        this.events = events;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Result<User> handle(ResetPasswordCommand command) {
        var violation = PasswordPolicy.violation(command.rawPassword());
        if (violation.isPresent()) {
            return Result.failure(ApplicationError.validationError(violation.get()));
        }
        if (command.token() == null || command.token().isBlank()) {
            return Result.failure(ApplicationError.validationError(ActivateAccountCommandServiceImpl.INVALID_LINK));
        }
        var now = clock.instant();
        var owner = tokens.consume(codec.hash(command.token()), CredentialPurpose.PASSWORD_RESET, now);
        var user = owner.flatMap(users::findById).filter(candidate -> !candidate.isPendingActivation());
        if (user.isEmpty()) {
            log.warn("restablecimiento con enlace inválido, vencido o ya usado");
            return Result.failure(ApplicationError.validationError(ActivateAccountCommandServiceImpl.INVALID_LINK));
        }
        var target = user.get();
        target.changePassword(encoder.encode(command.rawPassword()), now);
        var saved = users.save(target);
        tokens.invalidateOutstanding(saved.getId(), CredentialPurpose.PASSWORD_RESET, now);
        events.publishEvent(new PasswordChangedEvent(saved.getId(), saved.getEmail().value(), saved.getFullName(), now));
        log.info("contraseña restablecida userId={}", saved.getId());
        return Result.success(saved);
    }
}
