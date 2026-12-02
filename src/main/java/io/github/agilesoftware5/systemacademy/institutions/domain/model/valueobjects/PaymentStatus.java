package io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects;

/** Estado de pago de la institución. Solo PAID habilita la IA; crear usuarios y cursos no depende del pago. */
public enum PaymentStatus {
    UNPAID,
    PAID
}
