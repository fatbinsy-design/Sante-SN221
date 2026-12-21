package sn.santesn.api.modules.rendezvous;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static sn.santesn.api.domain.enums.StatutRendezVous.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Règles de la machine d'état du rendez-vous (12 assertions, comme le test de l'API Node). */
class RendezVousTransitionsTest {

    @Test
    @DisplayName("Transitions autorisées")
    void transitionsAutorisees() {
        assertTrue(RendezVousTransitions.canTransition(en_attente, confirme));
        assertTrue(RendezVousTransitions.canTransition(en_attente, annule));
        assertTrue(RendezVousTransitions.canTransition(confirme, paye));
        assertTrue(RendezVousTransitions.canTransition(confirme, annule));
        assertTrue(RendezVousTransitions.canTransition(confirme, termine));
        assertTrue(RendezVousTransitions.canTransition(paye, termine));
    }

    @Test
    @DisplayName("Transitions interdites")
    void transitionsInterdites() {
        assertFalse(RendezVousTransitions.canTransition(en_attente, paye));
        assertFalse(RendezVousTransitions.canTransition(en_attente, termine));
        assertFalse(RendezVousTransitions.canTransition(annule, confirme));
        assertFalse(RendezVousTransitions.canTransition(termine, confirme));
        assertFalse(RendezVousTransitions.canTransition(confirme, en_attente));
    }

    @Test
    @DisplayName("Une transition vers le même statut est interdite")
    void memeStatutInterdit() {
        assertFalse(RendezVousTransitions.canTransition(confirme, confirme));
    }
}
