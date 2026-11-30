package com.sentry.backend;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BackendApplicationTests {

    @Test
    void applicationClassExists() {
        assertThat(BackendApplication.class).isNotNull();
    }
}
