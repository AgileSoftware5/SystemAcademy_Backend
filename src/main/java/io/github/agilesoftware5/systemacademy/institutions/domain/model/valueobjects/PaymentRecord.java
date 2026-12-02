package io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Un intento de pago (simulado) o la habilitación hecha por el administrador. Nunca contiene datos de tarjeta:
 * {@code reference} guarda un código simulado y, si fue con tarjeta, solo los últimos 4 dígitos.
 */
public record PaymentRecord(UUID id, UUID institutionId, String method, BigDecimal amount, String currency, String status,
                            String reference, Instant createdAt, UUID createdBy) {

    public static final String APPROVED = "APPROVED";
    public static final String DECLINED = "DECLINED";
    public static final String ENABLED_BY_ADMIN = "ENABLED_BY_ADMIN";

    public static PaymentRecord of(UUID institutionId, String method, String status, String reference, UUID createdBy, Instant now) {
        return new PaymentRecord(UUID.randomUUID(), institutionId, method, BillingPlan.AMOUNT, BillingPlan.CURRENCY, status, reference, now, createdBy);
    }
}
