package io.github.agilesoftware5.systemacademy.assessments.domain.model;

import io.github.agilesoftware5.systemacademy.assessments.domain.model.aggregates.Assessment;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** El puntaje de cada pregunta: toda evaluación nueva debe sumar exactamente 20 (puede haber decimales). */
class AssessmentPointsTest {

    private final Instant opens = Instant.now().plus(1, ChronoUnit.DAYS);
    private final Instant closes = opens.plus(2, ChronoUnit.HOURS);

    private Assessment draftWith(String... points) {
        var assessment = Assessment.create(UUID.randomUUID(), "Parcial", "Instrucciones");
        int n = 1;
        for (String p : points) {
            assessment.addOpenQuestion("Pregunta " + n++, "Modelo", null, List.of("Criterio"), p == null ? null : new BigDecimal(p));
        }
        return assessment;
    }

    @Test
    void publishesWhenThePointsAddUpToTwenty() {
        var assessment = draftWith("5", "7.5", "7.5");

        assessment.publish(opens, closes);

        assertEquals(io.github.agilesoftware5.systemacademy.assessments.domain.model.valueobjects.AssessmentStatus.PUBLISHED, assessment.getStatus());
    }

    @Test
    void decimalPointsAreAcceptedAndMustStillSumTwenty() {
        draftWith("6.67", "6.67", "6.66").publish(opens, closes);

        var wrong = draftWith("6.67", "6.67", "6.67");
        var ex = assertThrows(IllegalArgumentException.class, () -> wrong.publish(opens, closes));
        assertTrue(ex.getMessage().contains("20"), ex.getMessage());
    }

    @Test
    void doesNotPublishWhenThePointsDoNotSumTwenty() {
        var under = draftWith("5", "5");
        var over = draftWith("10", "10", "1");

        assertThrows(IllegalArgumentException.class, () -> under.publish(opens, closes));
        assertThrows(IllegalArgumentException.class, () -> over.publish(opens, closes));
    }

    @Test
    void doesNotPublishWhenSomeQuestionsHaveNoPoints() {
        var assessment = draftWith("10", null);

        var ex = assertThrows(IllegalArgumentException.class, () -> assessment.publish(opens, closes));
        assertTrue(ex.getMessage().contains("puntaje"));
    }

    @Test
    void pointsMustBePositiveWithAtMostTwoDecimals() {
        var assessment = Assessment.create(UUID.randomUUID(), "Parcial", null);

        assertThrows(IllegalArgumentException.class, () -> assessment.addOpenQuestion("P", "M", null, List.of("C"), BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> assessment.addOpenQuestion("P", "M", null, List.of("C"), new BigDecimal("-1")));
        assertThrows(IllegalArgumentException.class, () -> assessment.addOpenQuestion("P", "M", null, List.of("C"), new BigDecimal("2.345")));
    }

    @Test
    void anAssessmentWithoutAnyPointsKeepsPublishingAndSplitsTheTwentyEvenly() {
        var assessment = draftWith(null, null, null, null);

        assessment.publish(opens, closes);

        var points = assessment.effectivePoints().values();
        assertEquals(4, points.size());
        points.forEach(p -> assertEquals(0, p.compareTo(new BigDecimal("5"))));
    }

    @Test
    void effectivePointsUseTheConfiguredValues() {
        var assessment = draftWith("12.5", "7.5");

        var points = assessment.effectivePoints().values().stream().toList();

        assertEquals(0, points.get(0).compareTo(new BigDecimal("12.5")));
        assertEquals(0, points.get(1).compareTo(new BigDecimal("7.5")));
    }

    @Test
    void updatingAQuestionWithoutPointsKeepsItsPointsAndWithPointsChangesThem() {
        var assessment = draftWith("10", "10");
        var id = assessment.getQuestions().get(0).getId();

        assessment.updateOpenQuestion(id, "Nuevo enunciado", "Modelo", null, List.of("C"));
        assertEquals(0, assessment.getQuestions().get(0).getPoints().compareTo(new BigDecimal("10")));

        assessment.updateOpenQuestion(id, "Nuevo enunciado", "Modelo", null, List.of("C"), new BigDecimal("4"), true);
        assertEquals(0, assessment.getQuestions().get(0).getPoints().compareTo(new BigDecimal("4")));
    }
}
