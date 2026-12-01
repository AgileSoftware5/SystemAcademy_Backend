package io.github.agilesoftware5.systemacademy.submissions.interfaces.rest.resources;

import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.GradingStatus;

import java.util.List;
import java.util.UUID;

public record AnswerResource(
        UUID id,
        UUID questionId,
        String answerText,
        GradingStatus gradingStatus,
        String aiGeneralFeedback,
        String aiModel,
        String errorMessage,
        Double scorePercent,
        String improvementFeedback,
        UUID reviewedBy,
        List<CriterionResultResource> criterionResults,
        /** Puntos obtenidos y puntos de la pregunta (la evaluación suma 20). */
        Double points,
        Double maxPoints
) {

    public AnswerResource(UUID id, UUID questionId, String answerText, GradingStatus gradingStatus, String aiGeneralFeedback,
                          String aiModel, String errorMessage, Double scorePercent, String improvementFeedback, UUID reviewedBy,
                          List<CriterionResultResource> criterionResults) {
        this(id, questionId, answerText, gradingStatus, aiGeneralFeedback, aiModel, errorMessage, scorePercent,
                improvementFeedback, reviewedBy, criterionResults, null, null);
    }
}
