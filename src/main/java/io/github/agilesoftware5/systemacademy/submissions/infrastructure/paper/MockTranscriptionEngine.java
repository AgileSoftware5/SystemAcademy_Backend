package io.github.agilesoftware5.systemacademy.submissions.infrastructure.paper;

import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.PaperExam.PaperFile;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.PaperExam.QuestionRef;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.PaperExam.TranscribedAnswer;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.PaperExamPorts.TranscriptionEngine;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

/** Transcripción simulada para desarrollo y pruebas sin servicio de IA: una respuesta de relleno por pregunta. */
@Component
@ConditionalOnProperty(name = "grading.engine", havingValue = "mock", matchIfMissing = true)
public class MockTranscriptionEngine implements TranscriptionEngine {

    @Override
    public List<TranscribedAnswer> transcribe(PaperFile file, List<QuestionRef> questions) {
        return questions.stream()
                .map(q -> new TranscribedAnswer(q.id(), "Respuesta manuscrita simulada de la pregunta " + q.position()))
                .toList();
    }
}
