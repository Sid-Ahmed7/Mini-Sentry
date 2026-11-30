package com.sentry.backend;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.sentry.backend.processing.message.MessageNormalizer;

class MessageNormalizerTest {

    @Test
    void normalize_null_returnsEmpty() {
        assertThat(MessageNormalizer.normalize(null)).isEmpty();
    }

    @Test
    void normalize_lowercasesInput() {
        assertThat(MessageNormalizer.normalize("NullPointerException")).isEqualTo("nullpointerexception");
    }

    @Test
    void normalize_replacesUuid() {
        String normalized = MessageNormalizer.normalize("entity 123e4567-e89b-12d3-a456-426614174000 not found");
        assertThat(normalized).contains("<uuid>").doesNotContain("123e4567");
    }

    @Test
    void normalize_replacesLongHex() {
        String normalized = MessageNormalizer.normalize("hash deadbeef12345678 detected");
        assertThat(normalized).contains("<hex>").doesNotContain("deadbeef");
    }

    @Test
    void normalize_replacesNumbers() {
        String normalized = MessageNormalizer.normalize("failed at line 42");
        assertThat(normalized).doesNotContain("42").contains("<n>");
    }

    @Test
    void normalize_truncatesToMaxLength() {
        String longInput = "a".repeat(300);
        assertThat(MessageNormalizer.normalize(longInput)).hasSizeLessThanOrEqualTo(200);
    }

    @Test
    void normalize_trimsWhitespace() {
        assertThat(MessageNormalizer.normalize("  hello  ")).isEqualTo("hello");
    }
}
