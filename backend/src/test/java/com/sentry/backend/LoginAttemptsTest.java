package com.sentry.backend;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.sentry.backend.security.LoginAttempts;

class LoginAttemptsTest {

    @Test
    void isLocked_unknownKey_returnsFalse() {
        LoginAttempts attempts = new LoginAttempts(3, 60_000);
        assertThat(attempts.isLocked("unknown")).isFalse();
    }

    @Test
    void recordFailure_belowThreshold_notLocked() {
        long[] time = {0L};
        LoginAttempts attempts = new LoginAttempts(3, 60_000, () -> time[0]);
        attempts.recordFailure("user");
        attempts.recordFailure("user");
        assertThat(attempts.isLocked("user")).isFalse();
    }

    @Test
    void recordFailure_atThreshold_isLocked() {
        long[] time = {0L};
        LoginAttempts attempts = new LoginAttempts(3, 60_000, () -> time[0]);
        attempts.recordFailure("user");
        attempts.recordFailure("user");
        attempts.recordFailure("user");
        assertThat(attempts.isLocked("user")).isTrue();
    }

    @Test
    void isLocked_afterWindowExpires_returnsFalse() {
        long[] time = {0L};
        LoginAttempts attempts = new LoginAttempts(3, 60_000, () -> time[0]);
        attempts.recordFailure("user");
        attempts.recordFailure("user");
        attempts.recordFailure("user");
        assertThat(attempts.isLocked("user")).isTrue();

        time[0] = 61_000L;
        assertThat(attempts.isLocked("user")).isFalse();
    }

    @Test
    void reset_afterLock_unlocksUser() {
        long[] time = {0L};
        LoginAttempts attempts = new LoginAttempts(3, 60_000, () -> time[0]);
        attempts.recordFailure("user");
        attempts.recordFailure("user");
        attempts.recordFailure("user");
        assertThat(attempts.isLocked("user")).isTrue();

        attempts.reset("user");
        assertThat(attempts.isLocked("user")).isFalse();
    }

    @Test
    void recordFailure_differentKeys_areIndependent() {
        long[] time = {0L};
        LoginAttempts attempts = new LoginAttempts(3, 60_000, () -> time[0]);
        attempts.recordFailure("alice");
        attempts.recordFailure("alice");
        attempts.recordFailure("alice");
        assertThat(attempts.isLocked("alice")).isTrue();
        assertThat(attempts.isLocked("bob")).isFalse();
    }

    @Test
    void recordFailure_mixedTimestamps_onlyCountsRecentOnes() {
        long[] time = {0L};
        LoginAttempts attempts = new LoginAttempts(3, 60_000, () -> time[0]);
        attempts.recordFailure("user");
        attempts.recordFailure("user");

        time[0] = 61_000L;
        attempts.recordFailure("user");

        assertThat(attempts.isLocked("user")).isFalse();
    }
}
