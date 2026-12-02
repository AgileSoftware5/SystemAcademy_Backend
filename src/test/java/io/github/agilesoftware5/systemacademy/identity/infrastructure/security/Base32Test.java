package io.github.agilesoftware5.systemacademy.identity.infrastructure.security;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/** Vectores de prueba de RFC 4648 §10, sin relleno. */
class Base32Test {

    private static String encode(String text) {
        return Base32.encode(text.getBytes(StandardCharsets.US_ASCII));
    }

    @Test
    void matchesTheRfc4648TestVectors() {
        assertThat(encode("")).isEmpty();
        assertThat(encode("f")).isEqualTo("MY");
        assertThat(encode("fo")).isEqualTo("MZXQ");
        assertThat(encode("foo")).isEqualTo("MZXW6");
        assertThat(encode("foob")).isEqualTo("MZXW6YQ");
        assertThat(encode("fooba")).isEqualTo("MZXW6YTB");
        assertThat(encode("foobar")).isEqualTo("MZXW6YTBOI");
    }

    @Test
    void aTwentyByteSecretEncodesToThirtyTwoCharactersWithoutPadding() {
        assertThat(Base32.encode(new byte[20])).hasSize(32).doesNotContain("=").matches("[A-Z2-7]+");
    }
}
