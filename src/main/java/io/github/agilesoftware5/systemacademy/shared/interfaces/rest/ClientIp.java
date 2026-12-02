package io.github.agilesoftware5.systemacademy.shared.interfaces.rest;

import jakarta.servlet.http.HttpServletRequest;

public final class ClientIp {

    private ClientIp() {
    }

    /** Detrás del ingress de Azure la última entrada de X-Forwarded-For la agrega el proxy; la primera la puede inventar el cliente. */
    public static String of(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String[] parts = forwarded.split(",");
            return parts[parts.length - 1].trim();
        }
        return request.getRemoteAddr();
    }
}
