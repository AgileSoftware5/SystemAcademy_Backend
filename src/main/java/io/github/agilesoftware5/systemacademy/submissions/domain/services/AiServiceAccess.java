package io.github.agilesoftware5.systemacademy.submissions.domain.services;

import java.util.List;
import java.util.UUID;

/**
 * Si la IA está habilitada para una evaluación. Una evaluación de un curso de una institución NO PAGADA no puede usar la
 * IA (calificación, reintentos ni lectura de exámenes en papel); un curso sin institución no está sujeto al pago.
 */
public interface AiServiceAccess {

    boolean isEnabledForAssessment(UUID assessmentId);

    /** Entregas ya enviadas de la institución que esperan calificación (se reanudan cuando la institución paga). */
    List<UUID> submissionsAwaitingAi(UUID institutionId);
}
