package com.sentry.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

import com.sentry.backend.security.rateLimiter.RateLimiter;

class RateLimiterTest {

    @Test
    void tryAcquire_withinBurst_allowsRequests() {
        AtomicLong nanos = new AtomicLong(0);
        RateLimiter limiter = new RateLimiter(10.0, 5, 1000, nanos::get);

        limiter.tryAcquire("key");

        nanos.set(2_000_000_000L);

        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryAcquire("key")).as("request %d should succeed", i + 1).isTrue();
        }
    }

    @Test
    void tryAcquire_burstExhausted_deniesRequest() {
        AtomicLong nanos = new AtomicLong(0);
        RateLimiter limiter = new RateLimiter(10.0, 5, 1000, nanos::get);
        limiter.tryAcquire("key");

        nanos.set(2_000_000_000L);
        for (int i = 0; i < 5; i++) limiter.tryAcquire("key");

        assertThat(limiter.tryAcquire("key")).isFalse();
    }

    @Test
    void tryAcquire_afterRefill_allowsAgain() {
        AtomicLong nanos = new AtomicLong(0);
        RateLimiter limiter = new RateLimiter(10.0, 5, 1000, nanos::get);
        limiter.tryAcquire("key");

        nanos.set(2_000_000_000L);
        for (int i = 0; i < 5; i++) limiter.tryAcquire("key");
        assertThat(limiter.tryAcquire("key")).isFalse();

        nanos.addAndGet(1_000_000_000L);
        assertThat(limiter.tryAcquire("key")).isTrue();
    }

    @Test
    void tryAcquire_differentKeys_areIndependent() {
        AtomicLong nanos = new AtomicLong(0);
        RateLimiter limiter = new RateLimiter(10.0, 2, 1000, nanos::get);
        limiter.tryAcquire("ip1");
        limiter.tryAcquire("ip2");

        nanos.set(2_000_000_000L);

        limiter.tryAcquire("ip1");
        limiter.tryAcquire("ip1");
        assertThat(limiter.tryAcquire("ip1")).isFalse();

        assertThat(limiter.tryAcquire("ip2")).isTrue();
    }

    @Test
    void tryAcquire_burstCapRespected() {
        AtomicLong nanos = new AtomicLong(0);
        RateLimiter limiter = new RateLimiter(100.0, 3, 1000, nanos::get);
        limiter.tryAcquire("key");

        nanos.set(10_000_000_000L);
        assertThat(limiter.tryAcquire("key")).isTrue();
        assertThat(limiter.tryAcquire("key")).isTrue();
        assertThat(limiter.tryAcquire("key")).isTrue();
        assertThat(limiter.tryAcquire("key")).isFalse();
    }
}
