package com.sentry.backend.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.sentry.backend.config.AppProperties;
import com.sentry.backend.live.LiveStream;
import com.sentry.backend.repository.MemberRepository;
import com.sentry.backend.security.GitHubOAuth2UserService;

@WebMvcTest(value = StreamController.class,
            excludeAutoConfiguration = org.springframework.boot.security.oauth2.client.autoconfigure.servlet.OAuth2ClientWebSecurityAutoConfiguration.class)
@EnableConfigurationProperties(AppProperties.class)
@ActiveProfiles("test")
class StreamControllerTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean LiveStream liveStream;
    @MockitoBean GitHubOAuth2UserService gitHubOAuth2UserService;
    @MockitoBean MemberRepository memberRepository;

    @Test
    @WithMockUser(roles = "ADMIN")
    void stream_authenticated_returnsEventStream() throws Exception {
        when(liveStream.subscribe()).thenReturn(new SseEmitter());

        mockMvc.perform(get("/api/stream")
                .accept(MediaType.TEXT_EVENT_STREAM_VALUE))
            .andExpect(status().isOk());
    }

}
