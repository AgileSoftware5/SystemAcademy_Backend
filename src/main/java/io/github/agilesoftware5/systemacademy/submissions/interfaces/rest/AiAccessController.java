package io.github.agilesoftware5.systemacademy.submissions.interfaces.rest;

import io.github.agilesoftware5.systemacademy.submissions.application.queryservices.AiAccessQueryService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
public class AiAccessController {

    public record AiAccessResource(boolean enabled, String reason) {
    }

    private final AiAccessQueryService queries;

    public AiAccessController(AiAccessQueryService queries) {
        this.queries = queries;
    }

    @GetMapping("/api/v1/assessments/{assessmentId}/ai-access")
    @Operation(summary = "¿La IA está habilitada para esta evaluación?",
            description = "Es false cuando la institución dueña del curso aún no pagó el servicio; las entregas quedan en espera y se califican al pagar.")
    public ResponseEntity<AiAccessResource> aiAccess(@PathVariable UUID assessmentId) {
        boolean enabled = queries.isAiEnabled(assessmentId);
        return ResponseEntity.ok(new AiAccessResource(enabled,
                enabled ? null : "La institución aún no pagó el servicio: la IA (calificación y lectura de exámenes en papel) está deshabilitada."));
    }
}
