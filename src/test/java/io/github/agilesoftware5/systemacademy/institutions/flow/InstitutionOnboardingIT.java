package io.github.agilesoftware5.systemacademy.institutions.flow;

import io.github.agilesoftware5.systemacademy.identity.application.commandservices.ActivateAccountCommandService;
import io.github.agilesoftware5.systemacademy.identity.application.commandservices.LoginCommandService;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.ActivateAccountCommand;
import io.github.agilesoftware5.systemacademy.identity.domain.model.commands.LoginCommand;
import io.github.agilesoftware5.systemacademy.institutions.application.commandservices.InstitutionCommandService;
import io.github.agilesoftware5.systemacademy.institutions.application.commandservices.InstitutionCommandService.NewMember;
import io.github.agilesoftware5.systemacademy.institutions.application.commandservices.InstitutionCommandService.Registration;
import io.github.agilesoftware5.systemacademy.shared.domain.ApplicationErrorCode;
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
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Onboarding completo con la aplicación entera y Postgres real: de registrar una institución a gestionar a sus miembros. */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {"app.notifications.admin-inbox=admin@criteria.test", "app.notifications.reply-to=soporte@criteria.test"})
@ActiveProfiles("local")
@Import(InstitutionOnboardingIT.Spy.class)
class InstitutionOnboardingIT {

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
    InstitutionCommandService institutions;
    @Autowired
    ActivateAccountCommandService activate;
    @Autowired
    LoginCommandService login;
    @Autowired
    JdbcClient jdbc;
    @Autowired
    Spy spy;

    private boolean delivered(String template, String recipient) {
        return jdbc.sql("select count(*) from email_delivery where template = :t and recipient = :r")
                .param("t", template).param("r", recipient).query(Integer.class).single() > 0;
    }

    private String lastTokenFor(String email) {
        return spy.invitations.stream().filter(e -> e.email().equals(email)).reduce((first, second) -> second).orElseThrow().rawToken();
    }

    private UUID userId(String email) {
        return jdbc.sql("select id from users where email = :e").param("e", email).query(UUID.class).single();
    }

    private boolean canLogin(String email) {
        return login.handle(new LoginCommand(email, PASSWORD)).isSuccess();
    }

    private UUID registerAndActivate(String suffix) {
        String owner = "owner-" + suffix + "@colegio.edu";
        var result = institutions.register(new Registration("Colegio " + suffix, "COLEGIO", null, null, null, "Responsable " + suffix, owner));
        assertThat(result.isSuccess()).isTrue();
        await().atMost(Duration.ofSeconds(10)).until(() -> delivered("ACTIVATE_ACCOUNT", owner));
        assertThat(activate.handle(new ActivateAccountCommand(lastTokenFor(owner), PASSWORD)).isSuccess()).isTrue();
        return userId(owner);
    }

    @Test
    void fromRegistrationToManagingMembers() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String owner = "owner-" + suffix + "@colegio.edu";

        var registered = institutions.register(new Registration("Colegio " + suffix, "COLEGIO", "Av. 1", "999", null, "Responsable " + suffix, owner));
        assertThat(registered.isSuccess()).isTrue();
        var institutionId = registered.getValue().getId();

        await().atMost(Duration.ofSeconds(10)).until(() -> delivered("ACTIVATE_ACCOUNT", owner) && delivered("INSTITUTION_PENDING_ADMIN", "admin@criteria.test"));
        assertThat(canLogin(owner)).as("el responsable no entra antes de activar").isFalse();
        assertThat(activate.handle(new ActivateAccountCommand(lastTokenFor(owner), PASSWORD)).isSuccess()).isTrue();
        assertThat(canLogin(owner)).isTrue();
        var ownerId = userId(owner);

        assertThat(institutions.createMember(ownerId, new NewMember("Ana", "ana-" + suffix + "@colegio.edu", "TEACHER", null)).getError().code())
                .as("una institución pendiente no crea miembros").isEqualTo(ApplicationErrorCode.FORBIDDEN);

        assertThat(institutions.validate(UUID.randomUUID(), institutionId, "20" + String.format("%09d", Math.abs(suffix.hashCode()) % 1_000_000_000L)).isSuccess()).isTrue();
        await().atMost(Duration.ofSeconds(10)).until(() -> delivered("INSTITUTION_VALIDATED", owner));

        String studentEmail = "luis-" + suffix + "@colegio.edu";
        var student = institutions.createMember(ownerId, new NewMember("Luis Pérez", studentEmail, "STUDENT", null));
        assertThat(student.isSuccess()).isTrue();
        assertThat(student.getValue().status()).isEqualTo("PENDING_ACTIVATION");
        await().atMost(Duration.ofSeconds(10)).until(() -> delivered("ACTIVATE_ACCOUNT", studentEmail));
        assertThat(canLogin(studentEmail)).isFalse();
        assertThat(activate.handle(new ActivateAccountCommand(lastTokenFor(studentEmail), PASSWORD)).isSuccess()).isTrue();
        assertThat(canLogin(studentEmail)).isTrue();
        var studentId = student.getValue().userId();

