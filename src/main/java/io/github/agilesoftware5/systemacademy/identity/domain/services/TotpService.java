package io.github.agilesoftware5.systemacademy.identity.domain.services;

import java.time.Instant;
import java.util.OptionalLong;

public interface TotpService {

    byte[] newSecret();

    String toBase32(byte[] secret);

    /** Devuelve el paso de 30 s en que coincide el código (el actual o el anterior), o vacío si no coincide con ninguno. */
    OptionalLong matchingStep(byte[] secret, String code, Instant now);

    long currentStep(Instant now);
}
