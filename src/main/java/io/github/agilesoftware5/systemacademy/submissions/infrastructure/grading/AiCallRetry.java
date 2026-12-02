package io.github.agilesoftware5.systemacademy.submissions.infrastructure.grading;

import io.github.agilesoftware5.systemacademy.submissions.domain.services.GradingEngineException;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Supplier;

/**
 * Reintento con espera creciente ante fallos pasajeros del servicio de IA (BE-08a): límite del LLM (429), saturación,
 * 502/503 y caídas breves. Los demás errores (timeout, 4xx, respuesta inválida) no se reintentan.
 * Configurable con grading.ai.retry.* (BE-08b) y medido en el contador grading.ai.retries.
 */
public class AiCallRetry {

    /** Espera entre intentos; se sustituye en pruebas para no dormir de verdad. */
    @FunctionalInterface
    public interface Sleeper {
        void sleep(long millis) throws InterruptedException;
    }

    private static final Logger log = LoggerFactory.getLogger(AiCallRetry.class);

    private final int maxAttempts;
    private final long backoffMillis;
    private final Sleeper sleeper;
    private final MeterRegistry meters;

    public AiCallRetry(int maxAttempts, long backoffMillis, Sleeper sleeper, MeterRegistry meters) {
        this.maxAttempts = Math.max(1, maxAttempts);
        this.backoffMillis = Math.max(0, backoffMillis);
        this.sleeper = sleeper;
        this.meters = meters;
    }

    public <T> T call(String operation, Supplier<T> action) {
        long wait = backoffMillis;
        for (int attempt = 1; ; attempt++) {
            try {
                return action.get();
            } catch (GradingEngineException e) {
                if (!e.isRetryable() || attempt >= maxAttempts) {
                    throw e;
                }
                log.warn("{} falló (intento {}/{}): {}; se reintenta en {} ms", operation, attempt, maxAttempts,
                        e.getMessage(), wait);
                if (meters != null) {
                    meters.counter("grading.ai.retries", "operation", operation).increment();
                }
                try {
                    sleeper.sleep(wait);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
                wait = wait * 2;
            }
        }
    }
}
