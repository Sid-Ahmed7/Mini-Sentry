package com.sentry.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.sentry.backend.entities.Issue;
import com.sentry.backend.enumeration.IssueStatus;

class IssueEntityTest {

    @Test
    void recordIssue_incrementsEventCount() {
        Issue issue = buildOpenIssue(3);
        issue.recordIssue(Instant.now(), "1.0.0");
        assertThat(issue.getEventCount()).isEqualTo(4);
    }

    @Test
    void recordIssue_updatesLastSeenIfNewer() {
        Issue issue = buildOpenIssue(1);
        Instant older = Instant.now().minusSeconds(3600);
        Instant newer = Instant.now();
        issue.setLastSeen(older);
        issue.recordIssue(newer, null);
        assertThat(issue.getLastSeen()).isEqualTo(newer);
    }

    @Test
    void recordIssue_doesNotUpdateLastSeenIfOlder() {
        Issue issue = buildOpenIssue(1);
        Instant now = Instant.now();
        issue.setLastSeen(now);
        issue.recordIssue(now.minusSeconds(60), null);
        assertThat(issue.getLastSeen()).isEqualTo(now);
    }

    @Test
    void recordIssue_setsLastRelease() {
        Issue issue = buildOpenIssue(1);
        issue.recordIssue(Instant.now(), "2.0.0");
        assertThat(issue.getLastRelease()).isEqualTo("2.0.0");
    }

    @Test
    void recordIssue_nullRelease_doesNotClearLastRelease() {
        Issue issue = buildOpenIssue(1);
        issue.setLastRelease("1.0.0");
        issue.recordIssue(Instant.now(), null);
        assertThat(issue.getLastRelease()).isEqualTo("1.0.0");
    }

    @Test
    void recordIssue_resolvedWithDifferentRelease_triggersRegression() {
        Issue issue = buildOpenIssue(1);
        issue.setStatus(IssueStatus.RESOLVED);
        issue.setResolvedInRelease("1.0.0");
        boolean regressed = issue.recordIssue(Instant.now(), "2.0.0");
        assertThat(regressed).isTrue();
        assertThat(issue.isRegression()).isTrue();
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.OPEN);
    }

    @Test
    void recordIssue_resolvedWithSameRelease_noRegression() {
        Issue issue = buildOpenIssue(1);
        issue.setStatus(IssueStatus.RESOLVED);
        issue.setResolvedInRelease("1.0.0");
        boolean regressed = issue.recordIssue(Instant.now(), "1.0.0");
        assertThat(regressed).isFalse();
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.RESOLVED);
    }

    @Test
    void recordIssue_resolvedWithNullRelease_triggersRegression() {
        Issue issue = buildOpenIssue(1);
        issue.setStatus(IssueStatus.RESOLVED);
        issue.setResolvedInRelease("1.0.0");
        boolean regressed = issue.recordIssue(Instant.now(), null);
        assertThat(regressed).isTrue();
    }

    @Test
    void recordIssue_openIssue_neverRegresses() {
        Issue issue = buildOpenIssue(1);
        boolean regressed = issue.recordIssue(Instant.now(), "1.0.0");
        assertThat(regressed).isFalse();
        assertThat(issue.isRegression()).isFalse();
    }

    @Test
    void changeStatusIssue_toResolved_setsResolvedInRelease() {
        Issue issue = buildOpenIssue(1);
        issue.setLastRelease("1.0.0");
        issue.changeStatusIssue(IssueStatus.RESOLVED);
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.RESOLVED);
        assertThat(issue.getResolvedInRelease()).isEqualTo("1.0.0");
        assertThat(issue.isRegression()).isFalse();
    }

    @Test
    void changeStatusIssue_toOpen_clearsResolvedInRelease() {
        Issue issue = buildOpenIssue(1);
        issue.setStatus(IssueStatus.RESOLVED);
        issue.setResolvedInRelease("1.0.0");
        issue.changeStatusIssue(IssueStatus.OPEN);
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.OPEN);
        assertThat(issue.getResolvedInRelease()).isNull();
    }

    @Test
    void changeStatusIssue_toIgnored_preservesRelease() {
        Issue issue = buildOpenIssue(1);
        issue.setLastRelease("1.0.0");
        issue.changeStatusIssue(IssueStatus.IGNORED);
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.IGNORED);
        assertThat(issue.getLastRelease()).isEqualTo("1.0.0");
        assertThat(issue.getResolvedInRelease()).isNull();
    }

    private Issue buildOpenIssue(long eventCount) {
        Issue issue = new Issue();
        issue.setId(UUID.randomUUID());
        issue.setProjectId(UUID.randomUUID());
        issue.setFingerprints("fp");
        issue.setType("Error");
        issue.setTitle("Error: msg");
        issue.setStatus(IssueStatus.OPEN);
        issue.setRegression(false);
        issue.setEventCount(eventCount);
        issue.setFirstSeen(Instant.now().minusSeconds(3600));
        issue.setLastSeen(Instant.now().minusSeconds(60));
        return issue;
    }
}
