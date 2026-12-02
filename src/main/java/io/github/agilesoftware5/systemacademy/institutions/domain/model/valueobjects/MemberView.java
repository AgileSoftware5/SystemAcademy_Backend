package io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects;

import java.util.UUID;

/** Docente o alumno de una institución, tal como lo ve su responsable. */
public record MemberView(UUID userId, String fullName, String email, String role, String status, String studentCode) {
}
