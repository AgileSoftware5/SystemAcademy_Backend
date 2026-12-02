package io.github.agilesoftware5.systemacademy.identity.infrastructure.security;

import io.github.agilesoftware5.systemacademy.identity.infrastructure.config.MfaProperties;
import org.junit.jupiter.api.Test;

import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AesGcmMfaSecretCipherTest {

    private static final String KEY = "bG9jYWwtb25seS1tZmEta2V5LTMyLWJ5dGVzLXh4eHg=";
    private final AesGcmMfaSecretCipher cipher = new AesGcmMfaSecretCipher(new MfaProperties(KEY, "Criteria", 5));
    private final UUID user = UUID.randomUUID();
    private final byte[] secret = "12345678901234567890".getBytes();

    @Test
    void roundTripsASecret() {
        assertThat(cipher.decrypt(cipher.encrypt(secret, user), user)).isEqualTo(secret);
    }

    @Test
    void neverStoresThePlainSecretAndUsesANewIvEachTime() {
        String first = cipher.encrypt(secret, user);
        String second = cipher.encrypt(secret, user);

        assertThat(first).startsWith("v1:").doesNotContain("12345678901234567890");
        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void aSecretCopiedToAnotherAccountDoesNotDecrypt() {
        String stored = cipher.encrypt(secret, user);

        assertThatThrownBy(() -> cipher.decrypt(stored, UUID.randomUUID())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aTamperedValueIsRejected() {
        String[] parts = cipher.encrypt(secret, user).split(":");
        byte[] bytes = Base64.getDecoder().decode(parts[2]);
        bytes[0] ^= 1;
        String tampered = parts[0] + ":" + parts[1] + ":" + Base64.getEncoder().encodeToString(bytes);

        assertThatThrownBy(() -> cipher.decrypt(tampered, user)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aDifferentKeyCannotDecrypt() {
        String other = Base64.getEncoder().encodeToString(new byte[32]);
        var otherCipher = new AesGcmMfaSecretCipher(new MfaProperties(other, "Criteria", 5));

        assertThatThrownBy(() -> otherCipher.decrypt(cipher.encrypt(secret, user), user)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void anUnknownFormatIsRejected() {
        assertThatThrownBy(() -> cipher.decrypt("v9:aaaa:bbbb", user)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> cipher.decrypt("basura", user)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void theEncryptionKeyIsValidatedAtStartup() {
        assertThatThrownBy(() -> new MfaProperties(null, "Criteria", 5)).isInstanceOf(IllegalStateException.class).hasMessageContaining("MFA_ENCRYPTION_KEY");
        assertThatThrownBy(() -> new MfaProperties(" ", "Criteria", 5)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new MfaProperties("no-es-base64!!", "Criteria", 5)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new MfaProperties(Base64.getEncoder().encodeToString(new byte[16]), "Criteria", 5)).isInstanceOf(IllegalStateException.class).hasMessageContaining("32 bytes");
    }
}
