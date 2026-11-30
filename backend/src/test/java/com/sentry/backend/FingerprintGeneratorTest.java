package com.sentry.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sentry.backend.dto.request.EventRequest;
import com.sentry.backend.dto.request.FrameRequest;
import com.sentry.backend.processing.FingerprintGenerator;
import com.sentry.backend.processing.message.Hashing;

@ExtendWith(MockitoExtension.class)
class FingerprintGeneratorTest {

    @Mock
    private Hashing hashing;

    @InjectMocks
    private FingerprintGenerator generator;

    @BeforeEach
    void setUp() {
        when(hashing.sha256Hex(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void generate_sameEvent_returnsSameFingerprint() {
        EventRequest event = new EventRequest("NullPointerException", "null ref", "java",null, null, null, null, List.of(), Map.of(), List.of());
        assertThat(generator.generate(event)).isEqualTo(generator.generate(event));
    }

    @Test
    void generate_differentType_returnsDifferentFingerprint() {
        EventRequest e1 = new EventRequest("NullPointerException", "msg", "java",null, null, null, null, List.of(), Map.of(), List.of());
        EventRequest e2 = new EventRequest("RuntimeException", "msg", "java",null, null, null, null, List.of(), Map.of(), List.of());
        assertThat(generator.generate(e1)).isNotEqualTo(generator.generate(e2));
    }

    @Test
    void generate_withAppFrames_includesFrameInfo() {
        FrameRequest frame = new FrameRequest("processRequest", "app/MyService.java", 42, 1, true);
        EventRequest event = new EventRequest("Error", null, "java",null, null, null, null, List.of(frame), Map.of(), List.of());
        String fp = generator.generate(event);
        assertThat(fp).contains("processRequest").contains("MyService.java");
    }

    @Test
    void generate_libraryFrameNotCounted_fallsBackToNormalizedMessage() {
        FrameRequest frame = new FrameRequest("dispatch", "org.springframework.Handler", 1, 1, false);
        EventRequest event = new EventRequest("Error", "user 42 not found", "java",null, null, null, null, List.of(frame), Map.of(), List.of());
        String fp = generator.generate(event);
        assertThat(fp).doesNotContain("dispatch").contains("<n>");
    }

    @Test
    void generate_noFrames_usesNormalizedMessage() {
        EventRequest event = new EventRequest("Error", "id=550e8400-e29b-41d4-a716-446655440000", "java",null, null, null, null, List.of(), Map.of(), List.of());
        String fp = generator.generate(event);
        assertThat(fp).contains("<uuid>").doesNotContain("550e8400");
    }

    @Test
    void generate_maxAppFrames_onlyFirstFiveUsed() {
        List<FrameRequest> frames = List.of(
            new FrameRequest("f1", "A.java", 1, 1, true),
            new FrameRequest("f2", "B.java", 1, 1, true),
            new FrameRequest("f3", "C.java", 1, 1, true),
            new FrameRequest("f4", "D.java", 1, 1, true),
            new FrameRequest("f5", "E.java", 1, 1, true),
            new FrameRequest("f6", "F.java", 1, 1, true)
        );
        EventRequest event = new EventRequest("Error", null, "java",null, null, null, null, frames, Map.of(), List.of());
        String fp = generator.generate(event);
        assertThat(fp).contains("f5").doesNotContain("f6");
    }
}
