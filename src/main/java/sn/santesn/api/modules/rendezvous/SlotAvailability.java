package sn.santesn.api.modules.rendezvous;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Calcul des créneaux libres d'un médecin pour une journée (logique pure, testable sans base).
 * La durée d'un créneau est déduite du plus petit écart entre deux créneaux (30 min par défaut).
 */
public final class SlotAvailability {

    private SlotAvailability() {}

    public static final int DEFAULT_SLOT_DURATION_MINUTES = 30;
    public static final List<String> DEFAULT_WEEKDAY_CRENEAUX_HEURES = List.of(
            "09:00", "09:30", "10:00", "10:30", "11:00", "14:00", "14:30", "15:00", "15:30", "16:00");
    private static final Pattern HEURE = Pattern.compile("^([01]\\d|2[0-3]):([0-5]\\d)$");

    public record DayAvailability(boolean available, String reason, List<String> creneaux,
                                  List<String> creneauxDisponibles, boolean heureDemandeeDisponible,
                                  int conflictCount, String creneauReference) {}

    record Slot(String heure, int minutes) {}

    record SlotMatch(String slotHeure, Integer slotStartMinutes, int slotDurationMinutes) {}

    public static Integer parseHeureToMinutes(String heure) {
        if (heure == null) return null;
        Matcher m = HEURE.matcher(heure);
        if (!m.matches()) return null;
        return Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2));
    }

    static List<Slot> parseSlots(List<String> heures) {
        List<Slot> slots = new ArrayList<>();
        for (String h : heures) {
            Integer min = parseHeureToMinutes(h);
            if (min != null) slots.add(new Slot(h, min));
        }
        slots.sort(Comparator.comparingInt(Slot::minutes));
        return slots;
    }

    static int inferSlotDurationMinutes(List<Slot> sorted) {
        int best = Integer.MAX_VALUE;
        for (int i = 1; i < sorted.size(); i++) {
            int diff = sorted.get(i).minutes() - sorted.get(i - 1).minutes();
            if (diff > 0 && diff < best) best = diff;
        }
        return best == Integer.MAX_VALUE ? DEFAULT_SLOT_DURATION_MINUTES : best;
    }

    static SlotMatch resolveRequestedSlot(String heureDemandee, List<Slot> slots) {
        int duration = inferSlotDurationMinutes(slots);
        if (slots.isEmpty()) return new SlotMatch(null, null, duration);
        for (Slot s : slots) {
            if (s.heure().equals(heureDemandee)) return new SlotMatch(s.heure(), s.minutes(), duration);
        }
        Integer requested = parseHeureToMinutes(heureDemandee);
        if (requested == null) return new SlotMatch(null, null, duration);
        Slot candidate = null;
        for (Slot s : slots) {
            if (s.minutes() <= requested) {
                candidate = s;
                continue;
            }
            break;
        }
        if (candidate == null || (requested - candidate.minutes()) >= duration) {
            return new SlotMatch(null, null, duration);
        }
        return new SlotMatch(candidate.heure(), candidate.minutes(), duration);
    }

    private static boolean overlaps(String existing, int start, int end) {
        Integer m = parseHeureToMinutes(existing);
        return m != null && m >= start && m < end;
    }

    public static DayAvailability compute(List<String> creneauxHeures, List<String> existingHeures, String requestedHeure) {
        List<Slot> slots = parseSlots(creneauxHeures);
        int duration = inferSlotDurationMinutes(slots);
        List<String> all = slots.stream().map(Slot::heure).toList();
        List<String> libres = slots.stream()
                .filter(s -> existingHeures.stream().noneMatch(h -> overlaps(h, s.minutes(), s.minutes() + duration)))
                .map(Slot::heure)
                .toList();

        if (requestedHeure == null) {
            return new DayAvailability(!libres.isEmpty(),
                    libres.isEmpty() ? "Aucun créneau actif disponible pour ce jour" : null,
                    all, libres, false, 0, null);
        }
        SlotMatch match = resolveRequestedSlot(requestedHeure, slots);
        boolean heureOk = match.slotHeure() != null;
        if (!heureOk || match.slotStartMinutes() == null) {
            return new DayAvailability(false, "Le médecin n’a pas de créneau actif à cette heure",
                    all, libres, heureOk, 0, match.slotHeure());
        }
        int start = match.slotStartMinutes();
        int end = start + match.slotDurationMinutes();
        int conflicts = (int) existingHeures.stream().filter(h -> overlaps(h, start, end)).count();
        if (conflicts > 0) {
            return new DayAvailability(false, "Le médecin est déjà occupé sur ce créneau",
                    all, libres, true, conflicts, match.slotHeure());
        }
        return new DayAvailability(true, null, all, libres, true, 0, match.slotHeure());
    }
}
