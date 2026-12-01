package io.github.agilesoftware5.systemacademy.courses.domain.model.aggregates;

import io.github.agilesoftware5.systemacademy.courses.domain.model.valueobjects.CourseStatus;

import java.util.Objects;
import java.util.UUID;
import io.github.agilesoftware5.systemacademy.courses.domain.model.valueobjects.Subject;
import java.time.Instant;

/** Aggregate root de un curso. El docente dueño lo crea y define su código de matrícula. */
public class Course {

    private final UUID id;
    private UUID instructorId;
    private final UUID createdBy;
    private final String code;
    private final String name;
    private final String description;
    private final String enrollmentCode;
    private CourseStatus status;
    private final Instant createdAt;
    private final Instant updatedAt;
    /** Institución dueña del curso (null en cursos creados directamente por un docente). */
    private final UUID institutionId;
    private final Subject subject;

    private Course(UUID id, UUID instructorId, UUID createdBy, String code, String name,
                    String description, String enrollmentCode, CourseStatus status, Instant createdAt,
                   Instant updatedAt, UUID institutionId, Subject subject) {
        this.id = id;
        this.instructorId = instructorId;
        this.createdBy = createdBy;
        this.code = code;
        this.name = name;
        this.description = description;
        this.enrollmentCode = enrollmentCode;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.institutionId = institutionId;
        this.subject = subject;
    }

    /** Alta de un curso nuevo: siempre nace ACTIVE. El enrollmentCode ya viene generado y validado como único. */
    public static Course create(UUID instructorId, UUID createdBy, String code, String name,
                                 String description, String enrollmentCode) {
        return create(instructorId, createdBy, code, name, description, enrollmentCode, null, null);
    }

    /** Alta de un curso de una institución: lleva la materia y la institución dueña. */
    public static Course create(UUID instructorId, UUID createdBy, String code, String name,
                                 String description, String enrollmentCode, UUID institutionId, Subject subject) {
        Objects.requireNonNull(instructorId, "instructorId no puede ser null");
        Objects.requireNonNull(createdBy, "createdBy no puede ser null");
        validateCode(code);
        validateName(name);
        Objects.requireNonNull(enrollmentCode, "enrollmentCode no puede ser null");
        return new Course(UUID.randomUUID(), instructorId, createdBy, code, name, description, enrollmentCode, CourseStatus.ACTIVE, null, null, institutionId, subject);
    }

    /** Reconstrucción desde persistencia: no revalida invariantes de negocio, ya son datos confiables. */
    public static Course fromPersistence(UUID id, UUID instructorId, UUID createdBy, String code, String name,
                                          String description, String enrollmentCode, CourseStatus status, Instant createdAt,
                                         Instant updatedAt) {
        return fromPersistence(id, instructorId, createdBy, code, name, description, enrollmentCode, status, createdAt,
                updatedAt, null, null);
    }

    public static Course fromPersistence(UUID id, UUID instructorId, UUID createdBy, String code, String name,
                                          String description, String enrollmentCode, CourseStatus status, Instant createdAt,
                                         Instant updatedAt, UUID institutionId, Subject subject) {
        return new Course(id, instructorId, createdBy, code, name, description, enrollmentCode, status, createdAt,
                updatedAt, institutionId, subject);
    }

    /** Cambia al docente a cargo del curso. */
    public void reassignInstructor(UUID newInstructorId) {
        Objects.requireNonNull(newInstructorId, "instructorId no puede ser null");
        this.instructorId = newInstructorId;
    }

    public void archive() {
        this.status = CourseStatus.ARCHIVED;
    }

    public boolean isActive() {
        return status == CourseStatus.ACTIVE;
    }

    private static void validateCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("code no puede estar vacío");
        }
    }

    private static void validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name no puede estar vacío");
        }
    }

    public UUID getId() {
        return id;
    }

    public UUID getInstructorId() {
        return instructorId;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getEnrollmentCode() {
        return enrollmentCode;
    }

    public CourseStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public UUID getInstitutionId() {
        return institutionId;
    }

    public Subject getSubject() {
        return subject;
    }
}
