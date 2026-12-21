package sn.santesn.api.common;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;

/** Lecture des dates envoyées par le frontend (même tolérance que "new Date(...)" en JavaScript, fuseau UTC). */
public final class Dates {

    private Dates() {}

    /** @return la date, ou null si la valeur est vide ou invalide. */
    public static Instant parseOrNull(Object raw) {
        if (raw == null) return null;
        if (raw instanceof Instant i) return i;
        if (raw instanceof Number n) return Instant.ofEpochMilli(n.longValue());
        String s = raw.toString().trim();
        if (s.isEmpty()) return null;
        try { return Instant.parse(s); } catch (DateTimeParseException ignored) { }
        try { return OffsetDateTime.parse(s).toInstant(); } catch (DateTimeParseException ignored) { }
        try { return ZonedDateTime.parse(s).toInstant(); } catch (DateTimeParseException ignored) { }
        try { return LocalDateTime.parse(s).toInstant(ZoneOffset.UTC); } catch (DateTimeParseException ignored) { }
        try { return LocalDate.parse(s.length() > 10 ? s.substring(0, 10) : s).atStartOfDay(ZoneOffset.UTC).toInstant(); } catch (DateTimeParseException ignored) { }
        return null;
    }

    public static Instant parseRequired(Object raw, String errorMessage) {
        Instant i = parseOrNull(raw);
        if (i == null) throw AppException.badRequest(errorMessage);
        return i;
    }

    public static LocalDate utcDate(Instant i) {
        return i.atZone(ZoneOffset.UTC).toLocalDate();
    }

    public static Instant startOfUtcDay(Instant i) {
        return utcDate(i).atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    public static Instant endOfUtcDay(Instant i) {
        return utcDate(i).plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().minusMillis(1);
    }

    /** Jour de la semaine au format JavaScript getUTCDay() : 0 = dimanche ... 6 = samedi. */
    public static int utcJsDay(Instant i) {
        return utcDate(i).getDayOfWeek().getValue() % 7;
    }

    /** Format "YYYY-MM-DD". */
    public static String isoDate(Instant i) {
        return i == null ? null : utcDate(i).toString();
    }
}
