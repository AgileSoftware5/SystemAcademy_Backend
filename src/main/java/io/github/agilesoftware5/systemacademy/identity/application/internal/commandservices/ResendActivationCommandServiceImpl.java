package io.github.agilesoftware5.systemacademy.identity.application.internal.commandservices;

import io.github.agilesoftware5.systemacademy.identity.application.commandservices.ResendActivationCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.internal.CredentialTokenIssuer;
import io.github.agilesoftware5.systemacademy.identity.domain.model.aggregates.User;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.ResendActivationCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.CredentialPurpose;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.UserRepository;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationError;
import io.github.agilesoftware5.systemacademy.shared.domain.Result;
import io.github.agilesoftware5.systemacademy.shared.domain.events.UserInvitedEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResendActivationCommandServiceImpl implements ResendActivationCommandService {

    private final UserRepository users;
    private final CredentialTokenIssuer issuer;
    private final ApplicationEventPublisher events;

    public ResendActivationCommandServiceImpl(UserRepository users, CredentialTokenIssuer issuer, ApplicationEventPublisher events) {
        this.users = users;
        this.issuer = issuer;
        this.events = events;
    }

    @Override
    @Transactional
    public Result<User> handle(ResendActivationCommand command) {
        var user = users.findById(command.userId()).orElse(null);
        if (user == null) {
            return Result.failure(ApplicationError.notFound("usuario no encontrado"));
        }
        if (!user.isPendingActivation()) {
            return Result.failure(ApplicationError.businessRuleViolation("la cuenta ya fue activada"));
        }
        if (issuer.limitReached(user, CredentialPurpose.ACTIVATION)) {
            return Result.failure(ApplicationError.businessRuleViolation("ya se enviaron varias invitaciones, intenta de nuevo más tarde"));
        }
        var issued = issuer.issue(user, CredentialPurpose.ACTIVATION);
        events.publishEvent(new UserInvitedEvent(user.getId(), issued.token().id(), user.getEmail().value(), user.getFullName(),
                command.inviterLabel(), issued.rawToken(), issued.token().expiresAt()));
        return Result.success(user);
    }
}
