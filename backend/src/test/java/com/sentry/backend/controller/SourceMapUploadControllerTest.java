package com.sentry.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.sentry.backend.config.AppProperties;
import com.sentry.backend.constants.CommonConstants;
import com.sentry.backend.entities.Project;
import com.sentry.backend.repository.MemberRepository;
import com.sentry.backend.repository.ProjectRepository;
import com.sentry.backend.repository.SourceMapRepository;
import com.sentry.backend.security.GitHubOAuth2UserService;
import com.sentry.backend.security.IngestLimits;
import com.sentry.backend.security.Secrets;
import com.sentry.backend.services.sourceMap.SourceMapService;

@WebMvcTest(value = SourceMapUploadController.class,
            excludeAutoConfiguration = org.springframework.boot.security.oauth2.client.autoconfigure.servlet.OAuth2ClientWebSecurityAutoConfiguration.class)
@EnableConfigurationProperties(AppProperties.class)
@ActiveProfiles("test")
class SourceMapUploadControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProjectRepository projectRepository;

    @MockitoBean
    private SourceMapRepository sourceMapRepository;

    @MockitoBean
    private SourceMapService sourceMapService;

    @MockitoBean
    private IngestLimits ingestLimits;

    @MockitoBean
    private GitHubOAuth2UserService gitHubOAuth2UserService;

    @MockitoBean
    private MemberRepository memberRepository;

    private static final UUID PROJECT_ID = UUID.randomUUID();
    private static final String VALID_TOKEN = "upload-secret-token";
    private static final String TOKEN_HASH = Secrets.sha256Hex(VALID_TOKEN);
    private static final String VALID_JSON = "{\"version\":3,\"mappings\":\"AAAA\",\"sources\":[\"app.js\"]}";

    private Project project;

    @BeforeEach
    void setUp() {
        project = new Project(PROJECT_ID, "Test Project", "pubkey", TOKEN_HASH, "", Instant.now(), null, null);
    }

    @Test
    void upload_rateLimited_returns429() throws Exception {
        when(ingestLimits.allowIp(any())).thenReturn(false);
        perform("1.0.0", "bundle.js.map", VALID_TOKEN, VALID_JSON)
            .andExpect(status().isTooManyRequests());
    }

    @Test
    void upload_projectNotFound_returns401() throws Exception {
        when(ingestLimits.allowIp(any())).thenReturn(true);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.empty());
        perform("1.0.0", "bundle.js.map", VALID_TOKEN, VALID_JSON)
            .andExpect(status().isUnauthorized());
    }

    @Test
    void upload_wrongToken_returns401() throws Exception {
        when(ingestLimits.allowIp(any())).thenReturn(true);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        perform("1.0.0", "bundle.js.map", "wrong-token", VALID_JSON)
            .andExpect(status().isUnauthorized());
    }

    @Test
    void upload_invalidRelease_returns400() throws Exception {
        when(ingestLimits.allowIp(any())).thenReturn(true);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        perform("bad release!", "bundle.js.map", VALID_TOKEN, VALID_JSON)
            .andExpect(status().isBadRequest());
    }

    @Test
    void upload_invalidFileName_returns400() throws Exception {
        when(ingestLimits.allowIp(any())).thenReturn(true);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        perform("1.0.0", "bad file name!", VALID_TOKEN, VALID_JSON)
            .andExpect(status().isBadRequest());
    }

    @Test
    void upload_invalidSourceMap_returns400() throws Exception {
        when(ingestLimits.allowIp(any())).thenReturn(true);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        doThrow(new IllegalArgumentException("bad")).when(sourceMapService).validate(any());
        perform("1.0.0", "bundle.js.map", VALID_TOKEN, "not-a-valid-sourcemap")
            .andExpect(status().isBadRequest());
    }

    @Test
    void upload_tooManySourceMaps_returns409() throws Exception {
        when(ingestLimits.allowIp(any())).thenReturn(true);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sourceMapRepository.findByProjectIdAndAppReleaseAndFile(any(), any(), any()))
            .thenReturn(Optional.empty());
        when(sourceMapRepository.countByProjectId(PROJECT_ID))
            .thenReturn((long) CommonConstants.MAX_MAPS_PER_PROJECT);
        perform("1.0.0", "bundle.js.map", VALID_TOKEN, VALID_JSON)
            .andExpect(status().isConflict());
    }

    @Test
    void upload_newSourceMap_returns201() throws Exception {
        when(ingestLimits.allowIp(any())).thenReturn(true);
        when(projectRepository.findById(PROJECT_ID)).thenReturn(Optional.of(project));
        when(sourceMapRepository.findByProjectIdAndAppReleaseAndFile(any(), any(), any()))
            .thenReturn(Optional.empty());
        when(sourceMapRepository.countByProjectId(PROJECT_ID)).thenReturn(0L);
        perform("1.0.0", "bundle.js.map", VALID_TOKEN, VALID_JSON)
            .andExpect(status().isCreated());
    }

    private ResultActions perform(
            String release, String file, String token, String body) throws Exception {
        return mockMvc.perform(post("/api/upload/projects/{id}/sourcemaps", PROJECT_ID)
            .param("release", release)
            .param("file", file)
            .header("X-MiniSentry-Upload-Token", token)
            .content(body.getBytes(StandardCharsets.UTF_8))
            .contentType(MediaType.APPLICATION_JSON)
            .with(csrf()));
    }
}
