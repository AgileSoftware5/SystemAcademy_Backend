package io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects;

import java.math.BigDecimal;

/** Plan único del servicio de IA. El monto es simulado: no existe una pasarela de pago real. */
public final class BillingPlan {

    public static final String NAME = "Plan Institucional (IA incluida)";
    public static final BigDecimal AMOUNT = new BigDecimal("299.00");
    public static final String CURRENCY = "PEN";

    private BillingPlan() {
    }
}
