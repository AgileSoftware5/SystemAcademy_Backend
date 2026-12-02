package io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects;

import java.util.UUID;

public record InstitutionCourseView(UUID id, String code, String name, String subject, String enrollmentCode,
                                    UUID teacherId, String teacherName, int studentCount) {
}