        assertThat(institutions.changeMemberStatus(ownerId, studentId, "SUSPENDED").getValue().status()).isEqualTo("SUSPENDED");
        assertThat(canLogin(studentEmail)).as("suspendido no entra").isFalse();
        assertThat(institutions.changeMemberStatus(ownerId, studentId, "ACTIVE").getValue().status()).isEqualTo("ACTIVE");
        assertThat(canLogin(studentEmail)).isTrue();

        assertThat(jdbc.sql("select status from email_delivery where recipient in (:a, :b, :c)").param("a", owner).param("b", studentEmail)
                .param("c", "admin@criteria.test").query(String.class).list()).containsOnly("SUPPRESSED");
        assertThat(jdbc.sql("select count(*) from audit_log where action = 'USER_SUSPENDED' and actor_id = :a").param("a", ownerId)
                .query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void anInstitutionCannotTouchTheMembersOfAnother() {
        String a = UUID.randomUUID().toString().substring(0, 8);
        String b = UUID.randomUUID().toString().substring(0, 8);
        var ownerA = registerAndActivate(a);
        var ownerB = registerAndActivate(b);
        var instA = jdbc.sql("select id from institutions where owner_user_id = :o").param("o", ownerA).query(UUID.class).single();
        var instB = jdbc.sql("select id from institutions where owner_user_id = :o").param("o", ownerB).query(UUID.class).single();
        institutions.validate(UUID.randomUUID(), instA, "20" + String.format("%09d", Math.abs(a.hashCode()) % 1_000_000_000L));
        institutions.validate(UUID.randomUUID(), instB, "20" + String.format("%09d", Math.abs(b.hashCode()) % 1_000_000_000L));
        var memberOfA = institutions.createMember(ownerA, new NewMember("Eva", "eva-" + a + "@colegio.edu", "STUDENT", null)).getValue().userId();

        assertThat(institutions.changeMemberStatus(ownerB, memberOfA, "SUSPENDED").getError().code()).isEqualTo(ApplicationErrorCode.NOT_FOUND);
        assertThat(institutions.resendMemberActivation(ownerB, memberOfA).getError().code()).isEqualTo(ApplicationErrorCode.NOT_FOUND);
        assertThat(jdbc.sql("select status from users where id = :id").param("id", memberOfA).query(String.class).single()).isEqualTo("PENDING_ACTIVATION");
    }

    @Test
    void resendingAnActivationAnnulsThePreviousLink() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        var owner = registerAndActivate(s);
        var inst = jdbc.sql("select id from institutions where owner_user_id = :o").param("o", owner).query(UUID.class).single();
        institutions.validate(UUID.randomUUID(), inst, "20" + String.format("%09d", Math.abs(s.hashCode()) % 1_000_000_000L));
        String email = "marta-" + s + "@colegio.edu";
        var member = institutions.createMember(owner, new NewMember("Marta", email, "TEACHER", null)).getValue().userId();
        String first = lastTokenFor(email);

        assertThat(institutions.resendMemberActivation(owner, member).isSuccess()).isTrue();
        String second = lastTokenFor(email);

        assertThat(second).isNotEqualTo(first);
        assertThat(activate.handle(new ActivateAccountCommand(first, PASSWORD)).isFailure()).isTrue();
        assertThat(activate.handle(new ActivateAccountCommand(second, PASSWORD)).isSuccess()).isTrue();
    }

    @Test
    void aRejectionEmailCarriesTheReasonAndTheInstitutionStaysRejected() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        String owner = "owner-" + s + "@colegio.edu";
        var registered = institutions.register(new Registration("Colegio " + s, "COLEGIO", null, null, null, "Responsable " + s, owner));

        var rejected = institutions.reject(UUID.randomUUID(), registered.getValue().getId(), "No pudimos comunicarnos");

        assertThat(rejected.isSuccess()).isTrue();
        await().atMost(Duration.ofSeconds(10)).until(() -> delivered("INSTITUTION_REJECTED", owner));
        assertThat(jdbc.sql("select status from institutions where id = :id").param("id", registered.getValue().getId()).query(String.class).single())
                .isEqualTo("REJECTED");
    }

    @Test
    void registeringWithAnExistingEmailCreatesNothingNew() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        registerAndActivate(s);
        int before = jdbc.sql("select count(*) from institutions").query(Integer.class).single();

        var again = institutions.register(new Registration("Otro Colegio", "COLEGIO", null, null, null, "Otra Persona", "owner-" + s + "@colegio.edu"));

        assertThat(again.getError().code()).isEqualTo(ApplicationErrorCode.CONFLICT);
        assertThat(jdbc.sql("select count(*) from institutions").query(Integer.class).single()).isEqualTo(before);
    }
}
