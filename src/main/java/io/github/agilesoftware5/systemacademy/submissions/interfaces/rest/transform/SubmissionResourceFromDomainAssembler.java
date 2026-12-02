package io.github.agilesoftware5.systemacademy.submissions.interfaces.rest.transform;

import io.github.agilesoftware5.systemacademy.submissions.domain.model.aggregates.Submission;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.entities.Answer;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.entities.CriterionResult;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.ScoreRules;
import io.github.agilesoftware5.systemacademy.submissions.interfaces.rest.resources.AnswerResource;
import io.github.agilesoftware5.systemacademy.submissions.interfaces.rest.resources.CriterionResultResource;
import io.github.agilesoftware5.systemacademy.submissions.interfaces.rest.resources.SubmissionResource;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class SubmissionResourceFromDomainAssembler {

    private SubmissionResourceFromDomainAssembler() {
    }

    public static SubmissionResource toResource(
            Submission submission,
            GradingVisibility visibility
    ) {
        return toResource(submission, visibility, Map.of(), false);
    }

    /**
     * pointsByQuestion trae el puntaje de cada pregunta (suma 20). Si viene vacío no se calculan notas sobre 20.
     */
    public static SubmissionResource toResource(
            Submission submission,
            GradingVisibility visibility,
            Map<UUID, BigDecimal> pointsByQuestion,
            boolean paper
    ) {
        var answers = submission.getAnswers()
                .stream()
                .map(answer -> toResource(answer, visibility, pointsByQuestion))
                .toList();

        Double grade = null;
        Double maxScore = null;
        if (visibility != GradingVisibility.HIDDEN && !pointsByQuestion.isEmpty()) {
            maxScore = round2(pointsByQuestion.values().stream().mapToDouble(BigDecimal::doubleValue).sum());
            boolean allGraded = !submission.getAnswers().isEmpty()
                    && submission.getAnswers().stream().allMatch(a -> a.scorePercent() != null);
            if (allGraded) {
                grade = round2(submission.getAnswers().stream()
                        .mapToDouble(a -> earned(a.scorePercent(), pointsByQuestion.get(a.getQuestionId())))
                        .sum());
            }
        }

        // El porcentaje es parte de la calificación: el alumno solo lo ve cuando el docente publica los resultados.
        Double score = visibility == GradingVisibility.HIDDEN ? null : submission.scorePercent();
        return new SubmissionResource(
                submission.getId(),
                submission.getAssessmentId(),
                submission.getStudentId(),
                submission.getStatus(),
                submission.getStartedAt(),
                submission.getSubmittedAt(),
                score,
                score == null ? null : ScoreRules.passes(score),
                answers,
                grade,
                maxScore,
                paper
        );
    }

    private static double earned(Double percent, BigDecimal points) {
        return points == null ? 0.0 : percent / 100.0 * points.doubleValue();
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private static AnswerResource toResource(
            Answer answer,
            GradingVisibility visibility,
            Map<UUID, BigDecimal> pointsByQuestion
    ) {
        BigDecimal max = pointsByQuestion.get(answer.getQuestionId());
        Double maxPoints = max == null ? null : round2(max.doubleValue());
        Double points = max == null || answer.scorePercent() == null ? null : round2(earned(answer.scorePercent(), max));
        return switch (visibility) {
            case FULL -> new AnswerResource(
                    answer.getId(),
                    answer.getQuestionId(),
                    answer.getAnswerText(),
                    answer.getGradingStatus(),
                    answer.getAiGeneralFeedback(),
                    answer.getAiModel(),
                    answer.getErrorMessage(),
                    answer.scorePercent(),
                    improvementFor(answer),
                    answer.getReviewedBy(),
                    answer.getCriterionResults().stream()
                            .map(SubmissionResourceFromDomainAssembler::toFullResource)
                            .toList(),
                    points,
                    maxPoints
            );
            case RELEASED -> new AnswerResource(
                    answer.getId(),
                    answer.getQuestionId(),
                    answer.getAnswerText(),
                    answer.getGradingStatus(),
                    answer.getAiGeneralFeedback(),
                    null,
                    null,
                    answer.scorePercent(),
                    improvementFor(answer),
                    null,
                    answer.getCriterionResults().stream()
                            .map(SubmissionResourceFromDomainAssembler::toReleasedResource)
                            .toList(),
                    points,
                    maxPoints
            );
            case HIDDEN -> new AnswerResource(
                    answer.getId(),
                    answer.getQuestionId(),
                    answer.getAnswerText(),
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    List.of(),
                    null,
                    maxPoints
            );
        };
    }

    /** El consejo de mejora solo aplica mientras el acierto siga bajo el umbral (el docente puede haberlo corregido). */
    private static String improvementFor(Answer answer) {
        Double score = answer.scorePercent();
        return score != null && !ScoreRules.passes(score) ? answer.getImprovementFeedback() : null;
    }

    private static CriterionResultResource toFullResource(
            CriterionResult criterionResult
    ) {
        return new CriterionResultResource(
                criterionResult.getId(),
                criterionResult.getRubricCriterionId(),
                criterionResult.getAiVerdict(),
                criterionResult.getAiEvidence(),
                criterionResult.getAiFeedback(),
                criterionResult.getFinalVerdict(),
                criterionResult.getFinalFeedback()
        );
    }

    private static CriterionResultResource toReleasedResource(
            CriterionResult criterionResult
    ) {
        return new CriterionResultResource(
                criterionResult.getId(),
                criterionResult.getRubricCriterionId(),
                null,
                criterionResult.getAiEvidence(),
                null,
                criterionResult.getFinalVerdict(),
                criterionResult.getFinalFeedback()
        );
    }
}
