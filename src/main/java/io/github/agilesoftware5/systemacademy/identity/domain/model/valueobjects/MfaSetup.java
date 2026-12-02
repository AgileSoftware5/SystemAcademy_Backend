package io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects;

/** Lo que se muestra una sola vez al activar: el secreto para escribirlo a mano y la URI que se convierte en QR. */
public record MfaSetup(String secret, String otpauthUri) {

    @Override
    public String toString() {
        return "MfaSetup[...]";
    }
}
