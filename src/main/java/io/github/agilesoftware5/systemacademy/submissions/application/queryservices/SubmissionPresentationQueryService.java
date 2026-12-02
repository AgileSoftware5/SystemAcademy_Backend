package io.github.agilesoftware5.systemacademy.submissions.application.queryservices;

import io.github.agilesoftware5.systemacademy.shared.domain.Result;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.PaperExam.PaperFile;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Datos que acompañan a una entrega al mostrarla: puntaje de cada pregunta y si vino de un examen en papel. */
public interface SubmissionPresentationQueryService {

    Map<UUID, BigDecimal> questionPoints(UUID assessmentId);

    Set<UUID> paperSubmissionIds(Collection<UUID> submissionIds);

    /** El escaneo original de una entrega; solo lo ve el docente de la evaluación. */
    Result<PaperFile> paperFile(UUID submissionId, UUID teacherId);
}
