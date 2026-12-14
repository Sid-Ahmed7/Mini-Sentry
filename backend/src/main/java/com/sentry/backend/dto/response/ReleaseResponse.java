package com.sentry.backend.dto.response;

import java.time.Instant;

public record ReleaseResponse(String release,long events,long issues,long newIssues,Instant firstSeen,Instant lastSeen) {}