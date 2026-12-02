package io.github.agilesoftware5.systemacademy.identity.application;

import io.github.agilesoftware5.systemacademy.identity.application.internal.commandservices.LoginCommandServiceImpl;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.LoginCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.InviteUserCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Role;
import io.github.agilesoftware5.systemacademy.identity.domain.services.PasswordEncoder;
import io.github.agilesoftware5.systemacademy.identity.support.CredentialFixture;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class LoginCommandServiceImplTest {

    private final CredentialFixture f = new CredentialFixture();
    private final AtomicInteger comparisons = new AtomicInteger();
    private final PasswordEncoder countingEncoder = new PasswordEncoder() {
        @Override
        public String encode(String rawPassword) {
            return f.encoder.encode(rawPassword);
        }

        @Override
        public boolean matches(String rawPassword, String encodedPassword) {
            comparisons.incrementAndGet();
            return f.encoder.matches(rawPassword, encodedPassword);
        }
    };
    private final LoginCommandServiceImpl login = new LoginCommandServiceImpl(f.users, countingEncoder, user -> "jwt-" + user.getId(), new io.github.agilesoftware5.systemacademy.identity.support.InMemoryMfaCredentials(), new io.github.agilesoftware5.systemacademy.identity.domain.services.MfaChallengeIssuer() {
        @Override
        public String issue(java.util.UUID userId) {
            return "challenge";
        }

        @Override
        public java.util.Optional<java.util.UUID> verify(String challengeToken) {
            return java.util.Optional.empty();
        }
    });

    @Test
    void anActiveUserWithTheRightPasswordGetsASession() {
        var user = f.activeUser("ana@colegio.edu");

        var result = login.handle(new LoginCommand("ana@colegio.edu", CredentialFixture.STRONG_PASSWORD));

        assertThat(result.isSuccess()).isTrue();
        assertThat(((io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.LoginOutcome.Authenticated) result.getValue()).session().token()).isEqualTo("jwt-" + user.getId());
    }

    @Test
    void aWrongPasswordIsRejectedWithTheGenericMessage() {
        f.activeUser("ana@colegio.edu");

        var result = login.handle(new LoginCommand("ana@colegio.edu", "contraseña equivocada"));

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError().message()).isEqualTo("email o contraseña inválidos");
    }

    @Test
    void anUnknownEmailGivesTheSameMessageAsAWrongPassword() {
        f.activeUser("ana@colegio.edu");

        var unknown = login.handle(new LoginCommand("nadie@colegio.edu", "lo que sea"));
        var wrong = login.handle(new LoginCommand("ana@colegio.edu", "contraseña equivocada"));

        assertThat(unknown.getError()).isEqualTo(wrong.getError());
    }

    @Test
    void anInvitedAccountCannotLogInAndDoesNotCrash() {
        f.invite.handle(new InviteUserCommand("pendiente@colegio.edu", "Pendiente", Role.STUDENT, null));

        var result = login.handle(new LoginCommand("pendiente@colegio.edu", "cualquier contraseña larga"));

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError().message()).isEqualTo("email o contraseña inválidos");
    }

    @Test
    void aPasswordIsAlwaysComparedSoTimingDoesNotRevealTheAccount() {
        f.invite.handle(new InviteUserCommand("pendiente@colegio.edu", "Pendiente", Role.STUDENT, null));
        comparisons.set(0);

        login.handle(new LoginCommand("nadie@colegio.edu", "x"));
        login.handle(new LoginCommand("pendiente@colegio.edu", "x"));

        assertThat(comparisons.get()).isEqualTo(2);
    }

    @Test
    void aSuspendedAccountCannotLogInEvenWithTheRightPassword() {
        var user = f.activeUser("ana@colegio.edu");
        user.suspend();

        var result = login.handle(new LoginCommand("ana@colegio.edu", CredentialFixture.STRONG_PASSWORD));

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    void theNewPasswordWorksAndTheOldOneStopsAfterAReset() {
        var user = f.activeUser("ana@colegio.edu");
        user.changePassword(f.encoder.encode("la contraseña nueva y larga"), f.clock.instant());

        assertThat(login.handle(new LoginCommand("ana@colegio.edu", "la contraseña nueva y larga")).isSuccess()).isTrue();
        assertThat(login.handle(new LoginCommand("ana@colegio.edu", CredentialFixture.STRONG_PASSWORD)).isFailure()).isTrue();
    }
}
