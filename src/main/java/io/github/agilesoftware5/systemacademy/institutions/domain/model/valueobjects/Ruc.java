package io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects;

import java.util.Set;

/** RUC peruano: 11 dígitos que empiezan con un prefijo de contribuyente válido (10, 15, 16, 17 o 20). */
public final class Ruc {

    private static final Set<String> PREFIXES = Set.of("10", "15", "16", "17", "20");

    private Ruc() {
    }

    /** Devuelve el RUC normalizado o lanza IllegalArgumentException si no tiene el formato correcto. */
    public static String parse(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (!value.matches("\\d{11}")) {
            throw new IllegalArgumentException("el RUC debe tener 11 dígitos");
        }
        if (!PREFIXES.contains(value.substring(0, 2))) {
            throw new IllegalArgumentException("el RUC debe empezar con 10, 15, 16, 17 o 20");
        }
        return value;
    }
}
