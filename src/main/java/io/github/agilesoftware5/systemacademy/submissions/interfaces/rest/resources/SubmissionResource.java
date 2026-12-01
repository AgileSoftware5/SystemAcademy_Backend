package io.github.agilesoftware5.systemacademy.submissions.interfaces.rest.resources;

import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.SubmissionStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record SubmissionResource(
        UUID id,
        UUID assessmentId,
        UUID studentId,
        SubmissionStatus status,
        OffsetDateTime startedAt,
        OffsetDateTime submittedAt,
        Double scorePercent,
        Boolean passed,
        List<AnswerResource> answers,
        /** Nota sobre maxScore (20); null mientras haya respuestas sin calificar o la nota no sea visible. */
        Double score,
        Double maxScore,
        /** true si la entrega salió de un examen resuelto en papel y escaneado por el docente. */
        Boolean paper
) {

    public SubmissionResource(UUID id, UUID assessmentId, UUID studentId, SubmissionStatus status, OffsetDateTime startedAt,
                              OffsetDateTime submittedAt, Double scorePercent, Boolean passed, List<AnswerResource> answers) {
        this(id, assessmentId, studentId, status, startedAt, submittedAt, scorePercent, passed, answers, null, null, false);
    }
}
