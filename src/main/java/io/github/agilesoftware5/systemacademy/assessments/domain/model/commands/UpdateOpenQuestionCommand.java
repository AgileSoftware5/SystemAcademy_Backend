package io.github.agilesoftware5.systemacademy.assessments.domain.model.commands;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record UpdateOpenQuestionCommand(
        UUID assessmentId,
        UUID questionId,
        UUID teacherId,
        String stem,
        String modelAnswer,
        String explanation,
        List<String> criteriaDescriptions,
        BigDecimal points
) {

    public UpdateOpenQuestionCommand(UUID assessmentId, UUID questionId, UUID teacherId, String stem, String modelAnswer,
                                     String explanation, List<String> criteriaDescriptions) {
        this(assessmentId, questionId, teacherId, stem, modelAnswer, explanation, criteriaDescriptions, null);
    }
}
