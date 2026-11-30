package com.sentry.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.sentry.backend.dto.request.EventRequest;
import com.sentry.backend.entities.Issue;
import com.sentry.backend.enumeration.IssueStatus;
import com.sentry.backend.live.LiveStream;
import com.sentry.backend.messaging.EventMessage;
import com.sentry.backend.processing.FingerprintGenerator;
import com.sentry.backend.repository.IssueRepository;
import com.sentry.backend.repository.OccurrenceRepository;
import com.sentry.backend.repository.ProjectRepository;
import com.sentry.backend.services.eventProcessing.EventProcessingService;
import com.sentry.backend.services.sourceMap.SourceMapService;

import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class EventProcessingServiceTest {

    @Mock ProjectRepository projects;
    @Mock IssueRepository issues;
    @Mock OccurrenceRepository occurrenceRepository;
    @Mock SourceMapService sourceMapService;
    @Mock FingerprintGenerator fingerprintGenerator;
    @Mock LiveStream liveStream;
    @Mock JsonMapper mapper;

    @InjectMocks EventProcessingService service;

    private final UUID projectId = UUID.randomUUID();
    private final EventRequest eventRequest = new EventRequest("NullPointerException", "null pointer", "java", "1.0.0", "prod",null, null, List.of(), Map.of(), List.of());
    private EventMessage message;

    @BeforeEach
    void setUp() {
        message = new EventMessage(projectId, Instant.now(), eventRequest);
    }

    @Test
    void process_projectNotFound_skipsProcessing() {
        when(projects.existsById(projectId)).thenReturn(false);

        service.process(message);

        verifyNoInteractions(issues, occurrenceRepository, liveStream);
    }

    @Test
    void process_newIssue_savesIssueAndOccurrence() {
        when(projects.existsById(projectId)).thenReturn(true);
        when(sourceMapService.apply(any(), any())).thenReturn(eventRequest);
        when(fingerprintGenerator.generate(any())).thenReturn("fp123");
        when(issues.findForUpdate(any(), any())).thenReturn(Optional.empty());
        when(issues.save(any())).thenAnswer(inv -> {
            Issue i = inv.getArgument(0);
            i.setId(UUID.randomUUID());
            return i;
        });
        when(mapper.writeValueAsString(any())).thenReturn("{\"type\":\"NullPointerException\"}");

        service.process(message);

        verify(issues).save(any());
        verify(occurrenceRepository).save(any());
        verify(liveStream).publish(any());
    }

    @Test
    void process_existingOpenIssue_updatesAndPublishes() {
        Issue existing = openIssue();
        when(projects.existsById(projectId)).thenReturn(true);
        when(sourceMapService.apply(any(), any())).thenReturn(eventRequest);
        when(fingerprintGenerator.generate(any())).thenReturn("fp123");
        when(issues.findForUpdate(any(), any())).thenReturn(Optional.of(existing));
        when(issues.save(any())).thenReturn(existing);
        when(mapper.writeValueAsString(any())).thenReturn("{\"type\":\"NullPointerException\"}");

        service.process(message);

        verify(issues).save(eq(existing));
        verify(occurrenceRepository).save(any());
        verify(liveStream).publish(any());
        assertThat(existing.getEventCount()).isEqualTo(2);
    }

    @Test
    void process_ignoredIssue_savesButDoesNotPublish() {
        Issue existing = openIssue();
        existing.setStatus(IssueStatus.IGNORED);
        when(projects.existsById(projectId)).thenReturn(true);
        when(sourceMapService.apply(any(), any())).thenReturn(eventRequest);
        when(fingerprintGenerator.generate(any())).thenReturn("fp123");
        when(issues.findForUpdate(any(), any())).thenReturn(Optional.of(existing));
        when(issues.save(any())).thenReturn(existing);
        when(mapper.writeValueAsString(any())).thenReturn("{\"type\":\"NullPointerException\"}");

        service.process(message);

        verify(issues).save(any());
        verifyNoInteractions(liveStream);
    }

    @Test
    void process_resolvedIssueNewEvent_triggersRegression() {
        Issue existing = openIssue();
        existing.setStatus(IssueStatus.RESOLVED);
        existing.setResolvedInRelease("0.9.0");
        when(projects.existsById(projectId)).thenReturn(true);
        when(sourceMapService.apply(any(), any())).thenReturn(eventRequest);
        when(fingerprintGenerator.generate(any())).thenReturn("fp123");
        when(issues.findForUpdate(any(), any())).thenReturn(Optional.of(existing));
        when(issues.save(any())).thenReturn(existing);
        when(mapper.writeValueAsString(any())).thenReturn("{\"type\":\"NullPointerException\"}");

        service.process(message);

        assertThat(existing.isRegression()).isTrue();
        assertThat(existing.getStatus()).isEqualTo(IssueStatus.OPEN);
        verify(liveStream).publish(any());
    }

    private Issue openIssue() {
        Issue issue = new Issue();
        issue.setId(UUID.randomUUID());
        issue.setProjectId(projectId);
        issue.setFingerprints("fp123");
        issue.setType("NullPointerException");
        issue.setTitle("NullPointerException: null pointer");
        issue.setStatus(IssueStatus.OPEN);
        issue.setRegression(false);
        issue.setEventCount(1);
        issue.setFirstSeen(Instant.now().minusSeconds(3600));
        issue.setLastSeen(Instant.now().minusSeconds(60));
        return issue;
    }
}
