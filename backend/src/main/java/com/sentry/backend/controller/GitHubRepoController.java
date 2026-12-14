package com.sentry.backend.controller;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.context.MessageSource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import com.sentry.backend.common.CurrentLocale;
import com.sentry.backend.constants.CommonConstants;
import com.sentry.backend.dto.request.LinkReposiotryRequest;
import com.sentry.backend.dto.response.GithubRepositoryResponse;
import com.sentry.backend.dto.response.ProjectResponse;
import com.sentry.backend.entities.Project;
import com.sentry.backend.exceptions.ApiException;
import com.sentry.backend.mapping.ProjectMapper;
import com.sentry.backend.repository.MemberRepository;
import com.sentry.backend.repository.ProjectRepository;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/github")
public class GitHubRepoController {

    private final MemberRepository memberRepository;
    private final ProjectRepository projectRepository;
    private final MessageSource messageSource;
    private final RestTemplate restTemplate = new RestTemplate();

    public GitHubRepoController(MemberRepository memberRepository, ProjectRepository projectRepository, MessageSource messageSource) {
        this.memberRepository = memberRepository;
        this.projectRepository = projectRepository;
        this.messageSource = messageSource;
    }

    @SuppressWarnings("unchecked")
    @GetMapping("/repositories")
    public List<GithubRepositoryResponse> listRepository(@AuthenticationPrincipal OAuth2User user, @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "100") int perPage) {

        if (user == null) {
            throw new ApiException(HttpStatus.CONFLICT, messageSource.getMessage("github.notConnected", null, CurrentLocale.getCurrentLocale()));
        }

        String accessToken = resolveToken(user);

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        headers.set("Accept", "application/vnd.github+json");

        int safePage = Math.max(1, Math.min(page, CommonConstants.GITHUB_REPOS_MAX_PAGE));
        int safePerPage = Math.max(1, Math.min(perPage, CommonConstants.GITHUB_REPOS_MAX_PER_PAGE));
        String url = "https://api.github.com/user/repos?sort=updated&per_page=" + safePerPage + "&page=" + safePage;

        ResponseEntity<List<Map<String, Object>>> response;
        try {
            response = restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers), (Class<List<Map<String, Object>>>) (Class<?>) List.class);
        } catch (RestClientException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, messageSource.getMessage("github.unavailable", null, CurrentLocale.getCurrentLocale()));
        }
        List<Map<String, Object>> body = response.getBody() == null ? List.of() : response.getBody();

        return body.stream().map(repo -> new GithubRepositoryResponse(
            String.valueOf(repo.get("full_name")),
            String.valueOf(repo.get("html_url")),
            Boolean.TRUE.equals(repo.get("private")),
            repo.get("description") == null ? null : String.valueOf(repo.get("description")),
            repo.get("updated_at") == null ? null : String.valueOf(repo.get("updated_at"))
        )).toList();
    }

    @PatchMapping("/projects/{id}/repository")
    public ProjectResponse linkRepository(@PathVariable UUID id, @Valid @RequestBody LinkReposiotryRequest linkRepository) {

        if (!linkRepository.isConsistent()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, messageSource.getMessage("github.invalidRepository", null, CurrentLocale.getCurrentLocale()));
        }
        Project project = findProject(id);
        project.setRepositoryName(linkRepository.repositoryName());
        project.setRepositoryUrl(linkRepository.repositoryUrl());
        return ProjectMapper.toResponse(projectRepository.save(project));
    }

    @DeleteMapping("/projects/{id}/repo")
    public ProjectResponse unlinkRepository(@PathVariable UUID id) {
        Project project = findProject(id);
        project.setRepositoryName(null);
        project.setRepositoryUrl(null);
        return ProjectMapper.toResponse(projectRepository.save(project));
    }

    private Project findProject(UUID id) {
        return projectRepository.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, messageSource.getMessage("project.notFound", null, CurrentLocale.getCurrentLocale())));
    }

    private String resolveToken(OAuth2User user) {
        String githubId = String.valueOf(user.getAttribute("id"));
        return memberRepository.findByGithubId(githubId).map(member -> member.getGithubAccessToken()).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED,messageSource.getMessage("github.tokenNotFound", null, CurrentLocale.getCurrentLocale())));
    }
}
