package com.example.attendance;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CheckInRequestTest {

    private static final Instant NOW = Instant.parse("2025-11-12T10:30:00Z");

    private static Map<String, Object> body(Object studentId, Object name) {
        Map<String, Object> m = new HashMap<>();
        m.put("studentId", studentId);
        m.put("name", name);
        return m;
    }

    @Test
    void validRequestUsesNowAndBuildsOneKeyPerStudentPerDay() {
        CheckInRequest r = CheckInRequest.from(body("S001", "Alice Smith"), NOW);
        assertEquals("date#2025-11-12", r.partitionKey());
        assertEquals("student#S001", r.sortKey());
        assertEquals(NOW, r.timestamp());
    }

    @Test
    void sameStudentTwiceOnOneDayGetsTheSameKeyEvenWithDifferentTimes() {
        Map<String, Object> morning = body("S001", "Alice");
        morning.put("timestamp", "2025-11-12T08:00:00Z");
        Map<String, Object> evening = body("S001", "Alice");
        evening.put("timestamp", "2025-11-12T17:45:00Z");
        CheckInRequest a = CheckInRequest.from(morning, NOW);
        CheckInRequest b = CheckInRequest.from(evening, NOW);
        assertEquals(a.partitionKey(), b.partitionKey());
        assertEquals(a.sortKey(), b.sortKey());
    }

    @Test
    void sameStudentOnDifferentDaysGetsDifferentKeys() {
        Map<String, Object> day2 = body("S001", "Alice");
        day2.put("timestamp", "2025-11-13T08:00:00Z");
        assertNotEquals(CheckInRequest.from(body("S001", "Alice"), NOW).partitionKey(),
                CheckInRequest.from(day2, NOW).partitionKey());
    }

    @Test
    void missingOrNonStringFieldsAreRejected() {
        assertThrows(BadRequestException.class, () -> CheckInRequest.from(new HashMap<>(), NOW));
        assertThrows(BadRequestException.class, () -> CheckInRequest.from(body(123, "Alice"), NOW));
        assertThrows(BadRequestException.class, () -> CheckInRequest.from(body("S001", null), NOW));
        assertThrows(BadRequestException.class, () -> CheckInRequest.from(body("S001", 42), NOW));
    }

    @Test
    void badStudentIdsAreRejected() {
        for (String id : new String[] {"", "   ", "a b", "S#001", "<script>", "x".repeat(33)}) {
            assertThrows(BadRequestException.class, () -> CheckInRequest.from(body(id, "Alice"), NOW), id);
        }
    }

    @Test
    void blankOrTooLongNameIsRejected() {
        assertThrows(BadRequestException.class, () -> CheckInRequest.from(body("S001", "   "), NOW));
        assertThrows(BadRequestException.class, () -> CheckInRequest.from(body("S001", "n".repeat(101)), NOW));
    }

    @Test
    void badTimestampsAreRejected() {
        Map<String, Object> notDate = body("S001", "Alice");
        notDate.put("timestamp", "yesterday");
        assertThrows(BadRequestException.class, () -> CheckInRequest.from(notDate, NOW));
        Map<String, Object> notString = body("S001", "Alice");
        notString.put("timestamp", 1731407400);
        assertThrows(BadRequestException.class, () -> CheckInRequest.from(notString, NOW));
    }
}
