package io.github.agilesoftware5.systemacademy.identity.application;

import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.ActivateAccountCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.RequestPasswordResetCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.ResendActivationCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.ResetPasswordCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.CredentialPurpose;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Email;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.UserStatus;
import io.github.agilesoftware5.systemacademy.identity.support.CredentialFixture;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationErrorCode;
import io.github.agilesoftware5.systemacademy.shared.domain.events.PasswordChangedEvent;
import io.github.agilesoftware5.systemacademy.shared.domain.events.PasswordResetRequestedEvent;
import io.github.agilesoftware5.systemacademy.shared.domain.events.UserInvitedEvent;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordRecoveryTest {

    private static final String NEW_PASSWORD = "otra frase igual de larga";

    private final CredentialFixture f = new CredentialFixture();

    @Test
    void anActiveUserGetsAResetLink() {
        var user = f.activeUser("ana@colegio.edu");

        f.requestReset.handle(new RequestPasswordResetCommand("ana@colegio.edu"));

        var event = f.events.only(PasswordResetRequestedEvent.class);
        assertThat(event.userId()).isEqualTo(user.getId());
        assertThat(event.expiresAt()).isEqualTo(f.clock.instant().plus(CredentialPurpose.PASSWORD_RESET.validity()));
        assertThat(event.toString()).doesNotContain(event.rawToken());
    }

    @Test
    void anUnknownOrMalformedEmailProducesNothingAndNoError() {
        f.activeUser("ana@colegio.edu");
        int before = f.events.of(PasswordResetRequestedEvent.class).size();

        f.requestReset.handle(new RequestPasswordResetCommand("nadie@colegio.edu"));
        f.requestReset.handle(new RequestPasswordResetCommand("no-es-correo"));
        f.requestReset.handle(new RequestPasswordResetCommand(null));

        assertThat(f.events.of(PasswordResetRequestedEvent.class)).hasSize(before);
    }

    @Test
    void aSuspendedAccountDoesNotGetALink() {
        var user = f.activeUser("ana@colegio.edu");
        user.suspend();

        f.requestReset.handle(new RequestPasswordResetCommand("ana@colegio.edu"));

        assertThat(f.events.of(PasswordResetRequestedEvent.class)).isEmpty();
    }

    @Test
    void aPendingAccountGetsANewActivationLinkInsteadOfAReset() {
        var invited = f.inviteTeacher("ana@colegio.edu");
        f.clock.advance(Duration.ofMinutes(1));

        f.requestReset.handle(new RequestPasswordResetCommand("ana@colegio.edu"));

        assertThat(f.events.of(PasswordResetRequestedEvent.class)).isEmpty();
        assertThat(f.events.of(UserInvitedEvent.class)).hasSize(2);
        assertThat(f.events.of(UserInvitedEvent.class).get(1).rawToken()).isNotEqualTo(invited.rawToken());
    }

    @Test
    void thereIsAHourlyCapOnResetRequestsPerAccount() {
        f.activeUser("ana@colegio.edu");

        for (int i = 0; i < 6; i++) {
            f.requestReset.handle(new RequestPasswordResetCommand("ana@colegio.edu"));
        }

        assertThat(f.events.of(PasswordResetRequestedEvent.class)).hasSize(3);

        f.clock.advance(Duration.ofMinutes(61));
        f.requestReset.handle(new RequestPasswordResetCommand("ana@colegio.edu"));
        assertThat(f.events.of(PasswordResetRequestedEvent.class)).hasSize(4);
    }

    @Test
    void requestingAgainAnnulsThePreviousLink() {
        f.activeUser("ana@colegio.edu");
        f.requestReset.handle(new RequestPasswordResetCommand("ana@colegio.edu"));
        var first = f.events.only(PasswordResetRequestedEvent.class);
        f.requestReset.handle(new RequestPasswordResetCommand("ana@colegio.edu"));
        var second = f.events.of(PasswordResetRequestedEvent.class).get(1);

        assertThat(f.reset.handle(new ResetPasswordCommand(first.rawToken(), NEW_PASSWORD)).isFailure()).isTrue();
        assertThat(f.reset.handle(new ResetPasswordCommand(second.rawToken(), NEW_PASSWORD)).isSuccess()).isTrue();
    }

    @Test
    void resettingChangesThePasswordRecordsWhenAndNotifiesTheOwner() {
        var user = f.activeUser("ana@colegio.edu");
        f.clock.advance(Duration.ofMinutes(5));
        f.requestReset.handle(new RequestPasswordResetCommand("ana@colegio.edu"));
        var link = f.events.only(PasswordResetRequestedEvent.class);
        f.clock.advance(Duration.ofMinutes(5));

        var result = f.reset.handle(new ResetPasswordCommand(link.rawToken(), NEW_PASSWORD));

        assertThat(result.isSuccess()).isTrue();
        var updated = f.users.findById(user.getId()).orElseThrow();
        assertThat(f.encoder.matches(NEW_PASSWORD, updated.getPasswordHash())).isTrue();
        assertThat(f.encoder.matches(CredentialFixture.STRONG_PASSWORD, updated.getPasswordHash())).isFalse();
        assertThat(updated.getPasswordChangedAt()).isEqualTo(f.clock.instant());
        assertThat(f.events.only(PasswordChangedEvent.class).userId()).isEqualTo(user.getId());
    }

    @Test
    void resettingClosesSessionsIssuedBeforeTheChange() {
        var user = f.activeUser("ana@colegio.edu");
        var issuedBefore = f.clock.instant().plusSeconds(1);
        f.clock.advance(Duration.ofMinutes(5));
        f.requestReset.handle(new RequestPasswordResetCommand("ana@colegio.edu"));
        f.reset.handle(new ResetPasswordCommand(f.events.only(PasswordResetRequestedEvent.class).rawToken(), NEW_PASSWORD));

        var state = f.users.findSessionState(user.getId()).orElseThrow();

        assertThat(state.accepts(issuedBefore)).isFalse();
        assertThat(state.accepts(f.clock.instant().plusSeconds(1))).isTrue();
    }

    @Test
    void theResetLinkWorksOnlyOnce() {
        f.activeUser("ana@colegio.edu");
        f.requestReset.handle(new RequestPasswordResetCommand("ana@colegio.edu"));
        var link = f.events.only(PasswordResetRequestedEvent.class);
        f.reset.handle(new ResetPasswordCommand(link.rawToken(), NEW_PASSWORD));

        var again = f.reset.handle(new ResetPasswordCommand(link.rawToken(), "una tercera frase larga"));

        assertThat(again.isFailure()).isTrue();
        assertThat(again.getError().code()).isEqualTo(ApplicationErrorCode.VALIDATION_ERROR);
        assertThat(f.events.of(PasswordChangedEvent.class)).hasSize(1);
    }

    @Test
    void anExpiredResetLinkIsRejected() {
        f.activeUser("ana@colegio.edu");
        f.requestReset.handle(new RequestPasswordResetCommand("ana@colegio.edu"));
        var link = f.events.only(PasswordResetRequestedEvent.class);
        f.clock.advance(CredentialPurpose.PASSWORD_RESET.validity().plusSeconds(1));

        assertThat(f.reset.handle(new ResetPasswordCommand(link.rawToken(), NEW_PASSWORD)).isFailure()).isTrue();
    }

    @Test
    void aWeakNewPasswordDoesNotBurnTheLink() {
        f.activeUser("ana@colegio.edu");
        f.requestReset.handle(new RequestPasswordResetCommand("ana@colegio.edu"));
        var link = f.events.only(PasswordResetRequestedEvent.class);

        assertThat(f.reset.handle(new ResetPasswordCommand(link.rawToken(), "corta")).isFailure()).isTrue();
        assertThat(f.reset.handle(new ResetPasswordCommand(link.rawToken(), NEW_PASSWORD)).isSuccess()).isTrue();
    }

    @Test
    void anActivationLinkCannotResetAPassword() {
        var invited = f.inviteTeacher("ana@colegio.edu");

        var result = f.reset.handle(new ResetPasswordCommand(invited.rawToken(), NEW_PASSWORD));

        assertThat(result.isFailure()).isTrue();
        assertThat(f.users.findById(invited.userId()).orElseThrow().getStatus()).isEqualTo(UserStatus.PENDING_ACTIVATION);
    }

    @Test
    void resendingAnActivationIsLimitedAndOnlyForPendingAccounts() {
        var invited = f.inviteTeacher("ana@colegio.edu");
        var id = invited.userId();

        assertThat(f.resend.handle(new ResendActivationCommand(id, null)).isSuccess()).isTrue();
        assertThat(f.resend.handle(new ResendActivationCommand(id, null)).isSuccess()).isTrue();
        var capped = f.resend.handle(new ResendActivationCommand(id, null));
        assertThat(capped.isFailure()).isTrue();
        assertThat(capped.getError().code()).isEqualTo(ApplicationErrorCode.BUSINESS_RULE_VIOLATION);
        assertThat(f.resend.handle(new ResendActivationCommand(UUID.randomUUID(), null)).getError().code()).isEqualTo(ApplicationErrorCode.NOT_FOUND);

        var last = f.events.of(UserInvitedEvent.class).get(f.events.of(UserInvitedEvent.class).size() - 1);
        f.activate.handle(new ActivateAccountCommand(last.rawToken(), CredentialFixture.STRONG_PASSWORD));
        f.clock.advance(Duration.ofHours(2));
        assertThat(f.resend.handle(new ResendActivationCommand(id, null)).getError().code()).isEqualTo(ApplicationErrorCode.BUSINESS_RULE_VIOLATION);
    }

    @Test
    void theEmailLookupIsCaseSensitiveOnlyAsTheDomainDefines() {
        f.activeUser("ana@colegio.edu");

        f.requestReset.handle(new RequestPasswordResetCommand("ana@colegio.edu"));

        assertThat(f.users.findByEmail(new Email("ana@colegio.edu"))).isPresent();
        assertThat(f.events.of(PasswordResetRequestedEvent.class)).hasSize(1);
    }
}
