package io.github.agilesoftware5.systemacademy.submissions.domain.services;

import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.PaperExam.PaperFile;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.PaperExam.QuestionRef;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.PaperExam.TranscribedAnswer;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Puertos que necesita el flujo de examen en papel. Cada uno lo implementa un adaptador de infraestructura. */
public final class PaperExamPorts {

    private PaperExamPorts() {
    }

    /** Lee el escaneo (PDF, PNG o JPG) y devuelve el texto manuscrito de cada pregunta. Lanza GradingEngineException si falla. */
    public interface TranscriptionEngine {
        List<TranscribedAnswer> transcribe(PaperFile file, List<QuestionRef> questions);
    }

    /** Resuelve el código de alumno contra los alumnos matriculados en el curso de la evaluación. */
    public interface StudentDirectory {
        Optional<UUID> findEnrolledStudentByCode(UUID assessmentId, String studentCode);
    }

    public interface PaperFileStore {
        void save(UUID submissionId, PaperFile file, UUID uploadedBy);

        Optional<PaperFile> find(UUID submissionId);

        Set<UUID> submissionsWithPaper(Collection<UUID> submissionIds);
    }
}
