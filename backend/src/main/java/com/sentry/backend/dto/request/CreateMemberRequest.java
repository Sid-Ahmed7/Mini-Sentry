package com.sentry.backend.dto.request;

import com.sentry.backend.enumeration.Roles;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateMemberRequest(
    @NotBlank @Size(min = 3, max = 50) String username,
    @NotBlank @Size(min = 12, max = 100) String password,
    Roles role
) {}

