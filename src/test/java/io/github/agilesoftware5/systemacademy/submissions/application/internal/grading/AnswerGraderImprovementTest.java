package io.github.agilesoftware5.systemacademy.submissions.application.internal.grading;

import io.github.agilesoftware5.systemacademy.submissions.domain.model.aggregates.Submission;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.entities.Answer;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.*;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.GradingEngine;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.GradingEngineException;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.ImprovementEngine;
import io.github.agilesoftware5.systemacademy.submissions.support.InMemorySubmissionRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.CriterionVerdict.*;
import static org.junit.jupiter.api.Assertions.*;

/** BE-12: el consejo de mejora se pide solo cuando el acierto queda bajo 80 % y nunca rompe la calificación. */
class AnswerGraderImprovementTest {

    private final UUID criterionA = UUID.randomUUID();
    private final UUID criterionB = UUID.randomUUID();

    private InMemorySubmissionRepository repository;
    private SimpleMeterRegistry meters;
    private Submission submission;
    private Answer answer;
    private CriterionVerdict verdictA;
    private CriterionVerdict verdictB;
    private final List<ImprovementInput> improvementCalls = new ArrayList<>();
    private ImprovementEngine improvement;

    @BeforeEach
    void setUp() {
        repository = new InMemorySubmissionRepository();
        meters = new SimpleMeterRegistry();
        improvementCalls.clear();
        improvement = input -> {
            improvementCalls.add(input);
            return "repasa los criterios pendientes";
        };
        verdictA = MEETS;
        verdictB = MEETS;

        submission = Submission.start(UUID.randomUUID(), UUID.randomUUID());
        answer = Answer.create(submission.getId(), UUID.randomUUID(), "respuesta");
        submission.addAnswer(answer);
        submission.submit();
        repository.save(submission);
    }

    private AnswerGrader grader(ImprovementEngine improvementEngine) {
        GradingEngine engine = input -> new GradingResult("bien", "m", List.of(
                new CriterionGradingResult(criterionA, verdictA, "e", "feedback a"),
                new CriterionGradingResult(criterionB, verdictB, "e", "feedback b")));
        return new AnswerGrader(
                repository,
                (assessmentId, questionId, text) -> new QuestionGradingInput(questionId, "enunciado", "modelo", text,
                        List.of(new RubricCriterionInput(criterionA, "criterio a"), new RubricCriterionInput(criterionB, "criterio b"))),
                engine, improvementEngine, meters);
    }

    private Answer stored() {
        return repository.findById(submission.getId()).orElseThrow().getAnswers().get(0);
    }

    @Test
    void belowThresholdGeneratesAndPersistsTheAdvice() {
        verdictA = MEETS;
        verdictB = DOES_NOT_MEET; // 50 %

        var result = grader(improvement).grade(submission, answer.getId());

        assertTrue(result.isSuccess());
        assertEquals(50.0, stored().scorePercent());
        assertEquals("repasa los criterios pendientes", stored().getImprovementFeedback());
        assertEquals(1, improvementCalls.size());
        var sent = improvementCalls.get(0);
        assertEquals(50.0, sent.scorePercent());
        assertEquals("criterio b", sent.criteria().get(1).description());
        assertEquals(DOES_NOT_MEET, sent.criteria().get(1).verdict());
        assertEquals(1.0, meters.counter("grading.improvement", "result", "generated").count());
    }

    @Test
    void atOrAboveThresholdNoAdviceIsRequested() {
        verdictA = MEETS;
        verdictB = MEETS; // 100 %

        grader(improvement).grade(submission, answer.getId());

        assertTrue(improvementCalls.isEmpty());
        assertNull(stored().getImprovementFeedback());
        assertEquals(1.0, meters.counter("grading.answers", "result", "completed").count());
    }

    @Test
    void adviceFailureDoesNotFailTheGrading() {
        verdictA = DOES_NOT_MEET;
        verdictB = DOES_NOT_MEET;
        var attempts = new AtomicInteger();
        ImprovementEngine broken = input -> {
            attempts.incrementAndGet();
            throw new GradingEngineException("el servicio de IA no está disponible");
        };

        var result = grader(broken).grade(submission, answer.getId());

        assertTrue(result.isSuccess(), "la calificación ya guardada sigue siendo válida");
        assertEquals(GradingStatus.COMPLETED, stored().getGradingStatus());
        assertNull(stored().getImprovementFeedback());
        assertEquals(1, attempts.get());
        assertEquals(1.0, meters.counter("grading.improvement", "result", "failed").count());
    }

    @Test
    void withoutAnImprovementEngineGradingStillWorks() {
        verdictA = DOES_NOT_MEET;
        verdictB = DOES_NOT_MEET;

        var result = grader(null).grade(submission, answer.getId());

        assertTrue(result.isSuccess());
        assertNull(stored().getImprovementFeedback());
    }

    @Test
    void failedGradingIsCountedInTheMetrics() {
        GradingEngine failing = input -> {
            throw new GradingEngineException("saturado");
        };
        var grader = new AnswerGrader(repository,
                (assessmentId, questionId, text) -> new QuestionGradingInput(questionId, "e", "m", text,
                        List.of(new RubricCriterionInput(criterionA, "a"))),
                failing, improvement, meters);

        assertTrue(grader.grade(submission, answer.getId()).isFailure());

        assertEquals(1.0, meters.counter("grading.answers", "result", "failed").count());
        assertTrue(improvementCalls.isEmpty());
    }
}
