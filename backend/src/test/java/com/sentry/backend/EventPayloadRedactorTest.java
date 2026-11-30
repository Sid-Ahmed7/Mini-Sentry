package com.sentry.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.sentry.backend.constants.CommonConstants;
import com.sentry.backend.dto.request.BreadcrumbRequest;
import com.sentry.backend.dto.request.EventRequest;
import com.sentry.backend.dto.request.FrameRequest;
import com.sentry.backend.processing.eventPaylod.EventPayloadRedactor;

class EventPayloadRedactorTest {

    @Test
    void scrub_preservesNonSensitiveFields() {
        EventRequest event = new EventRequest("NullPointerException", "simple message", "java", "1.0", "prod",null, 1234L, List.of(), Map.of(), List.of());
        EventRequest scrubbed = EventPayloadRedactor.scrub(event);
        assertThat(scrubbed.type()).isEqualTo("NullPointerException");
        assertThat(scrubbed.platform()).isEqualTo("java");
        assertThat(scrubbed.release()).isEqualTo("1.0");
        assertThat(scrubbed.environment()).isEqualTo("prod");
        assertThat(scrubbed.timestamp()).isEqualTo(1234L);
    }

    @Test
    void scrub_messageWithEmail_isRedacted() {
        EventRequest event = new EventRequest("Error", "user alice@example.com logged in","java", null, null, null, null, List.of(), Map.of(), List.of());
        EventRequest scrubbed = EventPayloadRedactor.scrub(event);
        assertThat(scrubbed.message()).contains("[email]").doesNotContain("alice@example.com");
    }

    @Test
    void scrub_urlWithQueryString_strippedAndScrubbed() {
        EventRequest event = new EventRequest("Error", null, "java", null, null,"https://api.example.com/users?token=mysecret", null, List.of(), Map.of(), List.of());
        EventRequest scrubbed = EventPayloadRedactor.scrub(event);
        assertThat(scrubbed.url()).isEqualTo("https://api.example.com/users");
    }

    @Test
    void scrub_sensitiveTagKey_valueIsRedacted() {
        Map<String, String> tags = Map.of("password", "mypassword", "version", "1.0");
        EventRequest event = new EventRequest("Error", null, "java", null, null,null, null, List.of(), tags, List.of());
        EventRequest scrubbed = EventPayloadRedactor.scrub(event);
        assertThat(scrubbed.allTags().get("password")).isEqualTo(CommonConstants.REDACTED);
        assertThat(scrubbed.allTags().get("version")).isEqualTo("1.0");
    }

    @Test
    void scrub_secretTagKey_valueIsRedacted() {
        Map<String, String> tags = Map.of("api_key", "sk-secret123", "env", "prod");
        EventRequest event = new EventRequest("Error", null, "java", null, null,null, null, List.of(), tags, List.of());
        EventRequest scrubbed = EventPayloadRedactor.scrub(event);
        assertThat(scrubbed.allTags().get("api_key")).isEqualTo(CommonConstants.REDACTED);
        assertThat(scrubbed.allTags().get("env")).isEqualTo("prod");
    }

    @Test
    void scrub_breadcrumbWithEmail_isRedacted() {
        List<BreadcrumbRequest> crumbs = List.of(
            new BreadcrumbRequest(123L, "login attempt from bob@domain.com"));
        EventRequest event = new EventRequest("Error", null, "java", null, null,null, null, List.of(), Map.of(), crumbs);
        EventRequest scrubbed = EventPayloadRedactor.scrub(event);
        assertThat(scrubbed.allBreadcrumb().get(0).message())
            .contains("[email]")
            .doesNotContain("bob@domain.com");
    }

    @Test
    void scrub_framesPreservedUnchanged() {
        FrameRequest frame = new FrameRequest("fn", "file.js", 1, 1, true);
        EventRequest event = new EventRequest("Error", null, "java", null, null,null, null, List.of(frame), Map.of(), List.of());
        EventRequest scrubbed = EventPayloadRedactor.scrub(event);
        assertThat(scrubbed.frames()).containsExactly(frame);
    }

    @Test
    void scrub_nullMessage_remainsNull() {
        EventRequest event = new EventRequest("Error", null, "java", null, null,null, null, List.of(), Map.of(), List.of());
        EventRequest scrubbed = EventPayloadRedactor.scrub(event);
        assertThat(scrubbed.message()).isNull();
    }
}
