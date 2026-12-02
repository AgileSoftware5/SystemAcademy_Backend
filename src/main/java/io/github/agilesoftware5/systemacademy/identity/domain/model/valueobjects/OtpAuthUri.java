package io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** URI de clave para apps autenticadoras (formato de Google Authenticator): otpauth://totp/Emisor:cuenta?secret=…&issuer=… */
public final class OtpAuthUri {

    private OtpAuthUri() {
    }

    public static String totp(String issuer, String account, String base32Secret) {
        if (issuer.contains(":") || account.contains(":")) {
            throw new IllegalArgumentException("ni el emisor ni la cuenta pueden contener ':'");
        }
        String label = encode(issuer) + ":" + encode(account);
        return "otpauth://totp/" + label + "?secret=" + base32Secret + "&issuer=" + encode(issuer) + "&algorithm=SHA1&digits=6&period=30";
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
