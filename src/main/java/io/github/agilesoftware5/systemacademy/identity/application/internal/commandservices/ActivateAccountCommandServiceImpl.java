package io.github.agilesoftware5.systemacademy.identity.application.internal.commandservices;

import io.github.agilesoftware5.systemacademy.identity.application.commandservices.ActivateAccountCommandService;
import io.github.agilesoftware5.systemacademy.identity.domain.model.aggregates.User;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.ActivateAccountCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.CredentialPurpose;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.CredentialTokenRepository;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.UserRepository;
import io.github.agilesoftware5.systemacademy.identity.domain.services.CredentialTokenCodec;
import io.github.agilesoftware5.systemacademy.identity.domain.services.PasswordEncoder;
import io.github.agilesoftware5.systemacademy.identity.domain.services.PasswordPolicy;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationError;
import io.github.agilesoftware5.systemacademy.shared.domain.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
public class ActivateAccountCommandServiceImpl implements ActivateAccountCommandService {

    static final String INVALID_LINK = "el enlace no es válido o ya venció";

    private static final Logger log = LoggerFactory.getLogger(ActivateAccountCommandServiceImpl.class);

    private final UserRepository users;
    private final CredentialTokenRepository tokens;
    private final CredentialTokenCodec codec;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public ActivateAccountCommandServiceImpl(UserRepository users, CredentialTokenRepository tokens, CredentialTokenCodec codec,
                                             PasswordEncoder encoder, Clock clock) {
        this.users = users;
        this.tokens = tokens;
        this.codec = codec;
        this.encoder = encoder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Result<User> handle(ActivateAccountCommand command) {
        var violation = PasswordPolicy.violation(command.rawPassword());
        if (violation.isPresent()) {
            return Result.failure(ApplicationError.validationError(violation.get()));
        }
        if (command.token() == null || command.token().isBlank()) {
            return Result.failure(ApplicationError.validationError(INVALID_LINK));
        }
        var now = clock.instant();
        var owner = tokens.consume(codec.hash(command.token()), CredentialPurpose.ACTIVATION, now);
        var user = owner.flatMap(users::findById).filter(User::isPendingActivation);
        if (user.isEmpty()) {
            log.warn("activación con enlace inválido, vencido o ya usado");
            return Result.failure(ApplicationError.validationError(INVALID_LINK));
        }
        user.get().completeActivation(encoder.encode(command.rawPassword()), now);
        var saved = users.save(user.get());
        log.info("cuenta activada userId={} role={}", saved.getId(), saved.getRole());
        return Result.success(saved);
    }
}
