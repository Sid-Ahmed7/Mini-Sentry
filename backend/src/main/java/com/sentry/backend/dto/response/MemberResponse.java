package com.sentry.backend.dto.response;

import java.time.Instant;
import java.util.UUID;

public record MemberResponse(UUID id, String username, String role, boolean enabled, Instant createdAt,String githubLogin) {}
