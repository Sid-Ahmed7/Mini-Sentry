package com.sentry.backend.processing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.context.MessageSource;

import com.sentry.backend.processing.sourceMap.OriginalPosition;

class SourceMapDecoderTest {

    private MessageSource ms() {
        MessageSource ms = mock(MessageSource.class);
        when(ms.getMessage(any(String.class), any(), any())).thenReturn("error");
        return ms;
    }

    @Test
    void decodeVlq_A_returnsZero() {
        SourceMapDecoder d = new SourceMapDecoder(ms(), "AAAA", List.of("src.js"), List.of());
        assertThat(d.decodeVlq("A")).containsExactly(0);
    }

    @Test
    void decodeVlq_C_returnsPositiveOne() {
        SourceMapDecoder d = new SourceMapDecoder(ms(), "AAAA", List.of("src.js"), List.of());
        assertThat(d.decodeVlq("C")).containsExactly(1);
    }

    @Test
    void decodeVlq_D_returnsNegativeOne() {
        SourceMapDecoder d = new SourceMapDecoder(ms(), "AAAA", List.of("src.js"), List.of());
        assertThat(d.decodeVlq("D")).containsExactly(-1);
    }

    @Test
    void decodeVlq_AAAA_returnsFourZeros() {
        SourceMapDecoder d = new SourceMapDecoder(ms(), "AAAA", List.of("src.js"), List.of());
        assertThat(d.decodeVlq("AAAA")).containsExactly(0, 0, 0, 0);
    }

    @Test
    void decodeVlq_invalidChar_throwsIllegalArgument() {
        SourceMapDecoder d = new SourceMapDecoder(ms(), "AAAA", List.of("src.js"), List.of());
        assertThatThrownBy(() -> d.decodeVlq("@"))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void lookup_validPosition_returnsOriginalPosition() {
        SourceMapDecoder d = new SourceMapDecoder(ms(), "AAAA", List.of("original.js"), List.of());
        Optional<OriginalPosition> result = d.lookup(1, 1);
        assertThat(result).isPresent();
        assertThat(result.get().source()).isEqualTo("original.js");
        assertThat(result.get().line()).isEqualTo(1);
        assertThat(result.get().col()).isEqualTo(1);
        assertThat(result.get().name()).isNull();
    }

    @Test
    void lookup_lineZero_returnsEmpty() {
        SourceMapDecoder d = new SourceMapDecoder(ms(), "AAAA", List.of("original.js"), List.of());
        assertThat(d.lookup(0, 1)).isEmpty();
    }

    @Test
    void lookup_lineBeyondMappings_returnsEmpty() {
        SourceMapDecoder d = new SourceMapDecoder(ms(), "AAAA", List.of("original.js"), List.of());
        assertThat(d.lookup(100, 1)).isEmpty();
    }

    @Test
    void lookup_columnBeforeFirstSegment_returnsEmpty() {
        SourceMapDecoder d = new SourceMapDecoder(ms(), "KAAAA", List.of("original.js"), List.of());
        assertThat(d.lookup(1, 3)).isEmpty();
    }

    @Test
    void lookup_secondLine_returnsEmpty_whenNoMappings() {
        SourceMapDecoder d = new SourceMapDecoder(ms(), "AAAA", List.of("original.js"), List.of());
        assertThat(d.lookup(2, 1)).isEmpty();
    }
}
