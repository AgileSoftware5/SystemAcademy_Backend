package io.github.agilesoftware5.systemacademy.submissions.application.internal.eventhandlers;

import io.github.agilesoftware5.systemacademy.submissions.application.internal.grading.AnswerGrader;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.entities.Answer;
import io.github.agilesoftware5.systemacademy.submissions.domain.model.events.SubmissionSubmittedEvent;
import io.github.agilesoftware5.systemacademy.submissions.domain.repositories.SubmissionRepository;
import io.github.agilesoftware5.systemacademy.submissions.domain.services.AiServiceAccess;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Califica automáticamente cada respuesta al entregar, fuera del request del alumno.
 * Si una respuesta falla queda FAILED y el docente la reintenta a mano; las demás siguen.
 */
@Component
@ConditionalOnProperty(name = "grading.auto-on-submit", havingValue = "true", matchIfMissing = true)
public class SubmissionSubmittedEventHandler {

    private static final Logger log = LoggerFactory.getLogger(SubmissionSubmittedEventHandler.class);

    private final SubmissionRepository submissionRepository;
    private final AnswerGrader answerGrader;
    private final AiServiceAccess aiAccess;

    public SubmissionSubmittedEventHandler(SubmissionRepository submissionRepository, AnswerGrader answerGrader, AiServiceAccess aiAccess) {
        this.submissionRepository = submissionRepository;
        this.answerGrader = answerGrader;
        this.aiAccess = aiAccess;
    }

    /**
     * AFTER_COMMIT: el evento se publica dentro de la transacción que guarda la entrega como SUBMITTED. Sin esperar al
     * commit, este hilo podía leer la entrega todavía en IN_PROGRESS y, al guardar la primera calificación, devolverla a
     * IN_PROGRESS (el alumno veía su examen como no enviado). Se vio en la regresión del 29 de nov (fase 2 a 4).
     * fallbackExecution: si alguien guarda sin transacción, el evento se atiende igual.
     */
    @Async("gradingExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void on(SubmissionSubmittedEvent event) {
        if (!aiAccess.isEnabledForAssessment(event.assessmentId())) {
            // Institución sin pago: la entrega queda guardada y en espera; se califica sola cuando la institución pague.
            log.info("calificación en espera: la institución no pagó submissionId={}", event.submissionId());
            return;
        }
        gradePending(event.submissionId());
    }

    /** Califica las respuestas pendientes o fallidas de una entrega (también la reanudación tras el pago). */
    public void gradePending(UUID submissionId) {
        var submission = submissionRepository.findById(submissionId).orElse(null);
        if (submission == null) {
            log.warn("calificación automática omitida: entrega no encontrada submissionId={}", submissionId);
            return;
        }

        var pending = submission.getAnswers().stream()
                .filter(answer -> answer.getGradingStatus().canStartGrading())
                .map(Answer::getId)
                .toList();

        log.info("calificación automática iniciada submissionId={} respuestas={}", submission.getId(), pending.size());

        long failed = 0;
        for (UUID answerId : pending) {
            // Se recarga por respuesta: tras un fallo al guardar, la copia en memoria queda obsoleta.
            var current = submissionRepository.findById(submission.getId()).orElse(null);
            if (current == null || answerGrader.grade(current, answerId).isFailure()) {
                failed++;
            }
        }

        log.info("calificación automática terminada submissionId={} ok={} fallidas={}",
                submission.getId(), pending.size() - failed, failed);
    }
}
