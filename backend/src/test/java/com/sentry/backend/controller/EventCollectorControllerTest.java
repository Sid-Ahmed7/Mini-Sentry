package com.sentry.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.sentry.backend.config.AppProperties;
import com.sentry.backend.entities.Project;
import com.sentry.backend.exceptions.InvalidPayloadException;
import com.sentry.backend.repository.MemberRepository;
import com.sentry.backend.repository.ProjectRepository;
import com.sentry.backend.security.GitHubOAuth2UserService;
import com.sentry.backend.security.IngestLimits;
import com.sentry.backend.validation.PayloadValidator;

import tools.jackson.databind.json.JsonMapper;

@WebMvcTest(value = EventCollectorController.class,
            excludeAutoConfiguration = org.springframework.boot.security.oauth2.client.autoconfigure.servlet.OAuth2ClientWebSecurityAutoConfiguration.class)
@EnableConfigurationProperties(AppProperties.class)
@ActiveProfiles("test")
class EventCollectorControllerTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean ProjectRepository projectRepository;
    @MockitoBean PayloadValidator payloadValidator;
    @MockitoBean IngestLimits ingestLimits;
    @MockitoBean RabbitTemplate rabbitTemplate;
    @MockitoBean GitHubOAuth2UserService gitHubOAuth2UserService;
    @MockitoBean MemberRepository memberRepository;

    @TestConfiguration
    static class TestConfig {
        @Bean
        JsonMapper jsonMapper() {
            return JsonMapper.builder().build();
        }
    }

    private static final String VALID_BODY = "{\"type\":\"NullPointerException\",\"platform\":\"java\",\"message\":\"test\"}";
    private static final String PUBLIC_KEY = "pubkey123abc";

    @Test
    void ingest_validRequest_returns202() throws Exception {
        UUID projectId = UUID.randomUUID();
        Project project = new Project(projectId, "App", PUBLIC_KEY, "hash", "", java.time.Instant.now(), null, null);
        when(ingestLimits.allowIp(anyString())).thenReturn(true);
        when(ingestLimits.allowProject(anyString())).thenReturn(true);
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));

        mockMvc.perform(post("/api/ingest/{id}/events", projectId)
                .with(csrf())
                .header("X-MiniSentry-Key", PUBLIC_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content(VALID_BODY))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.status").exists());
    }

    @Test
    void ingest_unknownProject_returns401() throws Exception {
        UUID projectId = UUID.randomUUID();
        when(ingestLimits.allowIp(anyString())).thenReturn(true);
        when(projectRepository.findById(projectId)).thenReturn(Optional.empty());

        mockMvc.perform(post("/api/ingest/{id}/events", projectId)
                .with(csrf())
                .header("X-MiniSentry-Key", "anykey")
                .contentType(MediaType.APPLICATION_JSON)
                .content(VALID_BODY))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void ingest_wrongKey_returns401() throws Exception {
        UUID projectId = UUID.randomUUID();
        Project project = new Project(projectId, "App", PUBLIC_KEY, "hash", "", java.time.Instant.now(), null, null);
        when(ingestLimits.allowIp(anyString())).thenReturn(true);
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));

        mockMvc.perform(post("/api/ingest/{id}/events", projectId)
                .with(csrf())
                .header("X-MiniSentry-Key", "wrong-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(VALID_BODY))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void ingest_ipRateLimited_returns429() throws Exception {
        UUID projectId = UUID.randomUUID();
        when(ingestLimits.allowIp(anyString())).thenReturn(false);

        mockMvc.perform(post("/api/ingest/{id}/events", projectId)
                .with(csrf())
                .header("X-MiniSentry-Key", PUBLIC_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content(VALID_BODY))
            .andExpect(status().isTooManyRequests());
    }

    @Test
    void ingest_invalidPayload_returns400() throws Exception {
        UUID projectId = UUID.randomUUID();
        Project project = new Project(projectId, "App", PUBLIC_KEY, "hash", "", java.time.Instant.now(), null, null);
        when(ingestLimits.allowIp(anyString())).thenReturn(true);
        when(ingestLimits.allowProject(anyString())).thenReturn(true);
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        doThrow(new InvalidPayloadException("bad")).when(payloadValidator).validate(any());

        mockMvc.perform(post("/api/ingest/{id}/events", projectId)
                .with(csrf())
                .header("X-MiniSentry-Key", PUBLIC_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content(VALID_BODY))
            .andExpect(status().isBadRequest());
    }

    @Test
    void ingest_rabbitDown_returns503() throws Exception {
        UUID projectId = UUID.randomUUID();
        Project project = new Project(projectId, "App", PUBLIC_KEY, "hash", "", java.time.Instant.now(), null, null);
        when(ingestLimits.allowIp(anyString())).thenReturn(true);
        when(ingestLimits.allowProject(anyString())).thenReturn(true);
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        doThrow(new AmqpException("down")).when(rabbitTemplate).convertAndSend(anyString(), any(Object.class));

        mockMvc.perform(post("/api/ingest/{id}/events", projectId)
                .with(csrf())
                .header("X-MiniSentry-Key", PUBLIC_KEY)
                .contentType(MediaType.APPLICATION_JSON)
                .content(VALID_BODY))
            .andExpect(status().isServiceUnavailable());
    }
}
