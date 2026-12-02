package io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects;

import java.time.Instant;

/** Lo que hace falta saber de una cuenta para aceptar o rechazar una sesión ya emitida. */
public record SessionState(boolean active, Instant passwordChangedAt) {

    /** Una sesión emitida antes del último cambio de contraseña deja de valer. El JWT guarda segundos, por eso se trunca. */
    public boolean accepts(Instant tokenIssuedAt) {
        if (!active) {
            return false;
        }
        return passwordChangedAt == null || !tokenIssuedAt.isBefore(passwordChangedAt.truncatedTo(java.time.temporal.ChronoUnit.SECONDS));
    }
}
