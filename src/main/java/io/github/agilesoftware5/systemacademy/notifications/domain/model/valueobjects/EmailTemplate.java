package io.github.agilesoftware5.systemacademy.notifications.domain.model.valueobjects;

public enum EmailTemplate {

    ACTIVATE_ACCOUNT("activate-account", "Activa tu cuenta en Criteria"),
    PASSWORD_RESET("reset-password", "Restablece tu contraseña de Criteria"),
    PASSWORD_CHANGED("password-changed", "Tu contraseña de Criteria cambió"),
    MFA_CHANGED("mfa-changed", "Cambió la seguridad de tu cuenta de Criteria"),
    INSTITUTION_PENDING_ADMIN("institution-pending-admin", "Nueva institución pendiente: {{institutionName}}"),
    INSTITUTION_VALIDATED("institution-validated", "{{institutionName}} fue validada en Criteria"),
    INSTITUTION_REJECTED("institution-rejected", "Sobre el registro de {{institutionName}} en Criteria");

    private final String resource;
    private final String subject;

    EmailTemplate(String resource, String subject) {
        this.resource = resource;
        this.subject = subject;
    }

    public String resource() {
        return resource;
    }

    public String subject() {
        return subject;
    }
}
