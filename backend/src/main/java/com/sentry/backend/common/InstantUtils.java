package com.sentry.backend.common;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;

public final class InstantUtils {

    private InstantUtils() {}

    public static Instant fromDbValue(Object value) {
        if (value instanceof Instant instant) {
            return instant;
        }
        if (value instanceof Timestamp timestamp) {
            return timestamp.toInstant();
        }
        if (value instanceof OffsetDateTime offsetDateTime) {
            return offsetDateTime.toInstant();
        }
        throw new IllegalStateException("Unexpected date type: " + value.getClass().getName());
    }
}
