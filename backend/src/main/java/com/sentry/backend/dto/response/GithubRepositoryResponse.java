package com.sentry.backend.dto.response;

public record GithubRepositoryResponse(String fullName, String htmlUrl, boolean privateRepository, String description,String updatedAt) {}
