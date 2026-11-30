package com.sentry.backend.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProjectResponse(
        UUID id,
        String name,
        String publicKey,
        List<String> allowedOrigins,
        Instant createdAt) {
}
