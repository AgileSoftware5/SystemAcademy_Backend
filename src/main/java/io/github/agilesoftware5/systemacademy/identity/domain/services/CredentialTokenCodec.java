package io.github.agilesoftware5.systemacademy.identity.domain.services;

public interface CredentialTokenCodec {

    String newRawToken();

    String hash(String rawToken);
}
