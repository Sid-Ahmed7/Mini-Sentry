package com.sentry.backend;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.sentry.backend.dto.request.FrameRequest;
import com.sentry.backend.processing.StackFrameClassifier;

class StackFrameClassifierTest {

    @Test
    void isApplicationCode_nullFrame_returnsFalse() {
        assertThat(StackFrameClassifier.isApplicationCode(null)).isFalse();
    }

    @Test
    void isApplicationCode_inAppTrue_returnsTrue() {
        FrameRequest frame = new FrameRequest("fn", "file.js", 1, 1, true);
        assertThat(StackFrameClassifier.isApplicationCode(frame)).isTrue();
    }

    @Test
    void isApplicationCode_inAppFalse_returnsFalse() {
        FrameRequest frame = new FrameRequest("fn", "file.js", 1, 1, false);
        assertThat(StackFrameClassifier.isApplicationCode(frame)).isFalse();
    }

    @Test
    void isApplicationCode_nodeModulesFile_returnsFalse() {
        FrameRequest frame = new FrameRequest("fn", "node_modules/react/index.js", 1, 1, null);
        assertThat(StackFrameClassifier.isApplicationCode(frame)).isFalse();
    }

    @Test
    void isApplicationCode_springFrameworkInFunction_returnsFalse() {
        FrameRequest frame = new FrameRequest("org.springframework.DispatcherServlet.handle", "Dispatcher.java", null, null, null);
        assertThat(StackFrameClassifier.isApplicationCode(frame)).isFalse();
    }

    @Test
    void isApplicationCode_javaBaseInFunction_returnsFalse() {
        FrameRequest frame = new FrameRequest("java.lang.Thread.run", null, null, null, null);
        assertThat(StackFrameClassifier.isApplicationCode(frame)).isFalse();
    }

    @Test
    void isApplicationCode_appCode_returnsTrue() {
        FrameRequest frame = new FrameRequest("UserService.create", "src/UserService.java", 42, 1, null);
        assertThat(StackFrameClassifier.isApplicationCode(frame)).isTrue();
    }

    @Test
    void isApplicationCode_emptyFileAndFunction_returnsFalse() {
        FrameRequest frame = new FrameRequest(null, null, null, null, null);
        assertThat(StackFrameClassifier.isApplicationCode(frame)).isFalse();
    }
}
