package com.sentry.backend.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

import com.sentry.backend.AbstractIntegrationTest;
import com.sentry.backend.entities.Issue;
import com.sentry.backend.entities.Occurrence;
import com.sentry.backend.entities.Project;
import com.sentry.backend.enumeration.IssueStatus;
import com.sentry.backend.repository.IssueRepository;
import com.sentry.backend.repository.OccurrenceRepository;
import com.sentry.backend.repository.ProjectRepository;

class ReleaseControllerIT extends AbstractIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ProjectRepository projectRepository;
    @Autowired IssueRepository issueRepository;
    @Autowired OccurrenceRepository occurrenceRepository;

    private UUID projectId;
    private UUID issueId;

    @BeforeEach
    void setUp() {
        occurrenceRepository.deleteAllInBatch();
        issueRepository.deleteAllInBatch();
        projectRepository.deleteAllInBatch();

        Project project = new Project();
        project.setName("Test Project");
        project.setPublicKey(UUID.randomUUID().toString());
        project.setTokenHash("hash");
        project = projectRepository.save(project);
        projectId = project.getId();

        Issue issue = new Issue();
        issue.setProjectId(projectId);
        issue.setFingerprints("fp1");
        issue.setType("NullPointerException");
        issue.setTitle("NullPointerException: msg");
        issue.setStatus(IssueStatus.OPEN);
        issue.setRegression(false);
        issue.setEventCount(2);
        issue.setFirstSeen(Instant.now().minusSeconds(3600));
        issue.setLastSeen(Instant.now());
        issue = issueRepository.save(issue);
        issueId = issue.getId();

        occurrenceRepository.save(new Occurrence(issueId, Instant.now().minusSeconds(3600), "1.0.0", "{}"));
        occurrenceRepository.save(new Occurrence(issueId, Instant.now().minusSeconds(60), "1.0.0", "{}"));
    }

    @Test
    void releases_projectWithOccurrences_returnsReleaseStats() throws Exception {
        mockMvc.perform(get("/api/projects/{id}/releases", projectId)
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].release").value("1.0.0"))
                .andExpect(jsonPath("$[0].events").value(2))
                .andExpect(jsonPath("$[0].issues").value(1))
                .andExpect(jsonPath("$[0].newIssues").value(1));
    }

    @Test
    void releases_projectNotFound_returns404() throws Exception {
        mockMvc.perform(get("/api/projects/{id}/releases", UUID.randomUUID())
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void releases_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/api/projects/{id}/releases", projectId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void releases_noOccurrences_returnsEmptyList() throws Exception {
        occurrenceRepository.deleteAllInBatch();

        mockMvc.perform(get("/api/projects/{id}/releases", projectId)
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void releases_multipleReleases_returnedMostRecentFirst() throws Exception {
        // Add a newer release with 3 occurrences
        occurrenceRepository.save(new Occurrence(issueId, Instant.now().minusSeconds(50), "2.0.0", "{}"));
        occurrenceRepository.save(new Occurrence(issueId, Instant.now().minusSeconds(30), "2.0.0", "{}"));
        occurrenceRepository.save(new Occurrence(issueId, Instant.now().minusSeconds(10), "2.0.0", "{}"));

        mockMvc.perform(get("/api/projects/{id}/releases", projectId)
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].release").value("2.0.0"))
                .andExpect(jsonPath("$[0].events").value(3))
                .andExpect(jsonPath("$[1].release").value("1.0.0"))
                .andExpect(jsonPath("$[1].events").value(2));
    }

    @Test
    void releases_occurrencesWithoutRelease_excludedFromResults() throws Exception {
        // Add occurrences with no release tag
        occurrenceRepository.save(new Occurrence(issueId, Instant.now(), null, "{}"));
        occurrenceRepository.save(new Occurrence(issueId, Instant.now(), null, "{}"));

        mockMvc.perform(get("/api/projects/{id}/releases", projectId)
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].release").value("1.0.0"));
    }
}
