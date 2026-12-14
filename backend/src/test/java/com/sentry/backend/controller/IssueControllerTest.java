package com.sentry.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.sentry.backend.config.AppProperties;
import com.sentry.backend.entities.Issue;
import com.sentry.backend.entities.Occurrence;
import com.sentry.backend.enumeration.IssueStatus;
import com.sentry.backend.repository.IssueRepository;
import com.sentry.backend.repository.MemberRepository;
import com.sentry.backend.repository.OccurrenceRepository;
import com.sentry.backend.repository.ProjectRepository;
import com.sentry.backend.security.GitHubOAuth2UserService;

import tools.jackson.databind.json.JsonMapper;

@WebMvcTest(value = IssueController.class,
            excludeAutoConfiguration = org.springframework.boot.security.oauth2.client.autoconfigure.servlet.OAuth2ClientWebSecurityAutoConfiguration.class)
@EnableConfigurationProperties(AppProperties.class)
@ActiveProfiles("test")
@WithMockUser(roles = "ADMIN")
class IssueControllerTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean IssueRepository issueRepository;
    @MockitoBean OccurrenceRepository occurrenceRepository;
    @MockitoBean ProjectRepository projectRepository;
    @MockitoBean GitHubOAuth2UserService gitHubOAuth2UserService;
    @MockitoBean MemberRepository memberRepository;

    @TestConfiguration
    static class TestConfig {
        @Bean
        JsonMapper jsonMapper() {
            return JsonMapper.builder().build();
        }
    }

    // -------------------------------------------------------------------------
    // listIssues
    // -------------------------------------------------------------------------

    @Test
    void listIssues_projectExists_returnsPage() throws Exception {
        UUID projectId = UUID.randomUUID();
        Issue issue = buildIssue(projectId);
        when(projectRepository.existsById(projectId)).thenReturn(true);
        when(issueRepository.findAll(ArgumentMatchers.<Specification<Issue>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(issue)));

        mockMvc.perform(get("/api/projects/{id}/issues", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("NullPointerException"));
    }

    @Test
    void listIssues_projectNotFound_returns404() throws Exception {
        UUID projectId = UUID.randomUUID();
        when(projectRepository.existsById(projectId)).thenReturn(false);

        mockMvc.perform(get("/api/projects/{id}/issues", projectId))
                .andExpect(status().isNotFound());
    }

    @Test
    void listIssues_invalidType_returns400() throws Exception {
        UUID projectId = UUID.randomUUID();
        when(projectRepository.existsById(projectId)).thenReturn(true);

        mockMvc.perform(get("/api/projects/{id}/issues", projectId).param("type", "UNKNOWN"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listIssues_invalidSort_returns400() throws Exception {
        UUID projectId = UUID.randomUUID();
        when(projectRepository.existsById(projectId)).thenReturn(true);

        mockMvc.perform(get("/api/projects/{id}/issues", projectId).param("sort", "password"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listIssues_sortByEventCount_returnsPage() throws Exception {
        UUID projectId = UUID.randomUUID();
        when(projectRepository.existsById(projectId)).thenReturn(true);
        when(issueRepository.findAll(ArgumentMatchers.<Specification<Issue>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(buildIssue(projectId))));

        mockMvc.perform(get("/api/projects/{id}/issues", projectId).param("sort", "eventCount"))
                .andExpect(status().isOk());
    }

    @Test
    void listIssues_withSearchQuery_returnsPage() throws Exception {
        UUID projectId = UUID.randomUUID();
        when(projectRepository.existsById(projectId)).thenReturn(true);
        when(issueRepository.findAll(ArgumentMatchers.<Specification<Issue>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(buildIssue(projectId))));

        mockMvc.perform(get("/api/projects/{id}/issues", projectId).param("q", "NullPointer"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("NullPointerException"));
    }

    @Test
    void listIssues_emptyResult_returnsEmptyArray() throws Exception {
        UUID projectId = UUID.randomUUID();
        when(projectRepository.existsById(projectId)).thenReturn(true);
        when(issueRepository.findAll(ArgumentMatchers.<Specification<Issue>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        mockMvc.perform(get("/api/projects/{id}/issues", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // -------------------------------------------------------------------------
    // detail
    // -------------------------------------------------------------------------

    @Test
    void detail_issueExists_returnsDetail() throws Exception {
        UUID issueId = UUID.randomUUID();
        Issue issue = buildIssue(UUID.randomUUID());
        issue.setId(issueId);
        Occurrence occ = new Occurrence(issueId, Instant.now(), "1.0.0", "{\"type\":\"NullPointerException\"}");
        when(issueRepository.findById(issueId)).thenReturn(Optional.of(issue));
        when(occurrenceRepository.findTop20ByIssueIdOrderByReceivedAtDesc(issueId)).thenReturn(List.of(occ));
        when(occurrenceRepository.hourlyCounts(issueId))
                .thenReturn(Collections.singletonList(new Object[]{Instant.now(), 3L}));

        mockMvc.perform(get("/api/issues/{id}", issueId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.issue.type").value("NullPointerException"));
    }

    @Test
    void detail_returnsHourlyCounts() throws Exception {
        UUID issueId = UUID.randomUUID();
        Issue issue = buildIssue(UUID.randomUUID());
        issue.setId(issueId);
        when(issueRepository.findById(issueId)).thenReturn(Optional.of(issue));
        when(occurrenceRepository.findTop20ByIssueIdOrderByReceivedAtDesc(issueId)).thenReturn(List.of());
        when(occurrenceRepository.hourlyCounts(issueId)).thenReturn(List.of(
                new Object[]{Instant.now().minusSeconds(3600), 5L},
                new Object[]{Instant.now(), 2L}
        ));

        mockMvc.perform(get("/api/issues/{id}", issueId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hourly.length()").value(2))
                .andExpect(jsonPath("$.hourly[0].count").value(5));
    }

    @Test
    void detail_issueNotFound_returns404() throws Exception {
        UUID issueId = UUID.randomUUID();
        when(issueRepository.findById(issueId)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/issues/{id}", issueId))
                .andExpect(status().isNotFound());
    }

    // -------------------------------------------------------------------------
    // changeStatus (single)
    // -------------------------------------------------------------------------

    @Test
    void changeStatus_validRequest_returns200() throws Exception {
        UUID issueId = UUID.randomUUID();
        Issue issue = buildIssue(UUID.randomUUID());
        issue.setId(issueId);
        when(issueRepository.findById(issueId)).thenReturn(Optional.of(issue));
        when(issueRepository.save(any())).thenReturn(issue);

        mockMvc.perform(patch("/api/issues/{id}/status", issueId)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists());
    }

    @Test
    void changeStatus_issueNotFound_returns404() throws Exception {
        UUID issueId = UUID.randomUUID();
        when(issueRepository.findById(issueId)).thenReturn(Optional.empty());

        mockMvc.perform(patch("/api/issues/{id}/status", issueId)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void changeStatus_nullStatus_returns400() throws Exception {
        UUID issueId = UUID.randomUUID();

        mockMvc.perform(patch("/api/issues/{id}/status", issueId)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":null}"))
                .andExpect(status().isBadRequest());
    }

    // -------------------------------------------------------------------------
    // bulkStatus
    // -------------------------------------------------------------------------

    @Test
    void bulkStatus_ignoresIssuesFromOtherProjects() throws Exception {
        UUID projectId = UUID.randomUUID();
        Issue mine = buildIssue(projectId);
        Issue other = buildIssue(UUID.randomUUID());
        when(issueRepository.findAllById(any())).thenReturn(List.of(mine, other));
        when(issueRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(patch("/api/projects/{id}/issues/status", projectId)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[\"" + mine.getId() + "\",\"" + other.getId() + "\"],\"status\":\"RESOLVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("RESOLVED"));
    }

    @Test
    void bulkStatus_allOwnedIssues_returnsAll() throws Exception {
        UUID projectId = UUID.randomUUID();
        Issue a = buildIssue(projectId);
        Issue b = buildIssue(projectId);
        when(issueRepository.findAllById(any())).thenReturn(List.of(a, b));
        when(issueRepository.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(patch("/api/projects/{id}/issues/status", projectId)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[\"" + a.getId() + "\",\"" + b.getId() + "\"],\"status\":\"IGNORED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void bulkStatus_tooManyIds_returns400() throws Exception {
        UUID projectId = UUID.randomUUID();
        String ids = IntStream.range(0, 101)
                .mapToObj(i -> "\"" + UUID.randomUUID() + "\"")
                .collect(Collectors.joining(","));

        mockMvc.perform(patch("/api/projects/{id}/issues/status", projectId)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[" + ids + "],\"status\":\"RESOLVED\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void bulkStatus_emptyIds_returns400() throws Exception {
        UUID projectId = UUID.randomUUID();

        mockMvc.perform(patch("/api/projects/{id}/issues/status", projectId)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[],\"status\":\"RESOLVED\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void bulkStatus_nullStatus_returns400() throws Exception {
        UUID projectId = UUID.randomUUID();

        mockMvc.perform(patch("/api/projects/{id}/issues/status", projectId)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[\"" + UUID.randomUUID() + "\"],\"status\":null}"))
                .andExpect(status().isBadRequest());
    }

    // -------------------------------------------------------------------------

    private Issue buildIssue(UUID projectId) {
        Issue issue = new Issue();
        issue.setId(UUID.randomUUID());
        issue.setProjectId(projectId);
        issue.setFingerprints("fp");
        issue.setType("NullPointerException");
        issue.setTitle("NullPointerException: msg");
        issue.setStatus(IssueStatus.OPEN);
        issue.setRegression(false);
        issue.setEventCount(3);
        issue.setFirstSeen(Instant.now().minusSeconds(3600));
        issue.setLastSeen(Instant.now());
        return issue;
    }
}
