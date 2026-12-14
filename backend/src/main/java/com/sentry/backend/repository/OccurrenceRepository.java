package com.sentry.backend.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sentry.backend.entities.Occurrence;

public interface OccurrenceRepository extends JpaRepository<Occurrence, UUID> {
    List<Occurrence> findTop20ByIssueIdOrderByReceivedAtDesc(UUID issueId);

    @Modifying
    @Query("DELETE FROM Occurrence e WHERE e.receivedAt < :cutoff")
    Integer deleteOlderThan(@Param("cutoff") Instant cutoff);

@Query(value = "SELECT date_trunc('hour', received_at) as bucket, count(*) as total FROM occurrence WHERE issue_id = :issueId AND received_at > now() - interval '24 hours' GROUP BY 1 ORDER BY 1", nativeQuery = true)
    List<Object[]> hourlyCounts(@Param("issueId") UUID issueId);

    @Query(value = "SELECT o.issue_id, date_trunc('minute', o.received_at) AS minute, count(*) AS total FROM occurrence o JOIN issue i ON i.id = o.issue_id WHERE i.project_id = :projectId AND o.received_at >= :from AND o.received_at < :to GROUP BY o.issue_id, date_trunc('minute', o.received_at)", nativeQuery = true)
    List<Object[]> countsPerIssueAndMinute(@Param("projectId") UUID projectId, @Param("from") Instant from, @Param("to") Instant to);

    @Query(value = """
        SELECT r.app_release, r.events, r.issues, COALESCE(n.new_issues, 0), r.first_seen, r.last_seen
        FROM (
            SELECT o.app_release, count(*) AS events, count(DISTINCT o.issue_id) AS issues,
                   min(o.received_at) AS first_seen, max(o.received_at) AS last_seen
            FROM occurrence o JOIN issue i ON i.id = o.issue_id
            WHERE i.project_id = :projectId AND o.app_release IS NOT NULL
            GROUP BY o.app_release
        ) r
        LEFT JOIN (
            SELECT f.app_release, count(*) AS new_issues
            FROM (
                SELECT DISTINCT ON (o.issue_id) o.issue_id, o.app_release
                FROM occurrence o JOIN issue i ON i.id = o.issue_id
                WHERE i.project_id = :projectId
                ORDER BY o.issue_id, o.received_at
            ) f
            GROUP BY f.app_release
        ) n ON n.app_release = r.app_release
        ORDER BY r.first_seen DESC
        LIMIT 50
        """, nativeQuery = true)
    List<Object[]> releaseStats(@Param("projectId") UUID projectId);
}
