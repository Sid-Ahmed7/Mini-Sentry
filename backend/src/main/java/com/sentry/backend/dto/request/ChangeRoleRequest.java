package com.sentry.backend.dto.request;

import com.sentry.backend.enumeration.Roles;

import jakarta.validation.constraints.NotNull;

public record ChangeRoleRequest(@NotNull Roles role) {}
