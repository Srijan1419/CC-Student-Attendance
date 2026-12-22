package com.example.attendance;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.regex.Pattern;

/** A validated check-in request. Pure Java, so it can be tested without AWS. */
public record CheckInRequest(String studentId, String name, Instant timestamp) {

    private static final Pattern STUDENT_ID = Pattern.compile("^[A-Za-z0-9_-]{1,32}$");
    private static final int MAX_NAME_LENGTH = 100;
    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneOffset.UTC);

    /** Validates the parsed JSON body. Throws BadRequestException with a safe message. */
    public static CheckInRequest from(Map<String, Object> body, Instant now) {
        String studentId = requireString(body, "studentId").trim();
        if (!STUDENT_ID.matcher(studentId).matches()) {
            throw new BadRequestException(
                    "studentId must be 1 to 32 characters: letters, digits, underscore or hyphen");
        }

        String name = requireString(body, "name").trim();
        if (name.isEmpty() || name.length() > MAX_NAME_LENGTH) {
            throw new BadRequestException("name must be 1 to " + MAX_NAME_LENGTH + " characters");
        }

        Instant timestamp = now;
        Object rawTimestamp = body.get("timestamp");
        if (rawTimestamp != null) {
            if (!(rawTimestamp instanceof String)) {
                throw new BadRequestException("timestamp must be an ISO-8601 string");
            }
            try {
                timestamp = Instant.parse((String) rawTimestamp);
            } catch (DateTimeParseException e) {
                throw new BadRequestException("timestamp must be ISO-8601, for example 2025-11-12T10:30:00Z");
            }
        }
        return new CheckInRequest(studentId, name, timestamp);
    }

    private static String requireString(Map<String, Object> body, String field) {
        Object value = body.get(field);
        if (!(value instanceof String)) {
            throw new BadRequestException(field + " is required and must be a string");
        }
        return (String) value;
    }

    /** The UTC date, yyyy-MM-dd. */
    public String date() {
        return DATE_FORMATTER.format(timestamp);
    }

    /** One item per student per day: the sort key has no timestamp. */
    public String partitionKey() {
        return "date#" + date();
    }

    public String sortKey() {
        return "student#" + studentId;
    }
}
