package io.github.agilesoftware5.systemacademy.shared.infrastructure.ratelimit;

import io.github.agilesoftware5.systemacademy.shared.application.ratelimit.RateLimiter;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ventana fija en memoria. Sirve mientras haya una sola réplica de la API; con varias cada una llevaría su propia cuenta,
 * y el límite pasaría a una tienda compartida.
 */
@Component
public class InMemoryRateLimiter implements RateLimiter {

    private static final int SWEEP_THRESHOLD = 10_000;

    private record Window(Instant start, int count) {
    }

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    public InMemoryRateLimiter(Clock clock) {
        this.clock = clock;
    }

    @Override
    public boolean isLimited(String key, int limit, Duration window) {
        Window current = windows.get(key);
        return current != null && clock.instant().isBefore(current.start().plus(window)) && current.count() >= limit;
    }

    @Override
    public void reset(String key) {
        windows.remove(key);
    }

    @Override
    public boolean tryAcquire(String key, int limit, Duration window) {
        Instant now = clock.instant();
        if (windows.size() > SWEEP_THRESHOLD) {
            windows.values().removeIf(w -> w.start().plus(window).isBefore(now));
        }
        boolean[] allowed = {false};
        windows.compute(key, (k, current) -> {
            if (current == null || !now.isBefore(current.start().plus(window))) {
                allowed[0] = true;
                return new Window(now, 1);
            }
            if (current.count() >= limit) {
                return current;
            }
            allowed[0] = true;
            return new Window(current.start(), current.count() + 1);
        });
        return allowed[0];
    }
}
