package io.github.agilesoftware5.systemacademy.institutions.domain.model.aggregates;

import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.InstitutionStatus;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.PaymentStatus;
import io.github.agilesoftware5.systemacademy.institutions.domain.model.valueobjects.Ruc;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Institución que usa la plataforma. Se registra por su responsable y queda PENDING hasta que el SUPERADMIN
 * la valida (coordinación externa) registrando su RUC. Solo una institución VALIDATED puede operar.
 */
public class Institution {

    private static final Set<String> KINDS = Set.of("COLEGIO", "INSTITUTO", "UNIVERSIDAD", "ACADEMIA", "OTRO");

    private final UUID id;
    private final String name;
    private final String kind;
    private final String address;
    private final String phone;
    private final String contactEmail;
    private final UUID ownerUserId;
    private InstitutionStatus status;
    private String ruc;
    private String rejectionReason;
    private final Instant createdAt;
    private Instant validatedAt;
    private UUID validatedBy;
    private PaymentStatus paymentStatus;
    private Instant paidAt;

    private Institution(UUID id, String name, String kind, String address, String phone, String contactEmail, UUID ownerUserId,
                        InstitutionStatus status, String ruc, String rejectionReason, Instant createdAt,
                        Instant validatedAt, UUID validatedBy, PaymentStatus paymentStatus, Instant paidAt) {
        this.id = id;
        this.name = name;
        this.kind = kind;
        this.address = address;
        this.phone = phone;
        this.contactEmail = contactEmail;
        this.ownerUserId = ownerUserId;
        this.status = status;
        this.ruc = ruc;
        this.rejectionReason = rejectionReason;
        this.createdAt = createdAt;
        this.validatedAt = validatedAt;
        this.validatedBy = validatedBy;
        this.paymentStatus = paymentStatus;
        this.paidAt = paidAt;
    }

    public static Institution register(String name, String kind, String address, String phone, String contactEmail, UUID ownerUserId) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("el nombre de la institución no puede estar vacío");
        }
        String normalizedKind = kind == null || kind.isBlank() ? "OTRO" : kind.trim().toUpperCase();
        if (!KINDS.contains(normalizedKind)) {
            throw new IllegalArgumentException("el tipo de institución debe ser COLEGIO, INSTITUTO, UNIVERSIDAD, ACADEMIA u OTRO");
        }
        Objects.requireNonNull(ownerUserId, "ownerUserId no puede ser null");
        return new Institution(UUID.randomUUID(), name.trim(), normalizedKind, blankToNull(address), blankToNull(phone),
                blankToNull(contactEmail), ownerUserId, InstitutionStatus.PENDING, null, null, Instant.now(), null, null, PaymentStatus.UNPAID, null);
    }

    public static Institution fromPersistence(UUID id, String name, String kind, String address, String phone, String contactEmail,
                                              UUID ownerUserId, InstitutionStatus status, String ruc, String rejectionReason,
                                              Instant createdAt, Instant validatedAt, UUID validatedBy) {
        return fromPersistence(id, name, kind, address, phone, contactEmail, ownerUserId, status, ruc, rejectionReason,
                createdAt, validatedAt, validatedBy, PaymentStatus.UNPAID, null);
    }

    public static Institution fromPersistence(UUID id, String name, String kind, String address, String phone, String contactEmail,
                                              UUID ownerUserId, InstitutionStatus status, String ruc, String rejectionReason,
                                              Instant createdAt, Instant validatedAt, UUID validatedBy,
                                              PaymentStatus paymentStatus, Instant paidAt) {
        return new Institution(id, name, kind, address, phone, contactEmail, ownerUserId, status, ruc, rejectionReason,
                createdAt, validatedAt, validatedBy, paymentStatus == null ? PaymentStatus.UNPAID : paymentStatus, paidAt);
    }

    /** El SUPERADMIN confirma la institución (coordinación externa) y registra su RUC. */
    public void validate(String rawRuc, UUID adminId, Instant now) {
        if (status == InstitutionStatus.VALIDATED) {
            throw new IllegalStateException("la institución ya fue validada");
        }
        this.ruc = Ruc.parse(rawRuc);
        this.status = InstitutionStatus.VALIDATED;
        this.rejectionReason = null;
        this.validatedAt = now;
        this.validatedBy = adminId;
    }

    public void reject(String reason, UUID adminId, Instant now) {
        if (status == InstitutionStatus.VALIDATED) {
            throw new IllegalStateException("una institución validada no se puede rechazar");
        }
        this.status = InstitutionStatus.REJECTED;
        this.rejectionReason = blankToNull(reason);
        this.validatedAt = now;
        this.validatedBy = adminId;
    }

    public boolean isValidated() {
        return status == InstitutionStatus.VALIDATED;
    }

    /**
     * Pasa la institución a PAGADO (pago simulado aprobado o habilitación del administrador). Solo una institución
     * validada puede pagar, y no se paga dos veces. El pago habilita la IA; no condiciona crear usuarios ni cursos.
     */
    public void markPaid(Instant now) {
        if (!isValidated()) {
            throw new IllegalStateException("solo una institución validada puede pagar el servicio");
        }
        if (paymentStatus == PaymentStatus.PAID) {
            throw new IllegalStateException("la institución ya tiene el servicio pagado");
        }
        this.paymentStatus = PaymentStatus.PAID;
        this.paidAt = now;
    }

    public boolean isPaid() {
        return paymentStatus == PaymentStatus.PAID;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getKind() { return kind; }
    public String getAddress() { return address; }
    public String getPhone() { return phone; }
    public String getContactEmail() { return contactEmail; }
    public UUID getOwnerUserId() { return ownerUserId; }
    public InstitutionStatus getStatus() { return status; }
    public String getRuc() { return ruc; }
    public String getRejectionReason() { return rejectionReason; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getValidatedAt() { return validatedAt; }
    public UUID getValidatedBy() { return validatedBy; }
    public PaymentStatus getPaymentStatus() { return paymentStatus; }
    public Instant getPaidAt() { return paidAt; }
}
