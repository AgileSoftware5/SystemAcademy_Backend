package io.github.agilesoftware5.systemacademy.submissions.interfaces.rest.transform;

import io.github.agilesoftware5.systemacademy.submissions.domain.model.aggregates.Submission;
import io.github.agilesoftware5.systemacademy.submissions.support.SubmissionFixtures;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Nota sobre 20: porcentaje de la respuesta por el puntaje de su pregunta, sumado. */
class SubmissionScoreOutOfTwentyTest {

    @Test
    void theGradeIsThePercentOfEachAnswerTimesItsQuestionPoints() {
        Submission submission = SubmissionFixtures.gradedSubmission(); // un criterio MEETS: 100 %
        UUID questionId = submission.getAnswers().get(0).getQuestionId();

        var resource = SubmissionResourceFromDomainAssembler.toResource(submission, GradingVisibility.FULL,
                Map.of(questionId, new BigDecimal("20")), false);

        assertEquals(20.0, resource.score());
        assertEquals(20.0, resource.maxScore());
        assertEquals(20.0, resource.answers().get(0).points());
        assertEquals(20.0, resource.answers().get(0).maxPoints());
    }

    @Test
    void anAnswerThatDoesNotMeetTheCriterionScoresZero() {
        Submission submission = SubmissionFixtures.gradedSubmission();
        var answer = submission.getAnswers().get(0);
        submission.overrideCriterionResult(answer.getId(), answer.getCriterionResults().get(0).getId(),
                io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.CriterionVerdict.DOES_NOT_MEET,
                "mal", UUID.randomUUID());

        var resource = SubmissionResourceFromDomainAssembler.toResource(submission, GradingVisibility.FULL,
                Map.of(answer.getQuestionId(), new BigDecimal("20")), false);

        assertEquals(0.0, resource.score());
    }

    @Test
    void questionsTheStudentLeftUnansweredAddZeroButStillCountInTheMaximum() {
        Submission submission = SubmissionFixtures.gradedSubmission();
        var answered = submission.getAnswers().get(0).getQuestionId();

        var resource = SubmissionResourceFromDomainAssembler.toResource(submission, GradingVisibility.FULL,
                Map.of(answered, new BigDecimal("7.5"), UUID.randomUUID(), new BigDecimal("12.5")), false);

        assertEquals(7.5, resource.score());
        assertEquals(20.0, resource.maxScore());
    }

    @Test
    void thereIsNoGradeWhileAnAnswerIsStillUngraded() {
        Submission submission = SubmissionFixtures.submittedWithOneAnswer();
        UUID questionId = submission.getAnswers().get(0).getQuestionId();

        var resource = SubmissionResourceFromDomainAssembler.toResource(submission, GradingVisibility.FULL,
                Map.of(questionId, new BigDecimal("20")), false);

        assertNull(resource.score());
        assertEquals(20.0, resource.maxScore());
    }

    @Test
    void theStudentSeesNoGradeUntilTheTeacherReleasesTheResults() {
        Submission submission = SubmissionFixtures.gradedSubmission();
        UUID questionId = submission.getAnswers().get(0).getQuestionId();
        var points = Map.of(questionId, new BigDecimal("20"));

        var hidden = SubmissionResourceFromDomainAssembler.toResource(submission, GradingVisibility.HIDDEN, points, false);
        var released = SubmissionResourceFromDomainAssembler.toResource(submission, GradingVisibility.RELEASED, points, false);

        assertNull(hidden.score());
        assertNull(hidden.maxScore());
        assertNull(hidden.answers().get(0).points());
        assertEquals(20.0, released.score());
    }

    @Test
    void paperSubmissionsAreMarked() {
        Submission submission = SubmissionFixtures.submittedWithOneAnswer();

        assertTrue(SubmissionResourceFromDomainAssembler.toResource(submission, GradingVisibility.FULL, Map.of(), true).paper());
        assertFalse(SubmissionResourceFromDomainAssembler.toResource(submission, GradingVisibility.FULL).paper());
    }
}
