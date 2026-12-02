package io.github.agilesoftware5.systemacademy.submissions.infrastructure.grading;

import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.CriterionVerdict;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.ImprovementInput;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.ImprovementEngine;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.stream.Collectors;

/** Consejo de mejora simulado para desarrollo sin servicio de IA. */
@Component
@ConditionalOnProperty(name = "grading.engine", havingValue = "mock", matchIfMissing = true)
public class MockImprovementEngine implements ImprovementEngine {

    @Override
    public String improve(ImprovementInput input) {
        String pending = input.criteria().stream()
                .filter(c -> c.verdict() != CriterionVerdict.MEETS)
                .map(ImprovementInput.Criterion::description)
                .collect(Collectors.joining("; "));
        return "Repasa estos puntos antes de volver a intentarlo: " + pending + ".";
    }
}
