package io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects;

/** Roles del sistema. Determina qué puede hacer un usuario autenticado. */
public enum Role {
    ADMIN,
    TEACHER,
    STUDENT,
    /** Responsable de una institución validada: crea docentes, alumnos y cursos de su institución. */
    INSTITUTION
}
