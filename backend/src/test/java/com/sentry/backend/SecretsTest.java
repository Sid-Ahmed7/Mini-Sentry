package com.sentry.backend;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.sentry.backend.security.Secrets;

class SecretsTest {

    @Test
    void randomHex_returnsCorrectLength() {
        String hex = Secrets.randomHex(16);
        assertThat(hex).hasSize(32).matches("[0-9a-f]+");
    }

    @Test
    void randomHex_isDifferentEachCall() {
        assertThat(Secrets.randomHex(16)).isNotEqualTo(Secrets.randomHex(16));
    }

    @Test
    void sha256Hex_isConsistentForSameInput() {
        assertThat(Secrets.sha256Hex("hello")).isEqualTo(Secrets.sha256Hex("hello"));
    }

    @Test
    void sha256Hex_returns64HexChars() {
        assertThat(Secrets.sha256Hex("test")).hasSize(64).matches("[0-9a-f]+");
    }

    @Test
    void sha256Hex_differentInputs_differentHashes() {
        assertThat(Secrets.sha256Hex("a")).isNotEqualTo(Secrets.sha256Hex("b"));
    }

    @Test
    void constantTimeEquals_sameStrings_returnsTrue() {
        assertThat(Secrets.constantTimeEquals("abc123", "abc123")).isTrue();
    }

    @Test
    void constantTimeEquals_differentStrings_returnsFalse() {
        assertThat(Secrets.constantTimeEquals("abc", "xyz")).isFalse();
    }

    @Test
    void constantTimeEquals_nullFirst_returnsFalse() {
        assertThat(Secrets.constantTimeEquals(null, "abc")).isFalse();
    }

    @Test
    void constantTimeEquals_nullSecond_returnsFalse() {
        assertThat(Secrets.constantTimeEquals("abc", null)).isFalse();
    }
}
