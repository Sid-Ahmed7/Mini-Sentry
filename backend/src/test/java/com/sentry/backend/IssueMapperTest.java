package com.sentry.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.sentry.backend.dto.response.IssueResponse;
import com.sentry.backend.entities.Issue;
import com.sentry.backend.enumeration.IssueStatus;
import com.sentry.backend.mapping.IssueMapper;
import com.sentry.backend.messaging.IssueUpdate;

class IssueMapperTest {

    private Issue buildIssue() {
        Issue issue = new Issue();
        issue.setId(UUID.randomUUID());
        issue.setProjectId(UUID.randomUUID());
        issue.setFingerprints("fp");
        issue.setType("NullPointerException");
        issue.setTitle("NullPointerException: msg");
        issue.setSourceLocation("UserService.java:42");
        issue.setStatus(IssueStatus.OPEN);
        issue.setRegression(false);
        issue.setEventCount(5);
        issue.setFirstSeen(Instant.now().minusSeconds(3600));
        issue.setLastSeen(Instant.now());
        issue.setLastRelease("1.0.0");
        return issue;
    }

    @Test
    void toResponse_mapsAllFields() {
        Issue issue = buildIssue();
        IssueResponse response = IssueMapper.toResponse(issue);

        assertThat(response.id()).isEqualTo(issue.getId());
        assertThat(response.projectId()).isEqualTo(issue.getProjectId());
        assertThat(response.type()).isEqualTo("NullPointerException");
        assertThat(response.title()).isEqualTo("NullPointerException: msg");
        assertThat(response.culprit()).isEqualTo("UserService.java:42");
        assertThat(response.status()).isEqualTo("OPEN");
        assertThat(response.eventCount()).isEqualTo(5);
        assertThat(response.regression()).isFalse();
        assertThat(response.lastRelease()).isEqualTo("1.0.0");
        assertThat(response.firstSeen()).isNotNull();
        assertThat(response.lastSeen()).isNotNull();
    }

    @Test
    void toUpdate_mapsAllFields() {
        Issue issue = buildIssue();
        IssueUpdate update = IssueMapper.toUpdate(issue, true, false);

        assertThat(update.issueId()).isEqualTo(issue.getId());
        assertThat(update.projectId()).isEqualTo(issue.getProjectId());
        assertThat(update.title()).isEqualTo("NullPointerException: msg");
        assertThat(update.status()).isEqualTo("OPEN");
        assertThat(update.count()).isEqualTo(5);
        assertThat(update.newIssue()).isTrue();
        assertThat(update.regression()).isFalse();
    }

    @Test
    void toUpdate_regressionFlagPropagated() {
        Issue issue = buildIssue();
        IssueUpdate update = IssueMapper.toUpdate(issue, false, true);

        assertThat(update.newIssue()).isFalse();
        assertThat(update.regression()).isTrue();
    }
}
