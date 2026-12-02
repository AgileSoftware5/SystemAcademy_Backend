package io.github.agilesoftware5.systemacademy.shared.domain.events;

import java.util.UUID;

/** Una institución se registró y espera la validación del administrador. */
public record InstitutionRegisteredEvent(UUID institutionId, String institutionName, String kind, String ownerFullName, String ownerEmail) {
}
