package sn.santesn.api.common;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class DatesTest {

    @Test
    void lectureDesFormatsCourants() {
        assertEquals(Instant.parse("2026-12-01T00:00:00Z"), Dates.parseOrNull("2026-12-01"));
        assertEquals(Instant.parse("2026-12-01T10:30:00Z"), Dates.parseOrNull("2026-12-01T10:30:00.000Z"));
        assertNull(Dates.parseOrNull("pas une date"));
        assertNull(Dates.parseOrNull(""));
    }

    @Test
    void jourDeLaSemaineFormatJavascript() {
        assertEquals(0, Dates.utcJsDay(Instant.parse("2026-11-15T12:00:00Z"))); // dimanche
        assertEquals(1, Dates.utcJsDay(Instant.parse("2026-11-16T12:00:00Z"))); // lundi
    }
}
