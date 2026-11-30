package com.sentry.backend.services.sourceMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.MessageSource;

import com.sentry.backend.dto.request.EventRequest;
import com.sentry.backend.dto.request.FrameRequest;
import com.sentry.backend.repository.SourceMapRepository;

import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SourceMapServiceTest {

    @Mock
    private MessageSource messageSource;

    @Mock
    private SourceMapRepository sourceMapRepository;

    private SourceMapService service;

    @BeforeEach
    void setUp() {
        when(messageSource.getMessage(any(String.class), any(), any())).thenReturn("error");
        service = new SourceMapService(messageSource, sourceMapRepository, JsonMapper.builder().build());
    }


    @Test
    void cleanSource_webpackPrefix_removed() {
        assertThat(SourceMapService.cleanSource("webpack:///src/app.js")).isEqualTo("src/app.js");
    }

    @Test
    void cleanSource_webpackDoubleSlash_removed() {
        assertThat(SourceMapService.cleanSource("webpack://src/app.js")).isEqualTo("src/app.js");
    }

    @Test
    void cleanSource_httpPrefix_removed() {
        assertThat(SourceMapService.cleanSource("http://example.com/app.js")).isEqualTo("example.com/app.js");
    }

    @Test
    void cleanSource_httpsPrefix_removed() {
        assertThat(SourceMapService.cleanSource("https://cdn.example.com/bundle.js"))
            .isEqualTo("cdn.example.com/bundle.js");
    }

    @Test
    void cleanSource_relativeDotSlash_removed() {
        assertThat(SourceMapService.cleanSource("./components/App.js")).isEqualTo("components/App.js");
    }

    @Test
    void cleanSource_relativeDotDotSlash_removed() {
        assertThat(SourceMapService.cleanSource("../utils/helper.js")).isEqualTo("utils/helper.js");
    }

    @Test
    void cleanSource_queryString_stripped() {
        assertThat(SourceMapService.cleanSource("src/app.js?v=abc123")).isEqualTo("src/app.js");
    }

    @Test
    void cleanSource_noPrefix_unchanged() {
        assertThat(SourceMapService.cleanSource("src/app.js")).isEqualTo("src/app.js");
    }


    @Test
    void validate_validJson_doesNotThrow() {
        String json = "{\"version\":3,\"mappings\":\"AAAA\",\"sources\":[\"app.js\"]}";
        assertThatCode(() -> service.validate(json)).doesNotThrowAnyException();
    }

    @Test
    void validate_invalidJson_throws() {
        assertThatThrownBy(() -> service.validate("not-json"))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void validate_missingSources_throws() {
        assertThatThrownBy(() -> service.validate("{\"mappings\":\"AAAA\"}"))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void validate_missingMappings_throws() {
        assertThatThrownBy(() -> service.validate("{\"sources\":[\"app.js\"]}"))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void validate_unsupportedVersion_throws() {
        String json = "{\"version\":2,\"mappings\":\"AAAA\",\"sources\":[\"app.js\"]}";
        assertThatThrownBy(() -> service.validate(json))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void validate_versionThree_passes() {
        String json = "{\"version\":3,\"mappings\":\"\",\"sources\":[]}";
        assertThatCode(() -> service.validate(json)).doesNotThrowAnyException();
    }


    @Test
    void apply_nonJavascriptPlatform_returnsUnchanged() {
        EventRequest event = new EventRequest("Error", null, "java", "1.0", null,null, null, List.of(), Map.of(), List.of());
        assertThat(service.apply(UUID.randomUUID(), event)).isSameAs(event);
    }

    @Test
    void apply_nullRelease_returnsUnchanged() {
        EventRequest event = new EventRequest("Error", null, "javascript", null, null,null, null, List.of(), Map.of(), List.of());
        assertThat(service.apply(UUID.randomUUID(), event)).isSameAs(event);
    }

    @Test
    void apply_noSourceMapInRepo_framesUnchanged() {
        when(sourceMapRepository.findByProjectIdAndAppReleaseAndFile(any(), any(), any()))
            .thenReturn(Optional.empty());
        FrameRequest frame = new FrameRequest("fn", "app.js", 1, 1, true);
        EventRequest event = new EventRequest("Error", null, "javascript", "1.0", null,null, null, List.of(frame), Map.of(), List.of());
        EventRequest result = service.apply(UUID.randomUUID(), event);
        assertThat(result.allFrames()).containsExactly(frame);
    }

    @Test
    void apply_frameWithNullFile_returnedUnchanged() {
        FrameRequest frame = new FrameRequest("fn", null, 1, 1, true);
        EventRequest event = new EventRequest("Error", null, "javascript", "1.0", null,null, null, List.of(frame), Map.of(), List.of());
        EventRequest result = service.apply(UUID.randomUUID(), event);
        assertThat(result.allFrames()).containsExactly(frame);
    }
}
