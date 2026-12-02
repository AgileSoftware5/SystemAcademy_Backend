package io.github.agilesoftware5.systemacademy.shared.domain;

/** Código de error de negocio, mapeado a HTTP en un único lugar (ver {@code GlobalExceptionHandler}). */
public enum ApplicationErrorCode {
    VALIDATION_ERROR,
    UNAUTHORIZED,
    NOT_FOUND,
    FORBIDDEN,
    BUSINESS_RULE_VIOLATION,
    CONFLICT,
    /** El servicio existe pero el pago de la institución no está al día (HTTP 402). */
    PAYMENT_REQUIRED,
    /** Demasiados intentos desde el mismo origen o para la misma cuenta (HTTP 429). */
    TOO_MANY_REQUESTS,
    UNEXPECTED
}
