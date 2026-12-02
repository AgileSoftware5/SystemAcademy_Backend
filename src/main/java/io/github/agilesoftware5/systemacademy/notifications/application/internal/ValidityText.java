package io.github.agilesoftware5.systemacademy.notifications.application.internal;

import java.time.Duration;

/** Texto corto para "vence en ...", redondeado a la unidad más natural. */
public final class ValidityText {

    private ValidityText() {
    }

    public static String of(Duration remaining) {
        long minutes = Math.max(1, Math.round(remaining.toSeconds() / 60.0));
        if (minutes >= 24 * 60) {
            long days = Math.round(minutes / (24.0 * 60));
            return days == 1 ? "1 día" : days + " días";
        }
        if (minutes >= 60) {
            long hours = Math.round(minutes / 60.0);
            return hours == 1 ? "1 hora" : hours + " horas";
        }
        return minutes == 1 ? "1 minuto" : minutes + " minutos";
    }
}
