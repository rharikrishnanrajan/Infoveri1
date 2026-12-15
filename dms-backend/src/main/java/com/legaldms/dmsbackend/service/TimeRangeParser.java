package com.legaldms.dmsbackend.service;

import com.legaldms.dmsbackend.web.ApiException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Parses optional date/time filter parameters. Accepts ISO instants,
 * offset date-times, local date-times (UTC) and plain dates (start or end of
 * day in UTC).
 */
public final class TimeRangeParser {

    private TimeRangeParser() {
    }

    public static Instant parseStart(String raw) {
        return parse(raw, false);
    }

    public static Instant parseEnd(String raw) {
        return parse(raw, true);
    }

    private static Instant parse(String raw, boolean endOfDay) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.trim();
        try {
            return Instant.parse(value);
        } catch (RuntimeException ignored) {
            // try next format
        }
        try {
            return OffsetDateTime.parse(value).toInstant();
        } catch (RuntimeException ignored) {
            // try next format
        }
        try {
            return LocalDateTime.parse(value).toInstant(ZoneOffset.UTC);
        } catch (RuntimeException ignored) {
            // try next format
        }
        try {
            LocalDate date = LocalDate.parse(value);
            Instant start = date.atStartOfDay(ZoneOffset.UTC).toInstant();
            return endOfDay ? start.plusSeconds(24 * 60 * 60).minusNanos(1) : start;
        } catch (RuntimeException ignored) {
            throw ApiException.badRequest("Invalid date/time value: " + raw);
        }
    }
}
