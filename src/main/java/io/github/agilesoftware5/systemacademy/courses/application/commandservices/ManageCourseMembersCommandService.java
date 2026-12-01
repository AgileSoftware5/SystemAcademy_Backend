package io.github.agilesoftware5.systemacademy.courses.application.commandservices;

import io.github.agilesoftware5.systemacademy.courses.domain.model.aggregates.Course;
import io.github.agilesoftware5.systemacademy.courses.domain.model.aggregates.Enrollment;
import io.github.agilesoftware5.systemacademy.shared.domain.Result;

import java.util.UUID;

/** Altas administrativas sobre un curso: las hace el responsable de la institución, no el alumno ni el docente. */
public interface ManageCourseMembersCommandService {

    /** Cambia el docente a cargo del curso. */
    Result<Course> assignInstructor(UUID courseId, UUID instructorId);

    /** Matricula a un alumno directamente (idempotente: si ya está matriculado devuelve su matrícula). */
    Result<Enrollment> enrollStudent(UUID courseId, UUID studentId);
}
