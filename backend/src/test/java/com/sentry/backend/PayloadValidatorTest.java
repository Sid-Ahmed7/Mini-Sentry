package com.sentry.backend;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.MessageSource;

import com.sentry.backend.constants.CommonConstants;
import com.sentry.backend.dto.request.BreadcrumbRequest;
import com.sentry.backend.dto.request.EventRequest;
import com.sentry.backend.dto.request.FrameRequest;
import com.sentry.backend.exceptions.InvalidPayloadException;
import com.sentry.backend.validation.PayloadValidator;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PayloadValidatorTest {

    @Mock
    private MessageSource messageSource;

    @InjectMocks
    private PayloadValidator validator;

    @BeforeEach
    void setUp() {
        when(messageSource.getMessage(any(String.class), any(), any())).thenReturn("error");
    }

    @Test
    void validate_null_throws() {
        assertThatThrownBy(() -> validator.validate(null))
            .isInstanceOf(InvalidPayloadException.class);
    }

    @Test
    void validate_missingType_throws() {
        assertThatThrownBy(() -> validator.validate(minimal(null, "java")))
            .isInstanceOf(InvalidPayloadException.class);
    }

    @Test
    void validate_typeTooLong_throws() {
        String longType = "E".repeat(CommonConstants.MAX_REQUIRED + 1);
        assertThatThrownBy(() -> validator.validate(minimal(longType, "java")))
            .isInstanceOf(InvalidPayloadException.class);
    }

    @Test
    void validate_invalidPlatform_uppercase_throws() {
        assertThatThrownBy(() -> validator.validate(minimal("Error", "JAVA")))
            .isInstanceOf(InvalidPayloadException.class);
    }

    @Test
    void validate_invalidPlatform_null_throws() {
        assertThatThrownBy(() -> validator.validate(minimal("Error", null)))
            .isInstanceOf(InvalidPayloadException.class);
    }

    @Test
    void validate_validPlatform_passes() {
        assertThatCode(() -> validator.validate(minimal("Error", "java")))
            .doesNotThrowAnyException();
    }

    @Test
    void validate_invalidRelease_throws() {
        EventRequest e = new EventRequest("Error", null, "java", "bad release!", null,null, null, List.of(), Map.of(), List.of());
        assertThatThrownBy(() -> validator.validate(e))
            .isInstanceOf(InvalidPayloadException.class);
    }

    @Test
    void validate_validRelease_passes() {
        EventRequest e = new EventRequest("Error", null, "java", "1.0.0-beta+build.1", null,null, null, List.of(), Map.of(), List.of());
        assertThatCode(() -> validator.validate(e)).doesNotThrowAnyException();
    }

    @Test
    void validate_invalidEnvironment_throws() {
        EventRequest e = new EventRequest("Error", null, "java", null, "bad env!",null, null, List.of(), Map.of(), List.of());
        assertThatThrownBy(() -> validator.validate(e))
            .isInstanceOf(InvalidPayloadException.class);
    }

    @Test
    void validate_tooManyFrames_throws() {
        List<FrameRequest> frames = Collections.nCopies(
            CommonConstants.MAX_FRAMES + 1, new FrameRequest("fn", "file.java", 1, 1, true));
        EventRequest e = new EventRequest("Error", null, "java", null, null,null, null, frames, Map.of(), List.of());
        assertThatThrownBy(() -> validator.validate(e))
            .isInstanceOf(InvalidPayloadException.class);
    }

    @Test
    void validate_nullFrame_throws() {
        List<FrameRequest> frames = new ArrayList<>();
        frames.add(null);
        EventRequest e = new EventRequest("Error", null, "java", null, null,null, null, frames, Map.of(), List.of());
        assertThatThrownBy(() -> validator.validate(e))
            .isInstanceOf(InvalidPayloadException.class);
    }

    @Test
    void validate_frameFunctionTooLong_throws() {
        FrameRequest f = new FrameRequest(
            "x".repeat(CommonConstants.MAX_OPTIONAL_FRAME_FUNCTION + 1), "file.java", 1, 1, true);
        EventRequest e = new EventRequest("Error", null, "java", null, null,null, null, List.of(f), Map.of(), List.of());
        assertThatThrownBy(() -> validator.validate(e))
            .isInstanceOf(InvalidPayloadException.class);
    }

    @Test
    void validate_frameLineNegative_throws() {
        FrameRequest f = new FrameRequest("fn", "file.java", -1, 1, true);
        EventRequest e = new EventRequest("Error", null, "java", null, null,null, null, List.of(f), Map.of(), List.of());
        assertThatThrownBy(() -> validator.validate(e))
            .isInstanceOf(InvalidPayloadException.class);
    }

    @Test
    void validate_frameColumnTooLarge_throws() {
        FrameRequest f = new FrameRequest("fn", "file.java", 1, 10_000_001, true);
        EventRequest e = new EventRequest("Error", null, "java", null, null,null, null, List.of(f), Map.of(), List.of());
        assertThatThrownBy(() -> validator.validate(e))
            .isInstanceOf(InvalidPayloadException.class);
    }

    @Test
    void validate_tooManyTags_throws() {
        Map<String, String> tags = new HashMap<>();
        for (int i = 0; i <= CommonConstants.MAX_TAGS; i++) {
            tags.put("key" + i, "val");
        }
        EventRequest e = new EventRequest("Error", null, "java", null, null,null, null, List.of(), tags, List.of());
        assertThatThrownBy(() -> validator.validate(e))
            .isInstanceOf(InvalidPayloadException.class);
    }

    @Test
    void validate_tooManyBreadcrumbs_throws() {
        List<BreadcrumbRequest> crumbs = Collections.nCopies(
            CommonConstants.MAX_BREADCRUMBS + 1, new BreadcrumbRequest(0L, "msg"));
        EventRequest e = new EventRequest("Error", null, "java", null, null,null, null, List.of(), Map.of(), crumbs);
        assertThatThrownBy(() -> validator.validate(e))
            .isInstanceOf(InvalidPayloadException.class);
    }

    @Test
    void validate_nullBreadcrumb_throws() {
        List<BreadcrumbRequest> crumbs = new ArrayList<>();
        crumbs.add(null);
        EventRequest e = new EventRequest("Error", null, "java", null, null,null, null, List.of(), Map.of(), crumbs);
        assertThatThrownBy(() -> validator.validate(e))
            .isInstanceOf(InvalidPayloadException.class);
    }

    @Test
    void validate_fullValidEvent_passes() {
        FrameRequest frame = new FrameRequest("handle", "app/Controller.java", 42, 10, true);
        BreadcrumbRequest crumb = new BreadcrumbRequest(1000L, "user clicked submit");
        EventRequest e = new EventRequest("Error", "something failed", "javascript", "1.0.0", "prod","https://example.com", 123L, List.of(frame), Map.of("version", "1.0"), List.of(crumb));
        assertThatCode(() -> validator.validate(e)).doesNotThrowAnyException();
    }

    private EventRequest minimal(String type, String platform) {
        return new EventRequest(type, null, platform, null, null,null, null, List.of(), Map.of(), List.of());
    }
}
