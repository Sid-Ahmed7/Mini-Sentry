package com.sentry.backend;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.sentry.backend.constants.CommonConstants;
import com.sentry.backend.processing.SensitiveData;

class SensitiveDataTest {

    @Test
    void scrubText_null_returnsNull() {
        assertThat(SensitiveData.scrubText(null)).isNull();
    }

    @Test
    void scrubText_noSensitiveData_unchanged() {
        assertThat(SensitiveData.scrubText("NullPointerException at line 42")).isEqualTo("NullPointerException at line 42");
    }

    @Test
    void scrubText_jwtToken_isRedacted() {
        String jwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c";
        String result = SensitiveData.scrubText("token: " + jwt);
        assertThat(result).contains(CommonConstants.REDACTED).doesNotContain("eyJhbGci");
    }

    @Test
    void scrubText_bearerToken_tokenIsRedacted() {
        String result = SensitiveData.scrubText("Authorization: Bearer mysecrettoken123");
        assertThat(result).contains(CommonConstants.REDACTED).doesNotContain("mysecrettoken123");
    }

    @Test
    void scrubText_basicAuth_tokenIsRedacted() {
        String result = SensitiveData.scrubText("Authorization: Basic dXNlcjpwYXNzd29yZA==");
        assertThat(result).contains(CommonConstants.REDACTED).doesNotContain("dXNlcjpw");
    }

    @Test
    void scrubText_passwordKeyValue_valueIsRedacted() {
        String result = SensitiveData.scrubText("password=mysecretpass");
        assertThat(result).contains("password=").contains(CommonConstants.REDACTED).doesNotContain("mysecretpass");
    }

    @Test
    void scrubText_email_isReplaced() {
        String result = SensitiveData.scrubText("user logged in: alice@example.com");
        assertThat(result).contains("[email]").doesNotContain("alice@example.com");
    }

    @Test
    void scrubText_longHex_isRedacted() {
        String hex = "deadbeef1234567890abcdef12345678";
        String result = SensitiveData.scrubText("hash: " + hex);
        assertThat(result).contains(CommonConstants.REDACTED).doesNotContain(hex);
    }

    @Test
    void stripQuery_null_returnsNull() {
        assertThat(SensitiveData.stripQuery(null)).isNull();
    }

    @Test
    void stripQuery_noQueryOrFragment_unchanged() {
        assertThat(SensitiveData.stripQuery("https://example.com/api/users")).isEqualTo("https://example.com/api/users");
    }

    @Test
    void stripQuery_withQuery_stripsQuery() {
        assertThat(SensitiveData.stripQuery("https://example.com/api?token=secret&id=1")).isEqualTo("https://example.com/api");
    }

    @Test
    void stripQuery_withFragment_stripsFragment() {
        assertThat(SensitiveData.stripQuery("https://example.com/page#section")).isEqualTo("https://example.com/page");
    }

    @Test
    void stripQuery_withBothQueryAndFragment_stripsAtFirst() {
        assertThat(SensitiveData.stripQuery("https://example.com/page?q=1#sec")).isEqualTo("https://example.com/page");
    }
}
