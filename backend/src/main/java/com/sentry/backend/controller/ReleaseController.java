package com.sentry.backend.controller;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sentry.backend.common.CurrentLocale;
import com.sentry.backend.common.InstantUtils;
import com.sentry.backend.dto.response.ReleaseResponse;
import com.sentry.backend.exceptions.ApiException;
import com.sentry.backend.repository.OccurrenceRepository;
import com.sentry.backend.repository.ProjectRepository;

@RestController
@RequestMapping("/api")
public class ReleaseController {

    private final OccurrenceRepository occurrenceRepository;
    private final ProjectRepository projectRepository;
    private final MessageSource messageSource;

    public ReleaseController(OccurrenceRepository occurrenceRepository, ProjectRepository projectRepository, MessageSource messageSource) {
        this.occurrenceRepository = occurrenceRepository;
        this.projectRepository = projectRepository;
        this.messageSource = messageSource;
    }

    @GetMapping("/projects/{projectId}/releases")
    public List<ReleaseResponse> releases(@PathVariable UUID projectId) {
        if (!projectRepository.existsById(projectId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, messageSource.getMessage("project.notFound", null, CurrentLocale.getCurrentLocale()));
        }
        List<Object[]> rows = occurrenceRepository.releaseStats(projectId);
        List<ReleaseResponse> result = new ArrayList<>();
        for (Object[] row : rows) {
            String release = (String) row[0];
            long events = ((Number) row[1]).longValue();
            long issues = ((Number) row[2]).longValue();
            long newIssues = ((Number) row[3]).longValue();
            Instant first = InstantUtils.fromDbValue(row[4]);
            Instant last = InstantUtils.fromDbValue(row[5]);
            result.add(new ReleaseResponse(release, events, issues, newIssues, first, last));
        }
        return result;
    }
}
