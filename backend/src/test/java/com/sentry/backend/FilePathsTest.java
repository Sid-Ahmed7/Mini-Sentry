package com.sentry.backend;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.sentry.backend.processing.message.FilePaths;

class FilePathsTest {

    @Test
    void baseName_null_returnsEmpty() {
        assertThat(FilePaths.baseName(null)).isEmpty();
    }

    @Test
    void baseName_simpleFilename_returnsSame() {
        assertThat(FilePaths.baseName("app.js")).isEqualTo("app.js");
    }

    @Test
    void baseName_unixPath_returnsFilename() {
        assertThat(FilePaths.baseName("/src/app/index.js")).isEqualTo("index.js");
    }

    @Test
    void baseName_windowsPath_returnsFilename() {
        assertThat(FilePaths.baseName("C:\\src\\app\\index.js")).isEqualTo("index.js");
    }

    @Test
    void baseName_withQuery_stripsQuery() {
        assertThat(FilePaths.baseName("https://example.com/app.js?v=1")).isEqualTo("app.js");
    }

    @Test
    void baseName_withFragment_stripsFragment() {
        assertThat(FilePaths.baseName("/assets/app.js#module")).isEqualTo("app.js");
    }

    @Test
    void baseName_withQueryAndFragment_stripsAll() {
        assertThat(FilePaths.baseName("/bundle.js?v=1#section")).isEqualTo("bundle.js");
    }

    @Test
    void baseName_emptyString_returnsEmpty() {
        assertThat(FilePaths.baseName("")).isEmpty();
    }
}
