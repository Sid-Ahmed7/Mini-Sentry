package com.sentry.backend.dto.request;

import com.sentry.backend.constants.CommonConstants;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record LinkReposiotryRequest(
        @NotBlank @Size(max = 200) @Pattern(regexp = CommonConstants.GITHUB_REPO_NAME_PATTERN) String repositoryName,
        @NotBlank @Size(max = 300) @Pattern(regexp = CommonConstants.GITHUB_REPO_URL_PATTERN) String repositoryUrl) {

    public boolean isConsistent() {
        return repositoryUrl.equalsIgnoreCase("https://github.com/" + repositoryName);
    }
}