package io.github.agilesoftware5.systemacademy.submissions.domain.services;

import io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects.ImprovementInput;

/** Genera el consejo de mejora para una respuesta bajo el umbral (BE-12 / IA-05). */
public interface ImprovementEngine {

    /** @throws GradingEngineException si el motor no pudo generarlo; el llamador decide si eso importa. */
    String improve(ImprovementInput input);
}
