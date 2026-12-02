package io.github.agilesoftware5.systemacademy.identity.infrastructure.security;

import io.github.agilesoftware5.systemacademy.identity.domain.services.RecoveryCodes;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/** Códigos de un solo uso: 10 caracteres sin letras ambiguas, mostrados como XXXXX-XXXXX y guardados solo como hash. */
@Component
public class SecureRecoveryCodes implements RecoveryCodes {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int LENGTH = 10;

    private final SecureRandom random = new SecureRandom();

    @Override
    public List<String> generate(int count) {
        var codes = new ArrayList<String>(count);
        while (codes.size() < count) {
            var raw = new StringBuilder(LENGTH);
            for (int i = 0; i < LENGTH; i++) {
                raw.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            }
            String code = raw.substring(0, 5) + "-" + raw.substring(5);
            if (!codes.contains(code)) {
                codes.add(code);
            }
        }
        return codes;
    }

    @Override
    public String normalize(String code) {
        return code == null ? "" : code.replace("-", "").replace(" ", "").toUpperCase(Locale.ROOT);
    }

    @Override
    public boolean looksLikeRecoveryCode(String input) {
        return normalize(input).matches("[" + ALPHABET + "]{" + LENGTH + "}");
    }

    @Override
    public String hash(String normalizedCode) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(normalizedCode.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no disponible", ex);
        }
    }
}
