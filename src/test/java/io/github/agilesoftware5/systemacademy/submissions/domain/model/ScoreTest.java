package io.github.agilesoftware5.systemacademy.submissions.domain.model;

import io.github.agilesoftware5.systemacademy.submissions.domain.model.aggregates.Submission;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.entities.Answer;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.entities.CriterionResult;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.CriterionVerdict;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.ScoreRules;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.CriterionVerdict.*;
import static org.junit.jupiter.api.Assertions.*;

/** BE-09: porcentaje de acierto por criterio, por respuesta y por entrega (decisión D-1). */
class ScoreTest {

    private static Answer gradedAnswer(UUID submissionId, CriterionVerdict... verdicts) {
        var answer = Answer.create(submissionId, UUID.randomUUID(), "respuesta");
        answer.startGrading();
        for (var verdict : verdicts) {
            answer.addCriterionResult(CriterionResult.create(answer.getId(), UUID.randomUUID(), verdict, "e", "f"));
        }
        answer.completeGrading("ok", "m");
        return answer;
    }

    @Test
    void criterionValuesAreOneHalfAndZero() {
        assertEquals(1.0, ScoreRules.points(MEETS));
        assertEquals(0.5, ScoreRules.points(PARTIALLY_MEETS));
        assertEquals(0.0, ScoreRules.points(DOES_NOT_MEET));
    }

    @Test
    void percentIsTheMeanOfCriteriaWithOneDecimal() {
        assertEquals(100.0, ScoreRules.percent(List.of(MEETS, MEETS)));
        assertEquals(75.0, ScoreRules.percent(List.of(MEETS, PARTIALLY_MEETS)));
        assertEquals(66.7, ScoreRules.percent(List.of(MEETS, MEETS, DOES_NOT_MEET)));
        assertEquals(0.0, ScoreRules.percent(List.of(DOES_NOT_MEET)));
        assertThrows(IllegalArgumentException.class, () -> ScoreRules.percent(List.of()));
    }

    @Test
    void passesAtEightyPercentOrMore() {
        assertTrue(ScoreRules.passes(80.0));
        assertTrue(ScoreRules.passes(100.0));
        assertFalse(ScoreRules.passes(79.9));
    }

    @Test
    void answerScoreIsNullUntilGraded() {
        var pending = Answer.create(UUID.randomUUID(), UUID.randomUUID(), "respuesta");
        assertNull(pending.scorePercent());
    }

    @Test
    void answerScoreUsesTheFinalVerdictSoTeacherOverridesCount() {
        var answer = gradedAnswer(UUID.randomUUID(), DOES_NOT_MEET, DOES_NOT_MEET);
        assertEquals(0.0, answer.scorePercent());

        answer.getCriterionResults().forEach(r -> r.overrideResult(MEETS, "el docente lo acepta"));

        assertEquals(100.0, answer.scorePercent());
    }

    @Test
    void submissionScoreAveragesAnswersAndIsNullWhileAnyIsUngraded() {
        var submission = Submission.start(UUID.randomUUID(), UUID.randomUUID());
        var first = gradedAnswer(submission.getId(), MEETS, MEETS);
        var second = Answer.create(submission.getId(), UUID.randomUUID(), "otra");
        submission.addAnswer(first);
        submission.addAnswer(second);

        assertNull(submission.scorePercent(), "una respuesta sin calificar no permite una nota final");

        second.startGrading();
        second.addCriterionResult(CriterionResult.create(second.getId(), UUID.randomUUID(), DOES_NOT_MEET, "e", "f"));
        second.completeGrading("ok", "m");

        assertEquals(50.0, submission.scorePercent());
    }

    @Test
    void improvementFeedbackIsClearedWhenGradingRestarts() {
        var answer = gradedAnswer(UUID.randomUUID(), DOES_NOT_MEET);
        answer.attachImprovementFeedback("repasa el tema");
        assertEquals("repasa el tema", answer.getImprovementFeedback());

        answer.markAsReviewed(UUID.randomUUID());
        assertThrows(IllegalStateException.class, answer::startGrading); // COMPLETED no se reinicia

        assertThrows(IllegalArgumentException.class, () -> answer.attachImprovementFeedback(" "));
    }
}
