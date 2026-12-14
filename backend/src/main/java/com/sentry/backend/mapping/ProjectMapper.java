package com.sentry.backend.mapping;

import com.sentry.backend.dto.response.ProjectResponse;
import com.sentry.backend.entities.Project;

import lombok.NoArgsConstructor;

@NoArgsConstructor
public final class ProjectMapper {

    public static ProjectResponse toResponse(Project project) {
        return new ProjectResponse(project.getId(), project.getName(), project.getPublicKey(),project.getAllOrigins(), project.getCreatedAt(), project.getRepositoryName(), project.getRepositoryUrl());
    }
}