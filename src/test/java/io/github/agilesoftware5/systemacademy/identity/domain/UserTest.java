package io.github.agilesoftware5.systemacademy.identity.domain;

import io.github.agilesoftware5.systemacademy.identity.domain.model.aggregates.User;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Email;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Role;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.UserStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserTest {

    private static final Instant NOW = Instant.parse("2026-12-02T15:00:00Z");
    private static final Email EMAIL = new Email("ana@colegio.edu");

    @Test
    void aRegisteredUserIsActiveWithItsPassword() {
        var user = User.register(EMAIL, "hash", "Ana", Role.TEACHER);

        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.hasPassword()).isTrue();
        assertThat(user.getPasswordChangedAt()).isNull();
    }

    @Test
    void anInvitedUserHasNoPasswordAndCannotBeActive() {
        var user = User.invite(EMAIL, "Ana", Role.STUDENT);

        assertThat(user.getStatus()).isEqualTo(UserStatus.PENDING_ACTIVATION);
        assertThat(user.hasPassword()).isFalse();
        assertThat(user.isActive()).isFalse();
        assertThat(user.getPasswordHash()).isNull();
    }

    @Test
    void invitingRequiresAName() {
        assertThatThrownBy(() -> User.invite(EMAIL, " ", Role.STUDENT)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void completingTheActivationSetsThePasswordAndActivatesTheAccount() {
        var user = User.invite(EMAIL, "Ana", Role.TEACHER);

        user.completeActivation("hash-1", NOW);

        assertThat(user.isActive()).isTrue();
        assertThat(user.getPasswordHash()).isEqualTo("hash-1");
        assertThat(user.getPasswordChangedAt()).isEqualTo(NOW);
    }

    @Test
    void anAccountCanBeActivatedOnlyOnce() {
        var user = User.invite(EMAIL, "Ana", Role.TEACHER);
        user.completeActivation("hash-1", NOW);

        assertThatThrownBy(() -> user.completeActivation("hash-2", NOW)).isInstanceOf(IllegalStateException.class);
        assertThat(user.getPasswordHash()).isEqualTo("hash-1");
    }

    @Test
    void activationRejectsABlankHash() {
        var user = User.invite(EMAIL, "Ana", Role.TEACHER);

        assertThatThrownBy(() -> user.completeActivation(" ", NOW)).isInstanceOf(IllegalArgumentException.class);
        assertThat(user.isPendingActivation()).isTrue();
    }

    @Test
    void changingThePasswordRecordsWhenAndKeepsTheStatus() {
        var user = User.register(EMAIL, "old", "Ana", Role.TEACHER);
        user.suspend();

        user.changePassword("new", NOW);

        assertThat(user.getPasswordHash()).isEqualTo("new");
        assertThat(user.getPasswordChangedAt()).isEqualTo(NOW);
        assertThat(user.getStatus()).isEqualTo(UserStatus.SUSPENDED);
    }

    @Test
    void anAccountWithoutPasswordCannotChangeIt() {
        var user = User.invite(EMAIL, "Ana", Role.TEACHER);

        assertThatThrownBy(() -> user.changePassword("new", NOW)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void reactivatingAnInvitedUserNeverMakesItActiveWithoutAPassword() {
        var user = User.invite(EMAIL, "Ana", Role.TEACHER);
        user.suspend();

        user.activate();

        assertThat(user.getStatus()).isEqualTo(UserStatus.PENDING_ACTIVATION);
        assertThat(user.isActive()).isFalse();
    }

    @Test
    void reactivatingAUserWithPasswordMakesItActive() {
        var user = User.register(EMAIL, "hash", "Ana", Role.TEACHER);
        user.suspend();

        user.activate();

        assertThat(user.isActive()).isTrue();
    }
}
