package io.github.agilesoftware5.systemacademy.courses.domain.model.commands;

import io.github.agilesoftware5.systemacademy.courses.domain.model.valueobjects.Subject;
import java.util.UUID;

public record CreateCourseCommand(UUID instructorId, UUID createdBy, String code, String name, String description,
                                  UUID institutionId, Subject subject) {

    /** Curso creado directamente por un docente, sin institución. */
    public CreateCourseCommand(UUID instructorId, UUID createdBy, String code, String name, String description) {
        this(instructorId, createdBy, code, name, description, null, null);
    }
}
