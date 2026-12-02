package io.github.agilesoftware5.systemacademy.identity.support;

import io.github.agilesoftware5.systemacademy.identity.application.internal.CredentialTokenIssuer;
import io.github.agilesoftware5.systemacademy.identity.application.internal.commandservices.ActivateAccountCommandServiceImpl;
import io.github.agilesoftware5.systemacademy.identity.application.internal.commandservices.InviteUserCommandServiceImpl;
import io.github.agilesoftware5.systemacademy.identity.application.internal.commandservices.RequestPasswordResetCommandServiceImpl;
import io.github.agilesoftware5.systemacademy.identity.application.internal.commandservices.ResendActivationCommandServiceImpl;
import io.github.agilesoftware5.systemacademy.identity.application.internal.commandservices.ResetPasswordCommandServiceImpl;
import io.github.agilesoftware5.systemacademy.identity.domain.model.aggregates.User;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.InviteUserCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Role;
import io.github.agilesoftware5.systemacademy.identity.domain.services.CredentialTokenCodec;
import io.github.agilesoftware5.systemacademy.identity.domain.services.PasswordEncoder;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.security.SecureCredentialTokenCodec;
import io.github.agilesoftware5.systemacademy.shared.domain.events.UserInvitedEvent;

import java.time.Instant;

public class CredentialFixture {

    public static final String STRONG_PASSWORD = "una frase larga y segura";

    public final MutableClock clock = new MutableClock(Instant.parse("2026-12-02T15:00:00Z"));
    public final InMemoryUsers users = new InMemoryUsers();
    public final InMemoryCredentialTokens tokens = new InMemoryCredentialTokens();
    public final CapturingEvents events = new CapturingEvents();
    public final CredentialTokenCodec codec = new SecureCredentialTokenCodec();
    public final PasswordEncoder encoder = new PasswordEncoder() {
        @Override
        public String encode(String rawPassword) {
            return "enc:" + rawPassword;
        }

        @Override
        public boolean matches(String rawPassword, String encodedPassword) {
            return encodedPassword != null && encodedPassword.equals("enc:" + rawPassword);
        }
    };
    public final CredentialTokenIssuer issuer = new CredentialTokenIssuer(tokens, codec, clock);

    public final InviteUserCommandServiceImpl invite = new InviteUserCommandServiceImpl(users, issuer, events);
    public final ActivateAccountCommandServiceImpl activate = new ActivateAccountCommandServiceImpl(users, tokens, codec, encoder, clock);
    public final RequestPasswordResetCommandServiceImpl requestReset = new RequestPasswordResetCommandServiceImpl(users, issuer, events);
    public final ResetPasswordCommandServiceImpl reset = new ResetPasswordCommandServiceImpl(users, tokens, codec, encoder, events, clock);
    public final ResendActivationCommandServiceImpl resend = new ResendActivationCommandServiceImpl(users, issuer, events);

    public UserInvitedEvent inviteTeacher(String email) {
        var result = invite.handle(new InviteUserCommand(email, "Ana Pérez", Role.TEACHER, "Colegio San Martín"));
        if (result.isFailure()) {
            throw new AssertionError(result.getError().message());
        }
        return events.of(UserInvitedEvent.class).get(events.of(UserInvitedEvent.class).size() - 1);
    }

    public User activeUser(String email) {
        var invited = inviteTeacher(email);
        var result = activate.handle(new io.github.agilesoftware5.systemacademy.identity.domain.model.commands.ActivateAccountCommand(invited.rawToken(), STRONG_PASSWORD));
        return result.getValue();
    }
}
