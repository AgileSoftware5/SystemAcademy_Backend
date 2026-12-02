package io.github.agilesoftware5.systemacademy.identity.domain;

import io.github.agilesoftware5.systemacademy.identity.domain.services.PasswordPolicy;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PasswordPolicyTest {

    @Test
    void rejectsPasswordsShorterThanFifteenCharacters() {
        assertThat(PasswordPolicy.violation("a".repeat(14))).isPresent();
        assertThat(PasswordPolicy.violation("a".repeat(15))).isEmpty();
    }

    @Test
    void rejectsNullAndBlank() {
        assertThat(PasswordPolicy.violation(null)).isPresent();
        assertThat(PasswordPolicy.violation(" ".repeat(20))).isPresent();
    }

    @Test
    void countsCharactersNotBytesForTheMinimum() {
        assertThat(PasswordPolicy.violation("ñ".repeat(15))).isEmpty();
        assertThat(PasswordPolicy.violation("😀".repeat(15))).isEmpty();
    }

    @Test
    void rejectsWhatBcryptWouldSilentlyTruncate() {
        assertThat(PasswordPolicy.violation("a".repeat(72))).isEmpty();
        assertThat(PasswordPolicy.violation("a".repeat(73))).isPresent();
        assertThat(PasswordPolicy.violation("😀".repeat(19))).isPresent();
    }

    @Test
    void allowsPassphrasesWithSpacesAndNoCompositionRules() {
        assertThat(PasswordPolicy.violation("mi perro come pan")).isEmpty();
        assertThat(PasswordPolicy.violation("aaaaaaaaaaaaaaaa")).isEmpty();
    }
}
