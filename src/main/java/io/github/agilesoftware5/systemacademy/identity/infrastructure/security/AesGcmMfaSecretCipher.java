package io.github.agilesoftware5.systemacademy.identity.infrastructure.security;

import io.github.agilesoftware5.systemacademy.identity.domain.services.MfaSecretCipher;
import io.github.agilesoftware5.systemacademy.identity.infrastructure.config.MfaProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** AES-256-GCM con IV aleatorio por registro y el id de la cuenta como dato asociado: un secreto copiado a otra cuenta no descifra. */
@Component
@EnableConfigurationProperties(MfaProperties.class)
public class AesGcmMfaSecretCipher implements MfaSecretCipher {

    private static final String VERSION = "v1";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public AesGcmMfaSecretCipher(MfaProperties properties) {
        this.key = new SecretKeySpec(properties.keyBytes(), "AES");
    }

    @Override
    public String encrypt(byte[] secret, UUID userId) {
        try {
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            cipher.updateAAD(aad(userId));
            byte[] encrypted = cipher.doFinal(secret);
            var encoder = Base64.getEncoder();
            return VERSION + ":" + encoder.encodeToString(iv) + ":" + encoder.encodeToString(encrypted);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("no se pudo cifrar el secreto", ex);
        }
    }

    @Override
    public byte[] decrypt(String stored, UUID userId) {
        String[] parts = stored.split(":");
        if (parts.length != 3 || !VERSION.equals(parts[0])) {
            throw new IllegalStateException("formato de secreto desconocido");
        }
        try {
            var decoder = Base64.getDecoder();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, decoder.decode(parts[1])));
            cipher.updateAAD(aad(userId));
            return cipher.doFinal(decoder.decode(parts[2]));
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new IllegalStateException("no se pudo descifrar el secreto", ex);
        }
    }

    private static byte[] aad(UUID userId) {
        return ByteBuffer.allocate(16).putLong(userId.getMostSignificantBits()).putLong(userId.getLeastSignificantBits()).array();
    }
}
