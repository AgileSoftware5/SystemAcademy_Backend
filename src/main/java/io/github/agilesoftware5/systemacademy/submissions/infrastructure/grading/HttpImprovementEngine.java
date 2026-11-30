package io.github.agilesoftware5.systemacademy.submissions.infrastructure.grading;

import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.CriterionVerdict;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.ImprovementInput;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.GradingEngineException;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.ImprovementEngine;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

/** Pide el consejo de mejora al microservicio SystemAcademy_AI (POST /api/v1/improve). Activo con grading.engine=http. */
@Component
@ConditionalOnProperty(name = "grading.engine", havingValue = "http")
public class HttpImprovementEngine implements ImprovementEngine {

    private final RestClient client;
    private final AiCallRetry retry;

    @Autowired
    public HttpImprovementEngine(
            @Value("${grading.ai.base-url}") String baseUrl,
            @Value("${grading.ai.api-key:}") String apiKey,
            @Value("${grading.ai.timeout-seconds:90}") int timeoutSeconds,
            AiCallRetry retry
    ) {
        this.client = HttpGradingEngine.buildClient(baseUrl, apiKey, timeoutSeconds);
        this.retry = retry;
    }

    @Override
    public String improve(ImprovementInput input) {
        var request = new AiImproveRequest(
                input.questionStem(),
                input.answerText(),
                input.scorePercent(),
                input.criteria().stream()
                        .map(c -> new AiImproveCriterion(c.description(), c.verdict(), c.feedback()))
                        .toList(),
                input.modelAnswer()
        );
        AiImproveResponse response = retry.call("improve",
                () -> HttpGradingEngine.post(client, "/api/v1/improve", request, AiImproveResponse.class));
        if (response == null || response.improvementFeedback() == null || response.improvementFeedback().isBlank()) {
            throw new GradingEngineException("el servicio de IA devolvió un consejo de mejora vacío");
        }
        return response.improvementFeedback().trim();
    }

    record AiImproveCriterion(String description, CriterionVerdict verdict, String feedback) {
    }

    record AiImproveRequest(
            String questionStem,
            String answerText,
            double scorePercent,
            List<AiImproveCriterion> criteria,
            String modelAnswer
    ) {
    }

    record AiImproveResponse(String improvementFeedback, String model) {
    }
}
