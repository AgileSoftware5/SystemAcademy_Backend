package io.github.agilesoftware5.systemacademy.courses.domain.model.valueobjects;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;

/** Materias habilitadas para las evaluaciones por institución. */
public enum Subject {
    HISTORIA_DEL_PERU("Historia del Perú"),
    HISTORIA_UNIVERSAL("Historia Universal"),
    FILOSOFIA("Filosofía"),
    PSICOLOGIA("Psicología");

    private final String label;

    Subject(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Acepta el nombre del enum o la etiqueta, sin importar mayúsculas ni tildes. */
    public static Optional<Subject> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String wanted = normalize(raw);
        for (Subject subject : values()) {
            if (normalize(subject.name()).equals(wanted) || normalize(subject.label).equals(wanted)) {
                return Optional.of(subject);
            }
        }
        return Optional.empty();
    }

    private static String normalize(String text) {
        String base = Normalizer.normalize(text.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return base.toUpperCase(Locale.ROOT).replace('_', ' ').replaceAll("\\s+", " ");
    }
}
