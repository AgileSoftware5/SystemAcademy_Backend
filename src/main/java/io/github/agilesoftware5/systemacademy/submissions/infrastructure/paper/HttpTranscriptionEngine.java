package io.github.agilesoftware5.systemacademy.submissions.infrastructure.paper;

import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.PaperExam.PaperFile;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.PaperExam.QuestionRef;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.PaperExam.TranscribedAnswer;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.GradingEngineException;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.PaperExamPorts.TranscriptionEngine;
import io.github.agilesoftware5.systemacademy.submissions.infrastructure.grading.AiCallRetry;
import io.github.agilesoftware5.systemacademy.submissions.infrastructure.grading.HttpGradingEngine;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Base64;
import java.util.List;
import java.util.UUID;

/** Pide al microservicio SystemAcademy_AI que lea el examen escaneado (POST /api/v1/transcribe). Activo con grading.engine=http. */
@Component
@ConditionalOnProperty(name = "grading.engine", havingValue = "http")
public class HttpTranscriptionEngine implements TranscriptionEngine {

    private final RestClient client;
    private final AiCallRetry retry;

    @Autowired
    public HttpTranscriptionEngine(
            @Value("${grading.ai.base-url}") String baseUrl,
            @Value("${grading.ai.api-key:}") String apiKey,
            @Value("${grading.ai.transcribe-timeout-seconds:150}") int timeoutSeconds,
            AiCallRetry retry
    ) {
        this.client = HttpGradingEngine.buildClient(baseUrl, apiKey, timeoutSeconds);
        this.retry = retry;
    }

    @Override
    public List<TranscribedAnswer> transcribe(PaperFile file, List<QuestionRef> questions) {
        var request = new AiTranscribeRequest(
                Base64.getEncoder().encodeToString(file.data()),
                file.contentType(),
                questions.stream().map(q -> new AiQuestion(q.id(), q.position(), q.stem())).toList());
        AiTranscribeResponse response = retry.call("transcribe",
                () -> HttpGradingEngine.post(client, "/api/v1/transcribe", request, AiTranscribeResponse.class));
        if (response == null || response.answers() == null) {
            throw new GradingEngineException("el servicio de IA devolvió una transcripción vacía");
        }
        return response.answers().stream().map(a -> new TranscribedAnswer(a.questionId(), a.text())).toList();
    }

    record AiQuestion(UUID id, int position, String stem) {
    }

    record AiTranscribeRequest(String fileBase64, String contentType, List<AiQuestion> questions) {
    }

    record AiAnswer(UUID questionId, String text) {
    }

    record AiTranscribeResponse(List<AiAnswer> answers, String model) {
    }
}
