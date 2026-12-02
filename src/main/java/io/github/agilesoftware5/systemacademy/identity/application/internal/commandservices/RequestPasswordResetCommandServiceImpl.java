package io.github.agilesoftware5.systemacademy.identity.application.internal.commandservices;

import io.github.agilesoftware5.systemacademy.identity.application.commandservices.RequestPasswordResetCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.internal.CredentialTokenIssuer;
import io.github.agilesoftware5.systemacademy.identity.domain.model.aggregates.User;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.RequestPasswordResetCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.CredentialPurpose;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Email;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.UserStatus;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.UserRepository;
import io.github.agilesoftware5.systemacademy.shared.domain.events.PasswordResetRequestedEvent;
import io.github.agilesoftware5.systemacademy.shared.domain.events.UserInvitedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RequestPasswordResetCommandServiceImpl implements RequestPasswordResetCommandService {

    private static final Logger log = LoggerFactory.getLogger(RequestPasswordResetCommandServiceImpl.class);

    private final UserRepository users;
    private final CredentialTokenIssuer issuer;
    private final ApplicationEventPublisher events;

    public RequestPasswordResetCommandServiceImpl(UserRepository users, CredentialTokenIssuer issuer, ApplicationEventPublisher events) {
        this.users = users;
        this.issuer = issuer;
        this.events = events;
    }

    @Override
    @Transactional
    public void handle(RequestPasswordResetCommand command) {
        Email email;
        try {
            email = new Email(command.email());
        } catch (IllegalArgumentException ex) {
            return;
        }
        users.findByEmail(email).ifPresent(this::issueFor);
    }

    private void issueFor(User user) {
        if (user.isPendingActivation()) {
            send(user, CredentialPurpose.ACTIVATION);
        } else if (user.getStatus() == UserStatus.ACTIVE) {
            send(user, CredentialPurpose.PASSWORD_RESET);
        }
    }

    private void send(User user, CredentialPurpose purpose) {
        if (issuer.limitReached(user, purpose)) {
            log.warn("recuperación omitida por exceso de solicitudes userId={}", user.getId());
            return;
        }
        var issued = issuer.issue(user, purpose);
        var token = issued.token();
        if (purpose == CredentialPurpose.ACTIVATION) {
            events.publishEvent(new UserInvitedEvent(user.getId(), token.id(), user.getEmail().value(), user.getFullName(), null,
                    issued.rawToken(), token.expiresAt()));
        } else {
            events.publishEvent(new PasswordResetRequestedEvent(user.getId(), token.id(), user.getEmail().value(), user.getFullName(),
                    issued.rawToken(), token.expiresAt()));
        }
    }
}
