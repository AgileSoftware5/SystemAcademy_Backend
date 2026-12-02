package io.github.agilesoftware5.systemacademy.submissions.domain.services;

import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.PaperExam.QuestionRef;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Lo que submissions necesita saber de una evaluación, sin depender del modelo de assessments. */
public interface AssessmentAccessProvider {

    boolean isTaughtBy(UUID assessmentId, UUID teacherId);

    boolean areResultsReleased(UUID assessmentId);

    boolean isOpenForSubmissions(UUID assessmentId, Instant now);

    boolean isStudentEnrolled(UUID assessmentId, UUID studentId);

    boolean hasQuestion(UUID assessmentId, UUID questionId);

    /** Puntaje efectivo de cada pregunta (suma 20). Vacío si la evaluación no existe. */
    default Map<UUID, BigDecimal> questionPoints(UUID assessmentId) {
        return Map.of();
    }

    /** Preguntas en orden, para ubicarlas en un examen escaneado. */
    default List<QuestionRef> questionRefs(UUID assessmentId) {
        return List.of();
    }

    /** Publicada o cerrada: solo entonces puede recibir entregas (también las de papel). */
    default boolean isPublishedOrClosed(UUID assessmentId) {
        return false;
    }
}
