package io.github.agilesoftware5.systemacademy.shared.application.ratelimit;

import java.time.Duration;

public interface RateLimiter {

    /** Cuenta un intento para la clave. Devuelve false si ya se alcanzó el límite dentro de la ventana. */
    boolean tryAcquire(String key, int limit, Duration window);

    /** Consulta si la clave ya alcanzó el límite, sin contar un intento. Sirve para limitar solo los fallos. */
    boolean isLimited(String key, int limit, Duration window);

    /** Borra el contador de la clave, por ejemplo tras un acierto. */
    void reset(String key);
}
