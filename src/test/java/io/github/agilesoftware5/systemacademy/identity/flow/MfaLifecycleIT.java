package io.github.agilesoftware5.systemacademy.identity.flow;

import com.eatthepath.otp.TimeBasedOneTimePasswordGenerator;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.LoginCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.MfaCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.VerifyMfaLoginCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.ActivateAccountCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.InviteUserCommandService;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.ActivateAccountCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.DisableMfaCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.EnableMfaCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.InviteUserCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.LoginCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.SetupMfaCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.VerifyMfaLoginCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.LoginOutcome;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Role;
import io.github.agilesoftware5.systemacademy.shared.domain.events.UserInvitedEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.crypto.spec.SecretKeySpec;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Segundo factor de punta a punta con la aplicación entera y Postgres real, leyendo el secreto como lo haría una app autenticadora. */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@ActiveProfiles("local")
@Import(MfaLifecycleIT.Spy.class)
class MfaLifecycleIT {

    @TestConfiguration
    static class Spy {
        final List<UserInvitedEvent> invitations = new CopyOnWriteArrayList<>();

        @Bean
        Spy spy() {
            return this;
        }

        @EventListener
        void on(UserInvitedEvent event) {
            invitations.add(event);
        }
    }

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16.4-alpine");

    private static final String PASSWORD = "una frase larga y segura";

    @Autowired
    InviteUserCommandService invite;
    @Autowired
    ActivateAccountCommandService activate;
    @Autowired
    LoginCommandService login;
    @Autowired
    VerifyMfaLoginCommandService verifyLogin;
    @Autowired
    MfaCommandService mfa;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    Spy spy;

    /** Decodifica el secreto Base32 que ve la persona y calcula el código de ese instante, igual que una app. */
    private static String codeFor(String base32, Instant at) throws Exception {
        String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
        int buffer = 0;
        int bits = 0;
        var out = new java.io.ByteArrayOutputStream();
        for (char c : base32.toCharArray()) {
            buffer = (buffer << 5) | alphabet.indexOf(c);
            bits += 5;
            if (bits >= 8) {
                out.write((buffer >> (bits - 8)) & 0xFF);
                bits -= 8;
            }
        }
        var generator = new TimeBasedOneTimePasswordGenerator();
        return generator.generateOneTimePasswordString(new SecretKeySpec(out.toByteArray(), generator.getAlgorithm()), at);
    }

    private UUID registeredUser(String email) {
        invite.handle(new InviteUserCommand(email, "Ana Mfa", Role.TEACHER, null));
        var token = spy.invitations.stream().filter(e -> e.email().equals(email)).findFirst().orElseThrow().rawToken();
        assertThat(activate.handle(new ActivateAccountCommand(token, PASSWORD)).isSuccess()).isTrue();
        return jdbc.sql("select id from users where email = :e").param("e", email).query(UUID.class).single();
    }

    @Test
    void fromScanningTheQrToLoggingInWithACodeAndTurningItOff() throws Exception {
        String email = "mfa-" + UUID.randomUUID().toString().substring(0, 8) + "@colegio.edu";
        UUID userId = registeredUser(email);

        var setup = mfa.setup(new SetupMfaCommand(userId)).getValue();
        assertThat(setup.otpauthUri()).startsWith("otpauth://totp/Criteria:").contains("secret=" + setup.secret());
        assertThat(jdbc.sql("select secret_encrypted from mfa_credentials where user_id = :u").param("u", userId).query(String.class).single())
                .as("el secreto se guarda cifrado").doesNotContain(setup.secret()).startsWith("v1:");

        assertThat(login.handle(new LoginCommand(email, PASSWORD)).getValue()).as("aún no está activo").isInstanceOf(LoginOutcome.Authenticated.class);

        // Se activa con el código del paso anterior (la ventana lo admite): así el código del paso actual sigue libre para iniciar sesión.
        var recovery = mfa.enable(new EnableMfaCommand(userId, codeFor(setup.secret(), Instant.now().minusSeconds(30)))).getValue();
        assertThat(recovery).hasSize(10);
        await().atMost(Duration.ofSeconds(10)).until(() -> jdbc.sql("select count(*) from email_delivery where template = 'MFA_CHANGED' and recipient = :r")
                .param("r", email).query(Integer.class).single() == 1);

        var outcome = login.handle(new LoginCommand(email, PASSWORD)).getValue();
        assertThat(outcome).isInstanceOf(LoginOutcome.MfaRequired.class);
        String challenge = ((LoginOutcome.MfaRequired) outcome).challengeToken();

        assertThat(verifyLogin.handle(new VerifyMfaLoginCommand(challenge, "000000")).isFailure()).isTrue();
        String code = codeFor(setup.secret(), Instant.now());
        var session = verifyLogin.handle(new VerifyMfaLoginCommand(challenge, code));
        assertThat(session.isSuccess()).as("la app y el servidor calculan el mismo código").isTrue();
        assertThat(session.getValue().token()).isNotBlank();
        assertThat(verifyLogin.handle(new VerifyMfaLoginCommand(challenge, code)).isFailure()).as("el mismo código no sirve dos veces").isTrue();

        var recoveryLogin = verifyLogin.handle(new VerifyMfaLoginCommand(challenge, recovery.get(0)));
        assertThat(recoveryLogin.isSuccess()).as("un código de recuperación sirve una vez").isTrue();
        assertThat(verifyLogin.handle(new VerifyMfaLoginCommand(challenge, recovery.get(0))).isFailure()).isTrue();

        assertThat(mfa.disable(new DisableMfaCommand(userId, "otra contraseña larga", recovery.get(1))).isFailure()).isTrue();
        assertThat(mfa.disable(new DisableMfaCommand(userId, PASSWORD, recovery.get(1))).isSuccess()).isTrue();
        assertThat(login.handle(new LoginCommand(email, PASSWORD)).getValue()).isInstanceOf(LoginOutcome.Authenticated.class);
        assertThat(jdbc.sql("select count(*) from mfa_credentials where user_id = :u").param("u", userId).query(Integer.class).single()).isZero();
        await().atMost(Duration.ofSeconds(10)).until(() -> jdbc.sql("select count(*) from email_delivery where template = 'MFA_CHANGED' and recipient = :r")
                .param("r", email).query(Integer.class).single() == 2);
    }
}
