package sn.santesn.api.modules.patient;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Triage de secours (sans IA) : vérifie les orientations sur des cas représentatifs. */
class TriageFallbackTest {

    private static final List<String> SPECIALITES = List.of("Cardiologie", "Dermatologie", "Generaliste", "Medecine Generale");
    private static final TriageFallback.Profile SANS_ANTECEDENT = new TriageFallback.Profile(false, false, false);

    @Test
    @DisplayName("Douleur thoracique : urgence, niveau élevé, revue humaine")
    void douleurThoracique() {
        TriageResult r = TriageFallback.evaluate(SANS_ANTECEDENT,
                Map.of("q1", "Douleur thoracique", "q3", "6"), null, SPECIALITES);
        assertTrue(r.urgent());
        assertEquals("urgence", r.orientation());
        assertEquals("eleve", r.niveau());
        assertTrue(r.needsHumanReview());
        assertEquals("Cardiologie", r.specialiteConseillee());
        assertFalse(r.redFlags().isEmpty());
    }

    @Test
    @DisplayName("Symptôme léger : pas d'urgence, recommandation de base présente")
    void symptomeLeger() {
        TriageResult r = TriageFallback.evaluate(SANS_ANTECEDENT,
                Map.of("q1", "Mal de tete", "q3", "2", "q7", "Non"), null, SPECIALITES);
        assertFalse(r.urgent());
        assertNotEquals("urgence", r.orientation());
        assertTrue(r.recommandations().contains("Cette pre-evaluation ne remplace pas un avis medical professionnel."));
        assertEquals(TriageFallback.MODEL, r.aiModel());
    }

    @Test
    @DisplayName("Fièvre élevée : cas urgent")
    void fievreElevee() {
        TriageResult r = TriageFallback.evaluate(SANS_ANTECEDENT,
                Map.of("q1", "Fievre", "q3", "5", "q7", "Oui, elevee"), null, SPECIALITES);
        assertTrue(r.urgent());
        assertTrue(r.redFlags().contains("Fievre elevee rapportee"));
    }

    @Test
    @DisplayName("Patient à risque avec intensité moyenne : revue humaine demandée")
    void patientARisque() {
        TriageResult r = TriageFallback.evaluate(new TriageFallback.Profile(true, false, false),
                Map.of("q1", "Fatigue", "q3", "5"), null, SPECIALITES);
        assertTrue(r.needsHumanReview());
        assertEquals("modere", r.niveau());
    }

    @Test
    @DisplayName("Les réponses multiples (listes) sont prises en compte")
    void reponsesMultiples() {
        TriageResult r = TriageFallback.evaluate(SANS_ANTECEDENT,
                Map.of("q1", "Autre", "q3", "3", "q8", List.of("Toux")), null, SPECIALITES);
        assertTrue(r.redFlags().contains("Gene respiratoire ou symptomes respiratoires rapportes"));
    }
}
