package io.github.agilesoftware5.systemacademy.assessments.interfaces.rest.resources;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/** Nueva ventana de la evaluación: hora de inicio y de cierre, ambas obligatorias. */
public record RescheduleAssessmentResource(@NotNull Instant opensAt, @NotNull Instant closesAt) {
}
