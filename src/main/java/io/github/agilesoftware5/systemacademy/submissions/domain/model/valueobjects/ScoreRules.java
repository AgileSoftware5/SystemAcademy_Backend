package io.github.agilesoftware5.systemacademy.submissions.domain.model.valueobjects;

import java.util.Collection;

/**
 * Regla de acierto (decisión D-1): cada criterio vale 1 (cumple), 0,5 (cumple parcialmente) o 0 (no cumple);
 * el porcentaje es la media de los criterios, con pesos iguales, sobre el veredicto final. Aprueba con 80 % o más.
 */
public final class ScoreRules {

    public static final double PASS_THRESHOLD_PERCENT = 80.0;

    private ScoreRules() {
    }

    public static double points(CriterionVerdict verdict) {
        return switch (verdict) {
            case MEETS -> 1.0;
            case PARTIALLY_MEETS -> 0.5;
            case DOES_NOT_MEET -> 0.0;
        };
    }

    /** Porcentaje 0 a 100 con un decimal. La lista no puede estar vacía. */
    public static double percent(Collection<CriterionVerdict> verdicts) {
        if (verdicts.isEmpty()) {
            throw new IllegalArgumentException("no hay criterios para calcular el porcentaje");
        }
        double mean = verdicts.stream().mapToDouble(ScoreRules::points).average().orElse(0.0);
        return Math.round(mean * 1000.0) / 10.0;
    }

    public static boolean passes(double percent) {
        return percent >= PASS_THRESHOLD_PERCENT;
    }
}
