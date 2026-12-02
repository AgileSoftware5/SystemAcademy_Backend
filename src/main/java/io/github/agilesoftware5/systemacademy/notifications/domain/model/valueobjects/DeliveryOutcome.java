package io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects;

public record DeliveryOutcome(DeliveryStatus status, String providerId, String detail) {

    public enum DeliveryStatus { SENT, SUPPRESSED, FAILED }

    public static DeliveryOutcome sent(String providerId) {
        return new DeliveryOutcome(DeliveryStatus.SENT, providerId, null);
    }

    public static DeliveryOutcome suppressed(String reason) {
        return new DeliveryOutcome(DeliveryStatus.SUPPRESSED, null, reason);
    }

    public static DeliveryOutcome failed(String reason) {
        return new DeliveryOutcome(DeliveryStatus.FAILED, null, reason);
    }

    public boolean isSent() {
        return status == DeliveryStatus.SENT;
    }
}
