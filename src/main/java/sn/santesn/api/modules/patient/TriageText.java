package sn.santesn.api.modules.patient;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/** Outils texte partagés par le triage IA et le triage de secours. */
final class TriageText {

    private TriageText() {}

    static String normalize(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("[\\u0300-\\u036f]", "").toLowerCase().trim();
    }

    static List<String> unique(List<String> values) {
        LinkedHashSet<String> set = new LinkedHashSet<>();
        for (String v : values) {
            if (v != null && !v.trim().isEmpty()) set.add(v.trim());
        }
        return new ArrayList<>(set);
    }

    static String responseString(Map<String, Object> responses, String key) {
        Object v = responses.get(key);
        if (v instanceof String s) return s.trim();
        if (v instanceof List<?> l) {
            List<String> parts = new ArrayList<>();
            for (Object o : l) if (o instanceof String s) parts.add(s);
            return String.join(", ", parts).trim();
        }
        return "";
    }

    static List<String> responseArray(Map<String, Object> responses, String key) {
        Object v = responses.get(key);
        List<String> out = new ArrayList<>();
        if (v instanceof List<?> l) {
            for (Object o : l) if (o instanceof String s && !s.trim().isEmpty()) out.add(s);
        } else if (v instanceof String s && !s.trim().isEmpty()) {
            out.add(s.trim());
        }
        return out;
    }

    /** Recherche une spécialité disponible correspondant (exactement puis partiellement) à un des candidats. */
    static String resolveSpecialite(List<String> available, List<String> candidates) {
        for (String candidate : candidates) {
            String nc = normalize(candidate);
            if (nc.isEmpty()) continue;
            for (String s : available) if (normalize(s).equals(nc)) return s;
            for (String s : available) {
                String ns = normalize(s);
                if (ns.contains(nc) || nc.contains(ns)) return s;
            }
        }
        return "";
    }
}
