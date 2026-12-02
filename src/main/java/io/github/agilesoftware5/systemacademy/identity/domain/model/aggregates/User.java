package io.github.agilesoftware5.systemacademy.identity.domain.model.aggregates;

import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Email;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.Role;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.UserStatus;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Aggregate root de un usuario del sistema (docente, alumno, responsable de institución o admin).
 * No conoce JPA ni ningún detalle de persistencia.
 * Invariante: una cuenta ACTIVE siempre tiene contraseña.
 */
public class User {

    private final UUID id;
    private final Email email;
    private String passwordHash;
    private final String fullName;
    private final Role role;
    private UserStatus status;
    private Instant passwordChangedAt;

    private User(UUID id, Email email, String passwordHash, String fullName, Role role, UserStatus status, Instant passwordChangedAt) {
        this.id = id;
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.role = role;
        this.status = status;
        this.passwordChangedAt = passwordChangedAt;
    }

    /** Alta con contraseña ya definida (administrador inicial): nace ACTIVE. */
    public static User register(Email email, String passwordHash, String fullName, Role role) {
        Objects.requireNonNull(email, "email no puede ser null");
        validatePasswordHash(passwordHash);
        validateFullName(fullName);
        Objects.requireNonNull(role, "role no puede ser null");
        return new User(UUID.randomUUID(), email, passwordHash, fullName, role, UserStatus.ACTIVE, null);
    }

    /** Invitación: la cuenta nace sin contraseña y espera a que la persona la defina desde el enlace que recibe por correo. */
    public static User invite(Email email, String fullName, Role role) {
        Objects.requireNonNull(email, "email no puede ser null");
        validateFullName(fullName);
        Objects.requireNonNull(role, "role no puede ser null");
        return new User(UUID.randomUUID(), email, null, fullName, role, UserStatus.PENDING_ACTIVATION, null);
    }

    /** Reconstrucción desde persistencia: no revalida invariantes de negocio, ya son datos confiables. */
    public static User fromPersistence(UUID id, Email email, String passwordHash, String fullName, Role role, UserStatus status) {
        return fromPersistence(id, email, passwordHash, fullName, role, status, null);
    }

    public static User fromPersistence(UUID id, Email email, String passwordHash, String fullName, Role role, UserStatus status,
                                       Instant passwordChangedAt) {
        return new User(id, email, passwordHash, fullName, role, status, passwordChangedAt);
    }

    /** La persona define su primera contraseña desde el enlace de activación. */
    public void completeActivation(String newPasswordHash, Instant now) {
        if (status != UserStatus.PENDING_ACTIVATION) {
            throw new IllegalStateException("la cuenta ya fue activada");
        }
        validatePasswordHash(newPasswordHash);
        this.passwordHash = newPasswordHash;
        this.passwordChangedAt = now;
        this.status = UserStatus.ACTIVE;
    }

    /** Cambia la contraseña de una cuenta que ya la tenía. No cambia el estado: una cuenta suspendida sigue suspendida. */
    public void changePassword(String newPasswordHash, Instant now) {
        if (status == UserStatus.PENDING_ACTIVATION) {
            throw new IllegalStateException("la cuenta aún no fue activada");
        }
        validatePasswordHash(newPasswordHash);
        this.passwordHash = newPasswordHash;
        this.passwordChangedAt = now;
    }

    public void suspend() {
        this.status = UserStatus.SUSPENDED;
    }

    /** Reactiva una cuenta suspendida. Si nunca definió contraseña vuelve a esperar su activación. */
    public void activate() {
        this.status = passwordHash == null ? UserStatus.PENDING_ACTIVATION : UserStatus.ACTIVE;
    }

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    public boolean isPendingActivation() {
        return status == UserStatus.PENDING_ACTIVATION;
    }

    public boolean hasPassword() {
        return passwordHash != null;
    }

    private static void validatePasswordHash(String passwordHash) {
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("passwordHash no puede estar vacío");
        }
    }

    private static void validateFullName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("fullName no puede estar vacío");
        }
    }

    public UUID getId() {
        return id;
    }

    public Email getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public Role getRole() {
        return role;
    }

    public UserStatus getStatus() {
        return status;
    }

    public Instant getPasswordChangedAt() {
        return passwordChangedAt;
    }
}
