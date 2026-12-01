package io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects;

import java.util.UUID;

public record CourseStudentView(UUID studentId, String fullName, String email, String studentCode) {
}
