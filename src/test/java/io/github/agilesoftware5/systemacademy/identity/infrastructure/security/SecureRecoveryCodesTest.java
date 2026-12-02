package io.github.agilesoftware5.systemacademy.identity.infrastructure.security;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

class SecureRecoveryCodesTest {

    private final SecureRecoveryCodes codes = new SecureRecoveryCodes();

    @Test
    void generatesDistinctCodesInTheDisplayFormat() {
        var generated = codes.generate(10);

        assertThat(generated).hasSize(10).allMatch(c -> c.matches("[A-HJ-NP-Z2-9]{5}-[A-HJ-NP-Z2-9]{5}"));
        assertThat(new HashSet<>(generated)).hasSize(10);
    }

    @Test
    void doesNotUseAmbiguousCharacters() {
        for (String code : codes.generate(200)) {
            assertThat(code).doesNotContain("O", "0", "I", "1");
        }
    }

    @Test
    void normalizesCaseDashesAndSpacesBeforeHashing() {
        assertThat(codes.normalize(" abcde-fghjk ")).isEqualTo("ABCDEFGHJK");
        assertThat(codes.hash(codes.normalize("abcde-fghjk"))).isEqualTo(codes.hash(codes.normalize("ABCDE FGHJK")));
    }

    @Test
    void hashesAreSha256HexAndNeverContainTheCode() {
        String hash = codes.hash("ABCDEFGHJK");

        assertThat(hash).hasSize(64).matches("[0-9a-f]+").doesNotContain("abcdefghjk");
    }

    @Test
    void tellsRecoveryCodesApartFromSixDigitCodes() {
        assertThat(codes.looksLikeRecoveryCode("ABCDE-FGHJK")).isTrue();
        assertThat(codes.looksLikeRecoveryCode("abcdefghjk")).isTrue();
        assertThat(codes.looksLikeRecoveryCode("123456")).isFalse();
        assertThat(codes.looksLikeRecoveryCode(null)).isFalse();
        assertThat(codes.looksLikeRecoveryCode("ABCDE-FGHJO")).isFalse();
    }
}
