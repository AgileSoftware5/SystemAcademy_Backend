package io.github.agilesoftware5.systemacademy.identity.domain.services;

import java.util.List;

public interface RecoveryCodes {

    List<String> generate(int count);

    String normalize(String code);

    String hash(String normalizedCode);

    boolean looksLikeRecoveryCode(String input);
}
