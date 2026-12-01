package com.sentry.backend.controller;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.sentry.backend.common.CurrentLocale;
import com.sentry.backend.constants.CommonConstants;
import com.sentry.backend.dto.request.CreateProjectRequest;
import com.sentry.backend.dto.response.CreatedProjectResponse;
import com.sentry.backend.dto.response.ProjectResponse;
import com.sentry.backend.entities.Project;
import com.sentry.backend.exceptions.ApiException;
import com.sentry.backend.repository.ProjectRepository;
import com.sentry.backend.security.Secrets;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectRepository projectRepository;
    private final MessageSource messageSource;

    public ProjectController(ProjectRepository projectRepository, MessageSource messageSource) {
        this.projectRepository = projectRepository;
        this.messageSource = messageSource;
    }

    @GetMapping
    public List<ProjectResponse> list() {
        return projectRepository.findAllByOrderByCreatedAtAsc().stream().map(project -> new ProjectResponse(project.getId(), project.getName(), project.getPublicKey(), project.getAllOrigins(), project.getCreatedAt())).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreatedProjectResponse create(@Valid @RequestBody CreateProjectRequest projectRequest) {
        
        if (projectRepository.count() >= CommonConstants.MAX_PROJECTS) {
            throw new ApiException(HttpStatus.CONFLICT, messageSource.getMessage("project.tooManyProjects", null, CurrentLocale.getCurrentLocale()));
        }

        List<String> origins = projectRequest.allowedOrigins() == null ? List.of() : projectRequest.allowedOrigins().stream().map(String::trim).filter(value -> !value.isEmpty()).toList();
        
        for (String origin : origins) {
            if (!CommonConstants.ORIGIN.matcher(origin).matches()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, messageSource.getMessage("project.invalidOrigin", null, CurrentLocale.getCurrentLocale()));
            }
        }
        String uploadToken = Secrets.randomHex(32);
        Project saved = projectRepository.save(new Project(null, projectRequest.name().trim(), Secrets.randomHex(24), Secrets.sha256Hex(uploadToken), String.join(",", origins), Instant.now(), null, null));
        ProjectResponse projectResponse = new ProjectResponse(saved.getId(), saved.getName(), saved.getPublicKey(), saved.getAllOrigins(), saved.getCreatedAt());
        return new CreatedProjectResponse(projectResponse, uploadToken);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        if (!projectRepository.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, messageSource.getMessage("project.notFound", null, CurrentLocale.getCurrentLocale()));
        }
        projectRepository.deleteById(id);
    }
}
