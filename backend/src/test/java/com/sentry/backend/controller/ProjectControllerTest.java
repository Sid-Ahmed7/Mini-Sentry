package com.sentry.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.sentry.backend.config.AppProperties;
import com.sentry.backend.entities.Project;
import com.sentry.backend.repository.MemberRepository;
import com.sentry.backend.repository.ProjectRepository;
import com.sentry.backend.security.GitHubOAuth2UserService;

@WebMvcTest(value = ProjectController.class,
            excludeAutoConfiguration = org.springframework.boot.security.oauth2.client.autoconfigure.servlet.OAuth2ClientWebSecurityAutoConfiguration.class)
@EnableConfigurationProperties(AppProperties.class)
@ActiveProfiles("test")
@WithMockUser(roles = "ADMIN")
class ProjectControllerTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean ProjectRepository projectRepository;
    @MockitoBean GitHubOAuth2UserService gitHubOAuth2UserService;
    @MockitoBean MemberRepository memberRepository;

    @Test
    void list_returnsProjects() throws Exception {
        Project project = new Project(UUID.randomUUID(), "My App", "pub_key", "tok_hash", "", Instant.now(), null, null);
        when(projectRepository.findAllByOrderByCreatedAtAsc()).thenReturn(List.of(project));

        mockMvc.perform(get("/api/projects"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].name").value("My App"));
    }

    @Test
    void list_empty_returnsEmptyArray() throws Exception {
        when(projectRepository.findAllByOrderByCreatedAtAsc()).thenReturn(List.of());

        mockMvc.perform(get("/api/projects"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void create_validRequest_returns201() throws Exception {
        Project saved = new Project(UUID.randomUUID(), "New App", "pub_key", "tok_hash", "", Instant.now(), null, null);
        when(projectRepository.count()).thenReturn(0L);
        when(projectRepository.save(any())).thenReturn(saved);

        mockMvc.perform(post("/api/projects")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"New App\",\"allowedOrigins\":[]}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.project.name").value("New App"))
            .andExpect(jsonPath("$.uploadToken").exists());
    }

    @Test
    void create_tooManyProjects_returns409() throws Exception {
        when(projectRepository.count()).thenReturn(50L);

        mockMvc.perform(post("/api/projects")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"New App\"}"))
            .andExpect(status().isConflict());
    }

    @Test
    void create_invalidOrigin_returns400() throws Exception {
        when(projectRepository.count()).thenReturn(0L);

        mockMvc.perform(post("/api/projects")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"App\",\"allowedOrigins\":[\"not-a-url\"]}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void delete_projectExists_returns204() throws Exception {
        UUID id = UUID.randomUUID();
        when(projectRepository.existsById(id)).thenReturn(true);

        mockMvc.perform(delete("/api/projects/{id}", id).with(csrf()))
            .andExpect(status().isNoContent());
    }

    @Test
    void delete_projectNotFound_returns404() throws Exception {
        UUID id = UUID.randomUUID();
        when(projectRepository.existsById(id)).thenReturn(false);

        mockMvc.perform(delete("/api/projects/{id}", id).with(csrf()))
            .andExpect(status().isNotFound());
    }

}
