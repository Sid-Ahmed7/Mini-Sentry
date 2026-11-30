package com.sentry.backend.dto.request;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateProjectRequest(
        @NotBlank @Size(max = 80) String name,
        @Size(max = 10) List<@Size(max = 200) String> allowedOrigins) {
}
