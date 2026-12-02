package io.github.agilesoftware5.systemacademy.identity.domain;

import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.OtpAuthUri;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OtpAuthUriTest {

    @Test
    void buildsTheGoogleAuthenticatorKeyUri() {
        String uri = OtpAuthUri.totp("Criteria", "ana@colegio.edu", "JBSWY3DPEHPK3PXP");

        assertThat(uri).isEqualTo("otpauth://totp/Criteria:ana%40colegio.edu?secret=JBSWY3DPEHPK3PXP&issuer=Criteria&algorithm=SHA1&digits=6&period=30");
    }

    @Test
    void encodesSpacesAsPercentTwentyAndSpecialCharacters() {
        String uri = OtpAuthUri.totp("Colegio San Martín", "ana+1@colegio.edu", "AAAA");

        assertThat(uri).contains("Colegio%20San%20Mart%C3%ADn:ana%2B1%40colegio.edu").contains("issuer=Colegio%20San%20Mart%C3%ADn").doesNotContain("+");
    }

    @Test
    void rejectsColonsInIssuerOrAccount() {
        assertThatThrownBy(() -> OtpAuthUri.totp("Cri:teria", "a@b.co", "AAAA")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> OtpAuthUri.totp("Criteria", "a:b@b.co", "AAAA")).isInstanceOf(IllegalArgumentException.class);
    }
}
