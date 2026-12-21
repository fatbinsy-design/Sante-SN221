package sn.santesn.api.modules.rendezvous;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import sn.santesn.api.modules.rendezvous.SlotAvailability.DayAvailability;

class SlotAvailabilityTest {

    private static final List<String> SLOTS = List.of("09:00", "09:30", "10:00", "10:30");

    @Test
    @DisplayName("Sans rendez-vous existant, tous les créneaux sont libres")
    void tousLibres() {
        DayAvailability d = SlotAvailability.compute(SLOTS, List.of(), null);
        assertTrue(d.available());
        assertEquals(SLOTS, d.creneauxDisponibles());
    }

    @Test
    @DisplayName("Un rendez-vous existant occupe son créneau de 30 minutes")
    void creneauOccupe() {
        DayAvailability d = SlotAvailability.compute(SLOTS, List.of("09:30"), "09:30");
        assertFalse(d.available());
        assertEquals(1, d.conflictCount());
        assertEquals("Le médecin est déjà occupé sur ce créneau", d.reason());
        assertEquals(List.of("09:00", "10:00", "10:30"), d.creneauxDisponibles());
    }

    @Test
    @DisplayName("Une heure à l'intérieur d'un créneau est rattachée à ce créneau")
    void heureDansCreneau() {
        DayAvailability d = SlotAvailability.compute(SLOTS, List.of(), "10:15");
        assertTrue(d.available());
        assertEquals("10:00", d.creneauReference());
    }

    @Test
    @DisplayName("Une heure hors des créneaux du médecin est refusée")
    void heureHorsCreneau() {
        DayAvailability d = SlotAvailability.compute(SLOTS, List.of(), "14:00");
        assertFalse(d.available());
        assertFalse(d.heureDemandeeDisponible());
    }

    @Test
    @DisplayName("La durée d'un créneau est déduite du plus petit écart (ici 60 min)")
    void dureeDeduite() {
        DayAvailability d = SlotAvailability.compute(List.of("08:00", "09:00"), List.of("08:45"), "08:00");
        assertFalse(d.available());
    }

    @Test
    @DisplayName("Aucun créneau configuré : journée indisponible")
    void aucunCreneau() {
        DayAvailability d = SlotAvailability.compute(List.of(), List.of(), null);
        assertFalse(d.available());
        assertEquals("Aucun créneau actif disponible pour ce jour", d.reason());
    }

    @Test
    @DisplayName("Format d'heure invalide")
    void formatInvalide() {
        assertNull(SlotAvailability.parseHeureToMinutes("25:00"));
        assertEquals(570, SlotAvailability.parseHeureToMinutes("09:30"));
    }
}
