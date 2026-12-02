package io.github.agilesoftware5.systemacademy.identity.flow;

import io.github.agilesoftware5.systemacademy.identity.application.commandservices.ActivateAccountCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.InviteUserCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.LoginCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.RequestPasswordResetCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.ResetPasswordCommandService;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.ActivateAccountCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.InviteUserCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.LoginCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.RequestPasswordResetCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.ResetPasswordCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Role;
import io.github.agilesoftware5.systemacademy.shared.domain.events.PasswordResetRequestedEvent;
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
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Recorrido completo con la aplicación entera y Postgres real: invitar, activar, entrar, olvidar la contraseña y restablecerla. */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@ActiveProfiles("local")
@Import(AccountLifecycleIT.Spy.class)
class AccountLifecycleIT {

    @TestConfiguration
    static class Spy {
        final List<UserInvitedEvent> invitations = new CopyOnWriteArrayList<>();
        final List<PasswordResetRequestedEvent> resets = new CopyOnWriteArrayList<>();

        @Bean
        Spy spy() {
            return this;
        }

        @EventListener
        void on(UserInvitedEvent event) {
            invitations.add(event);
        }

        @EventListener
        void on(PasswordResetRequestedEvent event) {
            resets.add(event);
        }
    }

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16.4-alpine");

    @Autowired
    InviteUserCommandService invite;
    @Autowired
    ActivateAccountCommandService activate;
    @Autowired
    LoginCommandService login;
    @Autowired
    RequestPasswordResetCommandService requestReset;
    @Autowired
    ResetPasswordCommandService reset;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    Spy spy;

    private int deliveries(String template, String recipient) {
        return jdbc.sql("select count(*) from email_delivery where template = :t and recipient = :r")
                .param("t", template).param("r", recipient).query(Integer.class).single();
    }

    @Test
    void theWholeLifecycleWorksEndToEnd() {
        String email = "ana.flow@colegio.edu";
        String first = "una frase larga y segura";
        String second = "otra frase larga y distinta";

        var invited = invite.handle(new InviteUserCommand(email, "Ana Flow", Role.TEACHER, "Colegio de Prueba"));
        assertThat(invited.isSuccess()).isTrue();

        var invitation = spy.invitations.stream().filter(e -> e.email().equals(email)).findFirst().orElseThrow();
        await().atMost(Duration.ofSeconds(10)).until(() -> deliveries("ACTIVATE_ACCOUNT", email) == 1);
        assertThat(jdbc.sql("select password_hash from users where email = :e").param("e", email).query(String.class).optional()).isEmpty();

        assertThat(login.handle(new LoginCommand(email, first)).isFailure()).as("sin activar no puede entrar").isTrue();

        assertThat(activate.handle(new ActivateAccountCommand(invitation.rawToken(), first)).isSuccess()).isTrue();
        assertThat(activate.handle(new ActivateAccountCommand(invitation.rawToken(), second)).isFailure()).as("enlace de un solo uso").isTrue();
        assertThat(login.handle(new LoginCommand(email, first)).isSuccess()).isTrue();

        requestReset.handle(new RequestPasswordResetCommand(email));
        var resetLink = spy.resets.stream().filter(e -> e.email().equals(email)).findFirst().orElseThrow();
        await().atMost(Duration.ofSeconds(10)).until(() -> deliveries("PASSWORD_RESET", email) == 1);

        assertThat(reset.handle(new ResetPasswordCommand(resetLink.rawToken(), second)).isSuccess()).isTrue();
        await().atMost(Duration.ofSeconds(10)).until(() -> deliveries("PASSWORD_CHANGED", email) == 1);

        assertThat(login.handle(new LoginCommand(email, first)).isFailure()).as("la contraseña vieja ya no sirve").isTrue();
        assertThat(login.handle(new LoginCommand(email, second)).isSuccess()).isTrue();
        assertThat(jdbc.sql("select status from email_delivery where recipient = :r").param("r", email).query(String.class).list())
                .as("en modo log nada se envía").containsOnly("SUPPRESSED");
        assertThat(jdbc.sql("select count(*) from credential_tokens where token_hash = :h").param("h", invitation.rawToken()).query(Integer.class).single())
                .as("el token en claro nunca se guarda").isZero();
    }

    @Test
    void forgotPasswordForAnUnknownEmailSendsNothing() {
        requestReset.handle(new RequestPasswordResetCommand("fantasma@colegio.edu"));

        assertThat(deliveries("PASSWORD_RESET", "fantasma@colegio.edu")).isZero();
    }
}
