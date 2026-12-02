package io.github.agilesoftware5.systemacademy.shared.infrastructure;

import io.github.agilesoftware5.systemacademy.shared.infrastructure.ratelimit.InMemoryRateLimiter;
import io.github.agilesoftware5.systemacademy.identity.support.MutableClock;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryRateLimiterTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-02T15:00:00Z"));
    private final InMemoryRateLimiter limiter = new InMemoryRateLimiter(clock);
    private static final Duration WINDOW = Duration.ofMinutes(10);

    @Test
    void allowsUpToTheLimitAndThenBlocks() {
        for (int i = 0; i < 3; i++) {
            assertThat(limiter.tryAcquire("k", 3, WINDOW)).isTrue();
        }

        assertThat(limiter.tryAcquire("k", 3, WINDOW)).isFalse();
    }

    @Test
    void keysAreIndependent() {
        limiter.tryAcquire("a", 1, WINDOW);

        assertThat(limiter.tryAcquire("a", 1, WINDOW)).isFalse();
        assertThat(limiter.tryAcquire("b", 1, WINDOW)).isTrue();
    }

    @Test
    void theWindowResetsAfterItExpires() {
        limiter.tryAcquire("k", 1, WINDOW);
        assertThat(limiter.tryAcquire("k", 1, WINDOW)).isFalse();

        clock.advance(WINDOW.plusSeconds(1));

        assertThat(limiter.tryAcquire("k", 1, WINDOW)).isTrue();
    }

    @Test
    void blockedAttemptsDoNotExtendTheWindow() {
        limiter.tryAcquire("k", 1, WINDOW);
        clock.advance(Duration.ofMinutes(9));
        assertThat(limiter.tryAcquire("k", 1, WINDOW)).isFalse();
        clock.advance(Duration.ofMinutes(2));

        assertThat(limiter.tryAcquire("k", 1, WINDOW)).isTrue();
    }

    @Test
    void neverLetsMoreThanTheLimitThroughUnderConcurrency() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(16);
        AtomicInteger allowed = new AtomicInteger();
        var futures = new ArrayList<Future<?>>();
        for (int i = 0; i < 200; i++) {
            futures.add(pool.submit(() -> {
                if (limiter.tryAcquire("shared", 7, WINDOW)) {
                    allowed.incrementAndGet();
                }
            }));
        }
        for (var future : futures) {
            future.get();
        }
        pool.shutdown();

        assertThat(allowed.get()).isEqualTo(7);
    }

    @Test
    void isLimitedChecksWithoutCountingAnAttempt() {
        limiter.tryAcquire("k", 2, WINDOW);
        assertThat(limiter.isLimited("k", 2, WINDOW)).isFalse();
        assertThat(limiter.isLimited("k", 2, WINDOW)).isFalse();

        limiter.tryAcquire("k", 2, WINDOW);

        assertThat(limiter.isLimited("k", 2, WINDOW)).isTrue();
        assertThat(limiter.isLimited("otra", 2, WINDOW)).isFalse();
    }

    @Test
    void theLimitLiftsWhenTheWindowExpiresAndOnReset() {
        limiter.tryAcquire("k", 1, WINDOW);
        assertThat(limiter.isLimited("k", 1, WINDOW)).isTrue();

        limiter.reset("k");
        assertThat(limiter.isLimited("k", 1, WINDOW)).isFalse();

        limiter.tryAcquire("k", 1, WINDOW);
        clock.advance(WINDOW.plusSeconds(1));
        assertThat(limiter.isLimited("k", 1, WINDOW)).isFalse();
    }
}
