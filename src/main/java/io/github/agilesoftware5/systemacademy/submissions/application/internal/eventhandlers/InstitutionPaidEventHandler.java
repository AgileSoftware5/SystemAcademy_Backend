package io.github.agilesoftware5.systemacademy.submissions.application.internal.eventhandlers;

import io.github.agilesoftware5.systemacademy.shared.domain.events.InstitutionPaidEvent;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.AiServiceAccess;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Al pagar la institución (o ser habilitada por el administrador) se califican las entregas que esperaban la IA. */
@Component
@ConditionalOnProperty(name = "grading.auto-on-submit", havingValue = "true", matchIfMissing = true)
public class InstitutionPaidEventHandler {

    private static final Logger log = LoggerFactory.getLogger(InstitutionPaidEventHandler.class);

    private final AiServiceAccess aiAccess;
    private final SubmissionSubmittedEventHandler grading;

    public InstitutionPaidEventHandler(AiServiceAccess aiAccess, SubmissionSubmittedEventHandler grading) {
        this.aiAccess = aiAccess;
        this.grading = grading;
    }

    @Async("gradingExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(InstitutionPaidEvent event) {
        var waiting = aiAccess.submissionsAwaitingAi(event.institutionId());
        log.info("pago registrado: se reanuda la calificación de {} entregas institución={}", waiting.size(), event.institutionId());
        waiting.forEach(grading::gradePending);
    }
}
