package com.sentry.backend.dto.response;

import java.time.Instant;

public record HourlyCountResponse(Instant hour, long count) {}
