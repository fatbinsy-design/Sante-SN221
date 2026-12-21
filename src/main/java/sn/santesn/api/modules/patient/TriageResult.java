package sn.santesn.api.modules.patient;

import java.util.List;

/** Résultat d'une pré-évaluation (IA ou règles locales de secours). */
public record TriageResult(String niveau, boolean urgent, String specialiteConseillee, List<String> recommandations,
                           List<String> redFlags, boolean needsHumanReview, String orientation, String aiModel) {

    public static final List<String> NIVEAUX = List.of("faible", "modere", "eleve");
    public static final List<String> ORIENTATIONS = List.of("auto_soin", "rendez_vous", "urgence", "revue_humaine");
}
