package io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects;

import java.util.UUID;

public record InstitutionMember(UUID userId, UUID institutionId, String studentCode) {
}
