package io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects;

/** PENDING: registrada y a la espera de que el SUPERADMIN la valide; VALIDATED: ya puede operar; REJECTED: no validada. */
public enum InstitutionStatus {
    PENDING,
    VALIDATED,
    REJECTED
}
