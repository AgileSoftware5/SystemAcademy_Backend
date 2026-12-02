package io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects;

import java.util.List;

/** Datos para pedir el consejo de mejora (BE-12): la pregunta, la respuesta y cómo quedó cada criterio. */
public record ImprovementInput(
        String questionStem,
        String modelAnswer,
        String answerText,
        double scorePercent,
        List<Criterion> criteria
) {
    public record Criterion(String description, CriterionVerdict verdict, String feedback) {
    }
}
