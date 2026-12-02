package io.github.agilesoftware5.systemacademy.identity.application;

import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.DisableMfaCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.EnableMfaCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.LoginCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.RegenerateRecoveryCodesCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.SetupMfaCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.VerifyMfaLoginCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.LoginOutcome;
import io.github.agilesoftware5.systemacademy.identity.support.CredentialFixture;
import io.github.agilesoftware5.systemacademy.identity.support.MfaFixture;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationErrorCode;
import io.github.agilesoftware5.systemacademy.shared.domain.events.MfaChangedEvent;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class MfaLifecycleTest {

    private final MfaFixture f = new MfaFixture();
    private static final String PASSWORD = CredentialFixture.STRONG_PASSWORD;

    private LoginOutcome.MfaRequired passwordStep(String email) {
        var outcome = f.login.handle(new LoginCommand(email, PASSWORD));
        return (LoginOutcome.MfaRequired) outcome.getValue();
    }

    // ---- activar

    @Test
    void setupReturnsTheSecretAndTheKeyUriWithoutActivatingAnything() {
        var user = f.activeUser();

        var setup = f.mfa.setup(new SetupMfaCommand(user.getId())).getValue();

        assertThat(setup.secret()).hasSize(32).matches("[A-Z2-7]+");
        assertThat(setup.otpauthUri()).startsWith("otpauth://totp/Criteria:ana%40colegio.edu?secret=" + setup.secret());
        assertThat(f.credentials.isEnabled(user.getId())).isFalse();
        assertThat(f.login.handle(new LoginCommand("ana@colegio.edu", PASSWORD)).getValue()).isInstanceOf(LoginOutcome.Authenticated.class);
    }

    @Test
    void theSecretIsStoredEncrypted() {
        var user = f.activeUser();
        var setup = f.mfa.setup(new SetupMfaCommand(user.getId())).getValue();

        String stored = f.credentials.find(user.getId()).orElseThrow().encryptedSecret();

        assertThat(stored).doesNotContain(setup.secret()).startsWith("v1:");
    }

    @Test
    void settingUpAgainBeforeConfirmingReplacesThePendingSecret() {
        var user = f.activeUser();
        var first = f.mfa.setup(new SetupMfaCommand(user.getId())).getValue();
        var second = f.mfa.setup(new SetupMfaCommand(user.getId())).getValue();

        assertThat(second.secret()).isNotEqualTo(first.secret());
    }

    @Test
    void confirmingTheFirstCodeActivatesItAndHandsOutTenRecoveryCodes() {
        var user = f.activeUser();
        f.mfa.setup(new SetupMfaCommand(user.getId()));

        var result = f.mfa.enable(new EnableMfaCommand(user.getId(), f.codeNow(user.getId())));

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue()).hasSize(10).allMatch(c -> c.matches("[A-HJ-NP-Z2-9]{5}-[A-HJ-NP-Z2-9]{5}"));
        assertThat(f.credentials.isEnabled(user.getId())).isTrue();
        assertThat(f.recoveryRepository.remaining(user.getId())).isEqualTo(10);
        var event = f.base.events.only(MfaChangedEvent.class);
        assertThat(event.enabled()).isTrue();
        assertThat(event.userId()).isEqualTo(user.getId());
    }

    @Test
    void aWrongCodeDoesNotActivateAnything() {
        var user = f.activeUser();
        f.mfa.setup(new SetupMfaCommand(user.getId()));

        var result = f.mfa.enable(new EnableMfaCommand(user.getId(), "000000"));

        assertThat(result.isFailure()).isTrue();
        assertThat(result.getError().message()).isEqualTo("el código no es correcto");
        assertThat(f.credentials.isEnabled(user.getId())).isFalse();
        assertThat(f.base.events.of(MfaChangedEvent.class)).isEmpty();
    }

    @Test
    void enablingWithoutSettingUpFirstIsRejected() {
        var user = f.activeUser();

        var result = f.mfa.enable(new EnableMfaCommand(user.getId(), "123456"));

        assertThat(result.getError().code()).isEqualTo(ApplicationErrorCode.BUSINESS_RULE_VIOLATION);
    }

    @Test
    void anAlreadyActiveAccountCannotSetUpAgain() {
        var user = f.activeUser();
        f.enableFor(user);

        var result = f.mfa.setup(new SetupMfaCommand(user.getId()));

        assertThat(result.getError().code()).isEqualTo(ApplicationErrorCode.CONFLICT);
    }

    @Test
    void activatingTwiceWithTheSameCodeCannotRegenerateTheRecoveryCodes() {
        var user = f.activeUser();
        f.mfa.setup(new SetupMfaCommand(user.getId()));
        String code = f.codeNow(user.getId());
        f.mfa.enable(new EnableMfaCommand(user.getId(), code));

        var again = f.mfa.enable(new EnableMfaCommand(user.getId(), code));

        assertThat(again.isFailure()).isTrue();
    }

    // ---- iniciar sesión

    @Test
    void withTheFactorActiveThePasswordAloneNoLongerGivesASession() {
        var user = f.activeUser();
        f.enableFor(user);

        var outcome = f.login.handle(new LoginCommand("ana@colegio.edu", PASSWORD)).getValue();

        assertThat(outcome).isInstanceOf(LoginOutcome.MfaRequired.class);
    }

    @Test
    void aWrongPasswordNeverReachesTheSecondStep() {
        var user = f.activeUser();
        f.enableFor(user);

        var result = f.login.handle(new LoginCommand("ana@colegio.edu", "contraseña equivocada"));

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    void theCurrentCodeCompletesTheLogin() {
        var user = f.activeUser();
        f.enableFor(user);
        var challenge = passwordStep("ana@colegio.edu");

        var result = f.verifyLogin.handle(new VerifyMfaLoginCommand(challenge.challengeToken(), f.codeNow(user.getId())));

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getValue().token()).isEqualTo("jwt-" + user.getId());
    }

    @Test
    void aCodeCannotBeUsedTwiceEvenInsideItsWindow() {
        var user = f.activeUser();
        f.enableFor(user);
        String code = f.codeNow(user.getId());
        var challenge = passwordStep("ana@colegio.edu");

        var first = f.verifyLogin.handle(new VerifyMfaLoginCommand(challenge.challengeToken(), code));
        var replay = f.verifyLogin.handle(new VerifyMfaLoginCommand(challenge.challengeToken(), code));

        assertThat(first.isSuccess()).isTrue();
        assertThat(replay.isFailure()).isTrue();
        assertThat(replay.getError().message()).isEqualTo("el código no es correcto");
    }

    @Test
    void theCodeOfTheImmediatelyPreviousStepIsAccepted() {
        var user = f.activeUser();
        f.enableFor(user);
        String previous = f.codeAt(user.getId(), f.base.clock.instant().minusSeconds(30));
        var challenge = passwordStep("ana@colegio.edu");

        assertThat(f.verifyLogin.handle(new VerifyMfaLoginCommand(challenge.challengeToken(), previous)).isSuccess()).isTrue();
    }

    @Test
    void aCodeTwoStepsOldOrAnInventedOneIsRejected() {
        var user = f.activeUser();
        f.enableFor(user);
        String old = f.codeAt(user.getId(), f.base.clock.instant().minusSeconds(75));
        var challenge = passwordStep("ana@colegio.edu");

        assertThat(f.verifyLogin.handle(new VerifyMfaLoginCommand(challenge.challengeToken(), old)).isFailure()).isTrue();
        assertThat(f.verifyLogin.handle(new VerifyMfaLoginCommand(challenge.challengeToken(), "abcdef")).isFailure()).isTrue();
    }

    @Test
    void aRecoveryCodeWorksOnceAndOnlyOnce() {
        var user = f.activeUser();
        var recovery = f.enableFor(user);
        var challenge = passwordStep("ana@colegio.edu");

        var first = f.verifyLogin.handle(new VerifyMfaLoginCommand(challenge.challengeToken(), recovery.get(0)));
        var second = f.verifyLogin.handle(new VerifyMfaLoginCommand(challenge.challengeToken(), recovery.get(0)));

        assertThat(first.isSuccess()).isTrue();
        assertThat(second.isFailure()).isTrue();
        assertThat(f.recoveryRepository.remaining(user.getId())).isEqualTo(9);
    }

    @Test
    void aRecoveryCodeIsAcceptedInAnyCaseAndWithoutTheDash() {
        var user = f.activeUser();
        var recovery = f.enableFor(user);
        var challenge = passwordStep("ana@colegio.edu");

        assertThat(f.verifyLogin.handle(new VerifyMfaLoginCommand(challenge.challengeToken(), recovery.get(1).toLowerCase().replace("-", ""))).isSuccess()).isTrue();
    }

    @Test
    void anUnknownOrExpiredChallengeGivesTheRestartMessage() {
        var user = f.activeUser();
        f.enableFor(user);

        var result = f.verifyLogin.handle(new VerifyMfaLoginCommand("desafio-inventado", f.codeNow(user.getId())));

        assertThat(result.getError().code()).isEqualTo(ApplicationErrorCode.VALIDATION_ERROR);
        assertThat(result.getError().message()).contains("Inicia sesión de nuevo");
    }

    @Test
    void aSuspendedAccountCannotCompleteTheSecondStep() {
        var user = f.activeUser();
        f.enableFor(user);
        var challenge = passwordStep("ana@colegio.edu");
        user.suspend();

        var result = f.verifyLogin.handle(new VerifyMfaLoginCommand(challenge.challengeToken(), f.codeNow(user.getId())));

        assertThat(result.isFailure()).isTrue();
    }

    @Test
    void guessingIsStoppedAfterFiveAttemptsEvenIfTheSixthIsRight() {
        var user = f.activeUser();
        f.enableFor(user);
        var challenge = passwordStep("ana@colegio.edu");
        for (int i = 0; i < 5; i++) {
            f.verifyLogin.handle(new VerifyMfaLoginCommand(challenge.challengeToken(), "000000"));
        }

        var result = f.verifyLogin.handle(new VerifyMfaLoginCommand(challenge.challengeToken(), f.codeNow(user.getId())));

        assertThat(result.getError().code()).isEqualTo(ApplicationErrorCode.TOO_MANY_REQUESTS);

        f.base.clock.advance(Duration.ofMinutes(11));
        assertThat(f.verifyLogin.handle(new VerifyMfaLoginCommand(challenge.challengeToken(), f.codeNow(user.getId()))).isSuccess()).isTrue();
    }

    @Test
    void successfulLoginsNeverCountTowardsTheLimit() {
        var user = f.activeUser();
        f.enableFor(user);
        for (int i = 0; i < 12; i++) {
            var challenge = passwordStep("ana@colegio.edu");
            f.base.clock.advance(Duration.ofSeconds(30));

            assertThat(f.verifyLogin.handle(new VerifyMfaLoginCommand(challenge.challengeToken(), f.codeNow(user.getId()))).isSuccess()).as("inicio " + i).isTrue();
        }
    }

    @Test
    void aSuccessClearsThePreviousFailures() {
        var user = f.activeUser();
        f.enableFor(user);
        var challenge = passwordStep("ana@colegio.edu");
        for (int i = 0; i < 4; i++) {
            f.verifyLogin.handle(new VerifyMfaLoginCommand(challenge.challengeToken(), "000000"));
        }
        assertThat(f.verifyLogin.handle(new VerifyMfaLoginCommand(challenge.challengeToken(), f.codeNow(user.getId()))).isSuccess()).isTrue();

        for (int i = 0; i < 4; i++) {
            assertThat(f.verifyLogin.handle(new VerifyMfaLoginCommand(challenge.challengeToken(), "000000")).getError().code())
                    .isEqualTo(ApplicationErrorCode.BUSINESS_RULE_VIOLATION);
        }
    }

    @Test
    void wrongPasswordsOnTheDisableEndpointAlsoCountAsFailures() {
        var user = f.activeUser();
        f.enableFor(user);
        for (int i = 0; i < 5; i++) {
            f.mfa.disable(new DisableMfaCommand(user.getId(), "contraseña equivocada", f.codeNow(user.getId())));
        }

        var result = f.mfa.disable(new DisableMfaCommand(user.getId(), PASSWORD, f.codeNow(user.getId())));

        assertThat(result.getError().code()).isEqualTo(ApplicationErrorCode.TOO_MANY_REQUESTS);
        assertThat(f.credentials.isEnabled(user.getId())).isTrue();
    }

    // ---- desactivar y recuperar

    @Test
    void disablingNeedsThePasswordAndAValidCode() {
        var user = f.activeUser();
        f.enableFor(user);

        var wrongPassword = f.mfa.disable(new DisableMfaCommand(user.getId(), "otra contraseña", f.codeNow(user.getId())));
        var wrongCode = f.mfa.disable(new DisableMfaCommand(user.getId(), PASSWORD, "000000"));

        assertThat(wrongPassword.getError().message()).isEqualTo("la contraseña no es correcta");
        assertThat(wrongCode.getError().message()).isEqualTo("el código no es correcto");
        assertThat(f.credentials.isEnabled(user.getId())).isTrue();
    }

    @Test
    void disablingRemovesTheFactorAndTheRecoveryCodesAndNotifiesTheOwner() {
        var user = f.activeUser();
        f.enableFor(user);

        var result = f.mfa.disable(new DisableMfaCommand(user.getId(), PASSWORD, f.codeNow(user.getId())));

        assertThat(result.isSuccess()).isTrue();
        assertThat(f.credentials.find(user.getId())).isEmpty();
        assertThat(f.recoveryRepository.remaining(user.getId())).isZero();
        assertThat(f.base.events.of(MfaChangedEvent.class)).extracting(MfaChangedEvent::enabled).containsExactly(true, false);
        assertThat(f.login.handle(new LoginCommand("ana@colegio.edu", PASSWORD)).getValue()).isInstanceOf(LoginOutcome.Authenticated.class);
    }

    @Test
    void aRecoveryCodeAlsoAuthorizesDisabling() {
        var user = f.activeUser();
        var recovery = f.enableFor(user);

        assertThat(f.mfa.disable(new DisableMfaCommand(user.getId(), PASSWORD, recovery.get(0))).isSuccess()).isTrue();
    }

    @Test
    void regeneratingInvalidatesTheOldCodes() {
        var user = f.activeUser();
        var old = f.enableFor(user);

        var fresh = f.mfa.regenerateRecoveryCodes(new RegenerateRecoveryCodesCommand(user.getId(), PASSWORD, f.codeNow(user.getId()))).getValue();
        var challenge = passwordStep("ana@colegio.edu");

        assertThat(fresh).hasSize(10).doesNotContainAnyElementsOf(old);
        assertThat(f.verifyLogin.handle(new VerifyMfaLoginCommand(challenge.challengeToken(), old.get(0))).isFailure()).isTrue();
        assertThat(f.verifyLogin.handle(new VerifyMfaLoginCommand(challenge.challengeToken(), fresh.get(0))).isSuccess()).isTrue();
    }

    @Test
    void regeneratingNeedsThePasswordToo() {
        var user = f.activeUser();
        f.enableFor(user);

        var result = f.mfa.regenerateRecoveryCodes(new RegenerateRecoveryCodesCommand(user.getId(), "mala", f.codeNow(user.getId())));

        assertThat(result.isFailure()).isTrue();
        assertThat(f.recoveryRepository.remaining(user.getId())).isEqualTo(10);
    }

    @Test
    void theCommandsNeverPrintCodesOrPasswords() {
        assertThat(new DisableMfaCommand(java.util.UUID.randomUUID(), "mi contraseña", "123456").toString()).doesNotContain("mi contraseña").doesNotContain("123456");
        assertThat(new VerifyMfaLoginCommand("token-secreto", "123456").toString()).doesNotContain("token-secreto").doesNotContain("123456");
        assertThat(new LoginOutcome.MfaRequired("token-secreto").toString()).doesNotContain("token-secreto");
    }
}
