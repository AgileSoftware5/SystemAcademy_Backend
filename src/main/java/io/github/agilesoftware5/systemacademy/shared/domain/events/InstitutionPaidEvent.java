package io.github.agilesoftware5.systemacademy.shared.domain.events;

import java.util.UUID;

/**
 * Una institución pasó a PAGADO (por pago simulado o porque el administrador la habilitó). Lo escucha el contexto de
 * entregas para calificar lo que quedó en espera mientras la IA estaba deshabilitada.
 */
public record InstitutionPaidEvent(UUID institutionId) {
}
