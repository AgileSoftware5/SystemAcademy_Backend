package io.github.agilesoftware5.systemacademy.submissions.application.commandservices;

import io.github.agilesoftware5.systemacademy.shared.domain.Result;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.aggregates.Submission;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.PaperExam.PaperFile;

import java.util.UUID;

/**
 * El docente sube el escaneo de un examen resuelto a mano junto con el código del alumno. El sistema transcribe
 * cada respuesta, crea la entrega del alumno y la envía a calificar con IA como cualquier otra entrega.
 */
public interface RegisterPaperSubmissionCommandService {

    record Command(UUID assessmentId, UUID teacherId, String studentCode, PaperFile file) {
    }

    Result<Submission> handle(Command command);
}
