package io.github.agilesoftware5.systemacademy.submissions.domain.services;

/**
 * Fallo del motor de calificación. El mensaje es apto para mostrarse al docente:
 * el detalle técnico (host, stack) va en la causa y solo se registra en logs.
 * {@code retryable} indica que reintentar la misma llamada tiene sentido (límite del LLM, servicio saturado, caída breve).
 */
public class GradingEngineException extends RuntimeException {

    private final boolean retryable;

    public GradingEngineException(String message) {
        this(message, null, false);
    }

    public GradingEngineException(String message, Throwable cause) {
        this(message, cause, false);
    }

    public GradingEngineException(String message, Throwable cause, boolean retryable) {
        super(message, cause);
        this.retryable = retryable;
    }

    public boolean isRetryable() {
        return retryable;
    }
}
