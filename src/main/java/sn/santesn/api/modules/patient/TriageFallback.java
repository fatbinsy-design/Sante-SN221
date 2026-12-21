package sn.santesn.api.modules.patient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Triage de secours par règles (utilisé si l'API OpenAI est indisponible ou non configurée).
 * Questionnaire : q1 symptôme, q2 durée, q3 intensité 0-10, q4 antécédents, q7 fièvre, q8 symptômes associés.
 */
public final class TriageFallback {

    public static final String MODEL = "triage-fallback-local";

    private TriageFallback() {}

    public record Profile(boolean diabete, boolean hypertension, boolean hepatite) {}

    public static TriageResult evaluate(Profile profile, Map<String, Object> responses, String contexteLibre, List<String> available) {
        String symptom = TriageText.responseString(responses, "q1");
        String duration = TriageText.responseString(responses, "q2");
        int intensity;
        try {
            String raw = TriageText.responseString(responses, "q3").replaceAll("^\\s*(-?\\d+).*$", "$1");
            intensity = Math.min(10, Math.max(0, Integer.parseInt(raw.isEmpty() ? "0" : raw)));
        } catch (NumberFormatException e) {
            intensity = 0;
        }
        List<String> antecedents = TriageText.responseArray(responses, "q4");
        String fever = TriageText.responseString(responses, "q7");
        List<String> associated = TriageText.responseArray(responses, "q8");
        String free = contexteLibre == null ? "" : contexteLibre.trim();

        List<String> parts = new ArrayList<>(List.of(symptom, duration, fever, free));
        parts.addAll(antecedents);
        parts.addAll(associated);
        String text = TriageText.normalize(String.join(" ", parts));

        boolean respiratory = has(text, "problemes respiratoires", "difficulte respiratoire", "essoufflement", "respiration")
                || associated.stream().anyMatch(a -> TriageText.normalize(a).equals("toux"));
        boolean digestive = has(text, "problemes digestifs", "nausees", "vomissements", "diarrhee", "douleur abdominale");
        boolean skin = has(text, "problemes de peau", "eruption", "demangeaison", "peau");
        boolean chestPain = has(text, "douleur thoracique", "douleur poitrine", "oppression thoracique", "poitrine");
        boolean neuro = has(text, "perte de connaissance", "convulsion", "paralysie", "confusion");
        boolean bleeding = has(text, "saignement abondant", "hemorragie", "saignement");
        boolean highFever = TriageText.normalize(fever).contains("elevee");
        boolean moderateFever = TriageText.normalize(fever).contains("moderee");
        boolean riskProfile = profile.diabete() || profile.hypertension() || profile.hepatite()
                || antecedents.stream().anyMatch(a -> List.of("diabete", "hypertension", "maladies cardiaques", "maladies chroniques")
                .contains(TriageText.normalize(a)));
        boolean longDuration = has(text, "plus d'un mois", "plus d un mois", "2 a 4 semaines");

        List<String> redFlags = new ArrayList<>();
        if (intensity >= 8) redFlags.add("Symptomes d'intensite elevee");
        if (highFever) redFlags.add("Fievre elevee rapportee");
        if (respiratory) redFlags.add("Gene respiratoire ou symptomes respiratoires rapportes");
        if (chestPain) redFlags.add("Douleur thoracique ou oppression thoracique rapportee");
        if (neuro) redFlags.add("Signe neurologique necessitant une evaluation humaine");
        if (bleeding) redFlags.add("Saignement important rapporte");
        if (riskProfile && intensity >= 5) redFlags.add("Antecedents a risque associes aux symptomes actuels");

        boolean urgent = intensity >= 9 || highFever || chestPain || neuro || bleeding || (respiratory && intensity >= 7);

        List<String> candidates = new ArrayList<>();
        if (chestPain) candidates.add("Cardiologie");
        if (respiratory) candidates.add("Pneumologie");
        if (digestive) { candidates.add("Gastro-enterologie"); candidates.add("Gastroenterologie"); }
        if (skin) candidates.add("Dermatologie");
        candidates.add("Medecine Generale");
        candidates.add("Medecine interne");
        String specialite = TriageText.resolveSpecialite(available, candidates);

        boolean needsHumanReview = urgent || TriageText.normalize(symptom).equals("autre")
                || (riskProfile && intensity >= 4) || longDuration || !redFlags.isEmpty();

        String orientation = "auto_soin";
        if (urgent) orientation = "urgence";
        else if (needsHumanReview && (intensity >= 4 || specialite.isEmpty())) orientation = "revue_humaine";
        else if (intensity >= 4 || moderateFever || !specialite.isEmpty()) orientation = "rendez_vous";

        String niveau = "faible";
        if (urgent) niveau = "eleve";
        else if (orientation.equals("rendez_vous") || orientation.equals("revue_humaine") || intensity >= 5) niveau = "modere";

        List<String> reco = new ArrayList<>();
        switch (orientation) {
            case "urgence" -> reco.add("Consultez un service d'urgence sans tarder et ne retardez pas la prise en charge si l'etat s'aggrave.");
            case "revue_humaine" -> reco.add("Une revue humaine rapide est recommandee avant toute orientation automatique.");
            case "rendez_vous" -> reco.add("Prenez rendez-vous avec un professionnel de sante dans les 24 a 48 heures.");
            default -> reco.add("Surveillez l'evolution des symptomes et prenez rendez-vous s'ils persistent ou s'aggravent.");
        }
        if (highFever || moderateFever) reco.add("Hydratez-vous regulierement et surveillez la temperature.");
        if (respiratory) reco.add("Evitez les irritants respiratoires et consultez rapidement si la gene respiratoire augmente.");
        if (digestive) reco.add("Adoptez une alimentation legere et surveillez les signes de deshydratation.");
        if (skin) reco.add("Gardez la zone atteinte propre et evitez les produits irritants.");
        if (TriageText.normalize(symptom).contains("douleur") || intensity >= 5) reco.add("Notez la localisation et l'evolution de la douleur pour la consultation.");
        if (TriageText.normalize(symptom).contains("fatigue")) reco.add("Reposez-vous et signalez tout essoufflement ou aggravation inhabituelle.");
        if (riskProfile) reco.add("Mentionnez clairement vos antecedents medicaux et traitements habituels au professionnel de sante.");
        reco.add("Cette pre-evaluation ne remplace pas un avis medical professionnel.");

        return new TriageResult(niveau, urgent, specialite, TriageText.unique(reco), TriageText.unique(redFlags),
                needsHumanReview, orientation, MODEL);
    }

    private static boolean has(String normalizedText, String... keywords) {
        for (String k : keywords) if (normalizedText.contains(TriageText.normalize(k))) return true;
        return false;
    }
}
