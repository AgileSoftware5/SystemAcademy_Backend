package io.github.agilesoftware5.systemacademy.submissions.support;

import io.github.agilesoftware5.systemacademy.submissions.domain.services.AiServiceAccess;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Doble de prueba: la IA está habilitada salvo que se indique lo contrario (institución sin pago). */
public class StubAiServiceAccess implements AiServiceAccess {

    public boolean enabled = true;
    public final List<UUID> awaiting = new ArrayList<>();

    public static StubAiServiceAccess enabled() {
        return new StubAiServiceAccess();
    }

    public static StubAiServiceAccess disabled() {
        var stub = new StubAiServiceAccess();
        stub.enabled = false;
        return stub;
    }

    @Override
    public boolean isEnabledForAssessment(UUID assessmentId) {
        return enabled;
    }

    @Override
    public List<UUID> submissionsAwaitingAi(UUID institutionId) {
        return awaiting;
    }
}
