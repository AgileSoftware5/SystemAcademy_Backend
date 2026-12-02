package io.github.agilesoftware5.systemacademy.submissions.application.internal.queryservices;

import io.github.agilesoftware5.systemacademy.submissions.application.queryservices.AiAccessQueryService;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.AiServiceAccess;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AiAccessQueryServiceImpl implements AiAccessQueryService {

    private final AiServiceAccess aiAccess;

    public AiAccessQueryServiceImpl(AiServiceAccess aiAccess) {
        this.aiAccess = aiAccess;
    }

    @Override
    public boolean isAiEnabled(UUID assessmentId) {
        return aiAccess.isEnabledForAssessment(assessmentId);
    }
}
