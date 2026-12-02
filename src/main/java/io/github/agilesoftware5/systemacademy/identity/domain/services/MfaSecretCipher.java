package io.github.agilesoftware5.systemacademy.identity.domain.services;

import java.util.UUID;

/** Cifra el secreto TOTP para guardarlo. A diferencia de una contraseña hay que poder recuperarlo, por eso se cifra y no se hashea. */
public interface MfaSecretCipher {

    String encrypt(byte[] secret, UUID userId);

    byte[] decrypt(String stored, UUID userId);
}
