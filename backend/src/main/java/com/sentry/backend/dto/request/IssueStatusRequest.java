package com.sentry.backend.dto.request;

import com.sentry.backend.enumeration.IssueStatus;

public record IssueStatusRequest(IssueStatus status) {}
