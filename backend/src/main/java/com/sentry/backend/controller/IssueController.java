package com.sentry.backend.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.context.MessageSource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sentry.backend.common.CurrentLocale;
import com.sentry.backend.common.InstantUtils;
import static com.sentry.backend.constants.CommonConstants.MAX_BULK;
import com.sentry.backend.constants.CommonConstants;
import com.sentry.backend.dto.request.BulkStatusRequest;
import com.sentry.backend.dto.request.IssueStatusRequest;
import com.sentry.backend.dto.response.HourlyCountResponse;
import com.sentry.backend.dto.response.IssueDetailResponse;
import com.sentry.backend.dto.response.IssueResponse;
import com.sentry.backend.entities.Issue;
import com.sentry.backend.entities.Occurrence;
import com.sentry.backend.enumeration.IssueStatus;
import com.sentry.backend.exceptions.ApiException;
import com.sentry.backend.mapping.IssueMapper;
import com.sentry.backend.repository.IssueRepository;
import com.sentry.backend.repository.OccurrenceRepository;
import com.sentry.backend.repository.ProjectRepository;

import jakarta.persistence.criteria.Predicate;
import jakarta.validation.Valid;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

@RestController
@RequestMapping("/api")
public class IssueController {

    private final IssueRepository issueRepository;
    private final OccurrenceRepository occurrenceRepository;
    private final ProjectRepository projectRepository;
    private final MessageSource messageSource;
    private final JsonMapper mapper;

    public IssueController(IssueRepository issueRepository, OccurrenceRepository occurrenceRepository, ProjectRepository projectRepository, MessageSource messageSource, JsonMapper mapper) {
        this.issueRepository = issueRepository;
        this.occurrenceRepository = occurrenceRepository;
        this.projectRepository = projectRepository;
        this.messageSource = messageSource;
        this.mapper = mapper;
    }

    @GetMapping("/projects/{projectId}/issues")
    public List<IssueResponse> listAllIssues(@PathVariable UUID projectId, @RequestParam(defaultValue = "OPEN") String type, @RequestParam(defaultValue = "0") int page, @RequestParam(required = false) String q, @RequestParam(required = false) String release, @RequestParam(defaultValue = "lastSeen") String sort) {
        if (!projectRepository.existsById(projectId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, messageSource.getMessage("issue.projectNotFound", null, CurrentLocale.getCurrentLocale()));
        }

        if (!List.of("OPEN", "RESOLVED", "IGNORED", "REGRESSION", "ALL").contains(type) || !CommonConstants.SORTABLE_FIELDS.contains(sort)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, messageSource.getMessage("issue.typeNotExist", null, CurrentLocale.getCurrentLocale()));
        }

        String search = q == null || q.isBlank() ? null : "%" + escapeLike(q.trim().toLowerCase()) + "%";
        String releaseFilter = release == null || release.isBlank() ? null : release.trim();

        Specification<Issue> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("projectId"), projectId));
            switch (type) {
                case "OPEN" -> predicates.add(cb.equal(root.get("status"), IssueStatus.OPEN));
                case "RESOLVED" -> predicates.add(cb.equal(root.get("status"), IssueStatus.RESOLVED));
                case "IGNORED" -> predicates.add(cb.equal(root.get("status"), IssueStatus.IGNORED));
                case "REGRESSION" -> {
                    predicates.add(cb.equal(root.get("status"), IssueStatus.OPEN));
                    predicates.add(cb.isTrue(root.get("regression")));
                }
                default -> { }
            }
            if (search != null) {
                predicates.add(cb.like(cb.lower(root.get("title")), search, '\\'));
            }
            if (releaseFilter != null) {
                predicates.add(cb.equal(root.get("lastRelease"), releaseFilter));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        PageRequest pageable = PageRequest.of(Math.max(0, Math.min(page, 1000)), CommonConstants.MAX_PAGE_SIZE, Sort.by(sort).descending());
        return issueRepository.findAll(spec, pageable).map(IssueMapper::toResponse).toList();
    }

    @GetMapping("/issues/{id}")
    public IssueDetailResponse detail(@PathVariable UUID id) {
        Issue issue = find(id);
        List<JsonNode> latest = occurrenceRepository.findTop20ByIssueIdOrderByReceivedAtDesc(id).stream().map(this::eventJson).toList();
        List<HourlyCountResponse> hourly = occurrenceRepository.hourlyCounts(id).stream().map(res -> new HourlyCountResponse(InstantUtils.fromDbValue(res[0]), ((Number) res[1]).longValue())).toList();
        return new IssueDetailResponse(IssueMapper.toResponse(issue), latest, hourly);
    }
      @PatchMapping("/projects/{projectId}/issues/status")
    public List<IssueResponse> changeStatusBulk(@PathVariable UUID projectId, @Valid @RequestBody BulkStatusRequest request) {
        if (request.ids().size() > MAX_BULK) {
            throw new ApiException(HttpStatus.BAD_REQUEST, messageSource.getMessage("issue.bulk.invalid", null, CurrentLocale.getCurrentLocale()));
        }
        List<Issue> issues = issueRepository.findAllById(request.ids()).stream()
            .filter(issue -> issue.getProjectId().equals(projectId))   // jamais d'issue d'un autre projet
            .toList();
        issues.forEach(issue -> issue.changeStatusIssue(request.status()));
        return issueRepository.saveAll(issues).stream().map(IssueMapper::toResponse).toList();
    }

    @PatchMapping("/issues/{id}/status")
    public IssueResponse changeStatus(@PathVariable UUID id, @RequestBody IssueStatusRequest issueStatus) {
        if (issueStatus == null || issueStatus.status() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, messageSource.getMessage("issue.invalidRequest", null, CurrentLocale.getCurrentLocale()));
        }
        Issue issue = find(id);
        issue.changeStatusIssue(issueStatus.status());
        return IssueMapper.toResponse(issueRepository.save(issue));
    }

    private Issue find(UUID id) {
        return issueRepository.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, messageSource.getMessage("issue.notFound", null, CurrentLocale.getCurrentLocale())));
    }

    private JsonNode eventJson(Occurrence event) {
        try {
            ObjectNode node = (ObjectNode) mapper.readTree(event.getPayload());
            node.put("receivedAt", event.getReceivedAt().toString());
            return node;
        } catch (JacksonException | ClassCastException ex) {
            throw new IllegalStateException(messageSource.getMessage("issue.unreadableEvent", null, CurrentLocale.getCurrentLocale()), ex);
        }
    }

        private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

}
