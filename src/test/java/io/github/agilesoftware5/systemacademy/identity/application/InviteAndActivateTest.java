package io.github.agilesoftware5.systemacademy.identity.application;

import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.ActivateAccountCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.InviteUserCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.CredentialPurpose;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Email;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Role;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.UserStatus;
import io.github.agilesoftware5.systemacademy.identity.support.CredentialFixture;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationErrorCode;
import io.github.agilesoftware5.systemacademy.shared.domain.events.UserInvitedEvent;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class InviteAndActivateTest {

    private final CredentialFixture f = new CredentialFixture();

    @Test
    void invitingCreatesAPendingUserAndPublishesTheActivationLinkOnce() {
        var event = f.inviteTeacher("ana@colegio.edu");

        var user = f.users.findByEmail(new Email("ana@colegio.edu")).orElseThrow();
        assertThat(user.getStatus()).isEqualTo(UserStatus.PENDING_ACTIVATION);
        assertThat(user.hasPassword()).isFalse();
        assertThat(event.userId()).isEqualTo(user.getId());
        assertThat(event.inviterLabel()).isEqualTo("Colegio San Martín");
        assertThat(event.rawToken()).hasSizeGreaterThanOrEqualTo(40);
        assertThat(event.expiresAt()).isEqualTo(f.clock.instant().plus(CredentialPurpose.ACTIVATION.validity()));
    }

    @Test
    void theRawTokenNeverAppearsInTheEventTextOrInTheStoredHash() {
        var event = f.inviteTeacher("ana@colegio.edu");

        assertThat(event.toString()).doesNotContain(event.rawToken());
        assertThat(f.codec.hash(event.rawToken())).isNotEqualTo(event.rawToken()).hasSize(64);
    }

    @Test
    void invitingAnExistingEmailIsAConflict() {
        f.inviteTeacher("ana@colegio.edu");

        var result = f.invite.handle(new InviteUserCommand("ana@colegio.edu", "Otra Ana", Role.STUDENT, null));

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError().code()).isEqualTo(ApplicationErrorCode.CONFLICT);
        assertThat(f.events.of(UserInvitedEvent.class)).hasSize(1);
    }

    @Test
    void invitingWithAnInvalidEmailIsAValidationError() {
        var result = f.invite.handle(new InviteUserCommand("no-es-correo", "Ana", Role.STUDENT, null));

        assertThat(result.getError().code()).isEqualTo(ApplicationErrorCode.VALIDATION_ERROR);
        assertThat(f.events.isEmpty()).isTrue();
    }

    @Test
    void activatingWithTheLinkSetsThePasswordAndOpensTheAccount() {
        var event = f.inviteTeacher("ana@colegio.edu");

        var result = f.activate.handle(new ActivateAccountCommand(event.rawToken(), CredentialFixture.STRONG_PASSWORD));

        assertThat(result.isSuccess()).isTrue();
        var user = result.getValue();
        assertThat(user.isActive()).isTrue();
        assertThat(f.encoder.matches(CredentialFixture.STRONG_PASSWORD, user.getPasswordHash())).isTrue();
        assertThat(user.getPasswordChangedAt()).isEqualTo(f.clock.instant());
    }

    @Test
    void theLinkWorksOnlyOnce() {
        var event = f.inviteTeacher("ana@colegio.edu");
        f.activate.handle(new ActivateAccountCommand(event.rawToken(), CredentialFixture.STRONG_PASSWORD));

        var second = f.activate.handle(new ActivateAccountCommand(event.rawToken(), "otra contraseña distinta"));

        assertThat(second.isFailure()).isTrue();
        assertThat(second.getError().code()).isEqualTo(ApplicationErrorCode.VALIDATION_ERROR);
    }

    @Test
    void anExpiredLinkIsRejected() {
        var event = f.inviteTeacher("ana@colegio.edu");
        f.clock.advance(CredentialPurpose.ACTIVATION.validity().plusSeconds(1));

        var result = f.activate.handle(new ActivateAccountCommand(event.rawToken(), CredentialFixture.STRONG_PASSWORD));

        assertThat(result.isFailure()).isTrue();
        assertThat(f.users.findByEmail(new Email("ana@colegio.edu")).orElseThrow().isPendingActivation()).isTrue();
    }

    @Test
    void aWeakPasswordDoesNotBurnTheLink() {
        var event = f.inviteTeacher("ana@colegio.edu");

        var weak = f.activate.handle(new ActivateAccountCommand(event.rawToken(), "corta"));
        var retry = f.activate.handle(new ActivateAccountCommand(event.rawToken(), CredentialFixture.STRONG_PASSWORD));

        assertThat(weak.isFailure()).isTrue();
        assertThat(retry.isSuccess()).isTrue();
    }

    @Test
    void anUnknownOrBlankTokenGivesTheSameGenericMessage() {
        f.inviteTeacher("ana@colegio.edu");

        var unknown = f.activate.handle(new ActivateAccountCommand("token-inventado", CredentialFixture.STRONG_PASSWORD));
        var blank = f.activate.handle(new ActivateAccountCommand(" ", CredentialFixture.STRONG_PASSWORD));

        assertThat(unknown.getError().message()).isEqualTo(blank.getError().message());
    }

    @Test
    void aPasswordResetTokenCannotActivateAnAccount() {
        var invited = f.inviteTeacher("ana@colegio.edu");
        var user = f.users.findByEmail(new Email("ana@colegio.edu")).orElseThrow();
        var reset = f.issuer.issue(user, CredentialPurpose.PASSWORD_RESET);

        var result = f.activate.handle(new ActivateAccountCommand(reset.rawToken(), CredentialFixture.STRONG_PASSWORD));

        assertThat(result.isFailure()).isTrue();
        assertThat(invited.rawToken()).isNotEqualTo(reset.rawToken());
    }

    @Test
    void aSuspendedAccountCannotBeActivatedWithAnOldLink() {
        var event = f.inviteTeacher("ana@colegio.edu");
        f.users.findById(event.userId()).orElseThrow().suspend();

        var result = f.activate.handle(new ActivateAccountCommand(event.rawToken(), CredentialFixture.STRONG_PASSWORD));

        assertThat(result.isFailure()).isTrue();
        assertThat(f.users.findById(event.userId()).orElseThrow().getStatus()).isEqualTo(UserStatus.SUSPENDED);
    }

    @Test
    void reissuingAnInvitationAnnulsThePreviousLink() {
        var first = f.inviteTeacher("ana@colegio.edu");
        var user = f.users.findById(first.userId()).orElseThrow();

        f.clock.advance(Duration.ofMinutes(1));
        f.resend.handle(new io.github.agilesoftware5.systemacademy.identity.domain.model.commands.ResendActivationCommand(user.getId(), "Colegio San Martín"));
        var second = f.events.of(UserInvitedEvent.class).get(1);

        assertThat(f.activate.handle(new ActivateAccountCommand(first.rawToken(), CredentialFixture.STRONG_PASSWORD)).isFailure()).isTrue();
        assertThat(f.activate.handle(new ActivateAccountCommand(second.rawToken(), CredentialFixture.STRONG_PASSWORD)).isSuccess()).isTrue();
    }
}
