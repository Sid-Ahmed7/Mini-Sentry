package com.sentry.backend.dto.request;

import java.util.List;
import java.util.UUID;

import com.sentry.backend.enumeration.IssueStatus;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record BulkStatusRequest(@NotEmpty List<UUID> ids, @NotNull IssueStatus status) {}