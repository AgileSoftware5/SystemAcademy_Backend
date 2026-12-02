package io.github.agilesoftware5.systemacademy.identity.application.internal.commandservices;

import io.github.agilesoftware5.systemacademy.identity.application.commandservices.InviteUserCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.internal.CredentialTokenIssuer;
import io.github.agilesoftware5.systemacademy.identity.domain.model.aggregates.User;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.InviteUserCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.CredentialPurpose;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Email;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.UserRepository;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationError;
import io.github.agilesoftware5.systemacademy.shared.domain.Result;
import io.github.agilesoftware5.systemacademy.shared.domain.events.UserInvitedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InviteUserCommandServiceImpl implements InviteUserCommandService {

    private static final Logger log = LoggerFactory.getLogger(InviteUserCommandServiceImpl.class);

    private final UserRepository users;
    private final CredentialTokenIssuer issuer;
    private final ApplicationEventPublisher events;

    public InviteUserCommandServiceImpl(UserRepository users, CredentialTokenIssuer issuer, ApplicationEventPublisher events) {
        this.users = users;
        this.issuer = issuer;
        this.events = events;
    }

    @Override
    @Transactional
    public Result<User> handle(InviteUserCommand command) {
        try {
            var email = new Email(command.email());
            if (users.existsByEmail(email)) {
                return Result.failure(ApplicationError.conflict("ya existe un usuario con ese email"));
            }
            var user = users.save(User.invite(email, command.fullName(), command.role()));
            var issued = issuer.issue(user, CredentialPurpose.ACTIVATION);
            events.publishEvent(new UserInvitedEvent(user.getId(), issued.token().id(), email.value(), user.getFullName(),
                    command.inviterLabel(), issued.rawToken(), issued.token().expiresAt()));
            log.info("usuario invitado id={} role={}", user.getId(), user.getRole());
            return Result.success(user);
        } catch (IllegalArgumentException ex) {
            return Result.failure(ApplicationError.validationError(ex.getMessage()));
        }
    }
}
