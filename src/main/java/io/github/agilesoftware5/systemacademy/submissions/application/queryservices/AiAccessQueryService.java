package io.github.agilesoftware5.systemacademy.submissions.application.queryservices;

import java.util.UUID;

public interface AiAccessQueryService {

    /** true si la IA puede usarse en esa evaluación (la institución pagó o el curso no pertenece a una institución). */
    boolean isAiEnabled(UUID assessmentId);
}
