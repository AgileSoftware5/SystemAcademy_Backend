package io.github.agilesoftware5.systemacademy.institutions.application.internal;

/** Se lanza dentro de una transacción para deshacerla cuando un paso posterior falla (no deja cuentas a medio crear). */
public class InvalidInstitutionDataException extends IllegalArgumentException {

    public InvalidInstitutionDataException(String message) {
        super(message);
    }
}
