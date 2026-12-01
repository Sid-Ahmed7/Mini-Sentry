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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;

import com.sentry.backend.common.CurrentLocale;
import com.sentry.backend.dto.request.LinkReposiotryRequest;
import com.sentry.backend.entities.Project;
import com.sentry.backend.exceptions.ApiException;
import com.sentry.backend.repository.MemberRepository;
import com.sentry.backend.repository.ProjectRepository;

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
    @GetMapping("/repos")
    public ResponseEntity<List<Map<String, Object>>> listRepository(@AuthenticationPrincipal OAuth2User user, @RequestParam(defaultValue = "1")  int page, @RequestParam(defaultValue = "30") int perPage) {

        String accessToken = resolveToken(user);

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        headers.set("Accept", "application/vnd.github+json");

        String url = "https://api.github.com/user/repos?sort=updated" + "&per_page=" + perPage + "&page=" + page;

        ResponseEntity<List<Map<String, Object>>> response = restTemplate.exchange(url, HttpMethod.GET, new HttpEntity<>(headers), (Class<List<Map<String, Object>>>) (Class<?>) List.class);

        return ResponseEntity.ok(response.getBody());
    }

    @PatchMapping("/projects/{id}/repo")
    public ResponseEntity<Project> linkRepository(@PathVariable UUID id, @RequestBody LinkReposiotryRequest linkRepository) {

        Project project = projectRepository.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, messageSource.getMessage("project.notFound", null, CurrentLocale.getCurrentLocale())));

        project.setRepositoryName(linkRepository.repositoryName());
        project.setRepositoryUrl(linkRepository.repositoryUrl());
        return ResponseEntity.ok(projectRepository.save(project));
    }


    private String resolveToken(OAuth2User user) {
        String githubId = String.valueOf(user.getAttribute("id"));
        return memberRepository.findByGithubId(githubId).map(member -> member.getGithubAccessToken()).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED,messageSource.getMessage("github.tokenNotFound", null, CurrentLocale.getCurrentLocale())));
    }
}
