package sn.santesn.api.modules.patient;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import sn.santesn.api.common.AppEnv;
import sn.santesn.api.common.AppException;
import sn.santesn.api.common.J;

/**
 * Pré-triage par IA (API OpenAI "Responses" avec sortie JSON structurée).
 * La réponse est validée (niveau, orientation, recommandations...) avant d'être enregistrée.
 * En cas d'erreur, un triage de secours par règles prend le relais (OPENAI_TRIAGE_FALLBACK, activé par défaut).
 */
@Service
public class TriageAiService {

    private static final Logger log = LoggerFactory.getLogger(TriageAiService.class);
    private static final String OPENAI_RESPONSES_URL = "https://api.openai.com/v1/responses";
    private static final String DEFAULT_MODEL = "gpt-5.4";
    private static final Set<String> PLACEHOLDER_KEYS = Set.of("your_openai_api_key", "change_me", "changeme", "your-api-key", "your_api_key");

    public record PatientContext(Instant dateNaissance, String groupeSanguin, boolean diabete, boolean hypertension,
                                 boolean hepatite, String autresPathologies) {}

    private final AppEnv env;
    private final ObjectMapper mapper;
    private final RestClient http = RestClient.create();

    public TriageAiService(AppEnv env, ObjectMapper mapper) {
        this.env = env;
        this.mapper = mapper;
    }

    private boolean fallbackEnabled() {
        String raw = env.get("OPENAI_TRIAGE_FALLBACK");
        return raw == null || !"false".equalsIgnoreCase(raw);
    }

    public TriageResult evaluate(PatientContext patient, Map<String, Object> responses, String contexteLibre, List<String> available) {
        try {
            return callOpenAi(patient, responses, contexteLibre, available);
        } catch (RuntimeException e) {
            if (!fallbackEnabled()) throw e;
            log.warn("[TriageAiService] Fallback triage active: {}", e.getMessage());
            return TriageFallback.evaluate(new TriageFallback.Profile(patient.diabete(), patient.hypertension(), patient.hepatite()),
                    responses, contexteLibre, available);
        }
    }

    private TriageResult callOpenAi(PatientContext patient, Map<String, Object> responses, String contexteLibre, List<String> available) {
        String apiKey = env.get("OPENAI_API_KEY");
        if (apiKey == null || apiKey.isEmpty()) throw new AppException("OPENAI_API_KEY est requis pour le triage IA", HttpStatus.SERVICE_UNAVAILABLE);
        if (PLACEHOLDER_KEYS.contains(apiKey.toLowerCase())) throw new AppException("OPENAI_API_KEY utilise encore une valeur d’exemple", HttpStatus.SERVICE_UNAVAILABLE);
        String model = env.get("OPENAI_TRIAGE_MODEL", DEFAULT_MODEL);

        Map<String, Object> body = J.of(
                "model", model,
                "input", List.of(
                        J.of("role", "system", "content", List.of(J.of("type", "input_text", "text", systemPrompt(available)))),
                        J.of("role", "user", "content", List.of(J.of("type", "input_text", "text", userPayload(patient, responses, contexteLibre, available))))),
                "text", J.of("format", J.of("type", "json_schema", "name", "patient_triage_result", "strict", true, "schema", jsonSchema())));

        String raw;
        try {
            raw = http.post().uri(OPENAI_RESPONSES_URL)
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body).retrieve().body(String.class);
        } catch (RestClientResponseException e) {
            String msg = "Échec de génération du triage IA";
            try {
                JsonNode err = mapper.readTree(e.getResponseBodyAsString()).path("error").path("message");
                if (err.isTextual()) msg = err.asText();
            } catch (Exception ignored) { }
            int status = e.getStatusCode().value();
            throw AppException.of(status >= 400 && status < 600 ? status : 502, msg);
        }

        JsonNode payload;
        try {
            payload = mapper.readTree(raw == null ? "{}" : raw);
        } catch (Exception e) {
            throw AppException.of(502, "Le service OpenAI a retourné une erreur non exploitable");
        }
        JsonNode parsed;
        try {
            parsed = mapper.readTree(extractOutputText(payload));
        } catch (AppException e) {
            throw e;
        } catch (Exception e) {
            throw AppException.of(502, "La réponse OpenAI n’est pas un JSON valide pour le triage");
        }
        return validate(parsed, available, model);
    }

    /** Validation stricte de la sortie IA (équivalent du schéma Zod PatientTriageAiResultSchema). */
    static TriageResult validate(JsonNode n, List<String> available, String model) {
        String niveau = n.path("niveau").asText(null);
        String orientation = n.path("orientation").asText(null);
        if (niveau == null || !TriageResult.NIVEAUX.contains(niveau)
                || orientation == null || !TriageResult.ORIENTATIONS.contains(orientation)
                || !n.path("urgent").isBoolean() || !n.path("needsHumanReview").isBoolean()
                || !n.path("specialiteConseillee").isTextual()
                || !n.path("recommandations").isArray() || !n.path("redFlags").isArray()) {
            throw AppException.of(502, "La réponse OpenAI ne respecte pas le format attendu");
        }
        List<String> reco = TriageText.unique(texts(n.path("recommandations")));
        if (reco.isEmpty()) throw AppException.of(502, "La réponse OpenAI ne contient aucune recommandation exploitable");
        String spec = n.path("specialiteConseillee").asText("").trim();
        String exact = "";
        for (String s : available) if (s.equalsIgnoreCase(spec)) { exact = s; break; }
        return new TriageResult(niveau, n.path("urgent").asBoolean(), exact, reco,
                TriageText.unique(texts(n.path("redFlags"))), n.path("needsHumanReview").asBoolean(), orientation, model);
    }

    private static List<String> texts(JsonNode arr) {
        List<String> out = new ArrayList<>();
        arr.forEach(x -> { if (x.isTextual()) out.add(x.asText()); });
        return out;
    }

    static String extractOutputText(JsonNode payload) {
        JsonNode ot = payload.path("output_text");
        if (ot.isTextual() && !ot.asText().isBlank()) return ot.asText();
        for (JsonNode item : payload.path("output")) {
            if (item.path("refusal").isTextual() && !item.path("refusal").asText().isBlank()) {
                throw AppException.of(503, "Le triage IA a refusé la demande: " + item.path("refusal").asText());
            }
            for (JsonNode c : item.path("content")) {
                if (c.path("refusal").isTextual() && !c.path("refusal").asText().isBlank()) {
                    throw AppException.of(503, "Le triage IA a refusé la demande: " + c.path("refusal").asText());
                }
                if ("output_text".equals(c.path("type").asText()) && c.path("text").isTextual() && !c.path("text").asText().isBlank()) {
                    return c.path("text").asText();
                }
            }
        }
        throw AppException.of(502, "Réponse vide du service de triage IA");
    }

    static String systemPrompt(List<String> available) {
        String specialties = available.isEmpty() ? "aucune spécialité fournie" : String.join(", ", available);
        return String.join("\n",
                "Tu es un assistant de pre-triage medical pour une application de telemedecine.",
                "Tu ne poses jamais de diagnostic final et tu ne prescris jamais de traitement.",
                "Tu dois rester prudent: en cas de doute, d information insuffisante ou de signaux graves, choisis une orientation conservatrice.",
                "Tu dois produire uniquement un objet JSON conforme au schema fourni.",
                "Definitions:",
                "- niveau: faible, modere ou eleve.",
                "- urgent=true si le patient doit etre oriente rapidement vers une evaluation humaine ou une prise en charge urgente.",
                "- needsHumanReview=true si un professionnel doit revoir le cas avant de rassurer ou d orienter automatiquement.",
                "- orientation autorisee: auto_soin, rendez_vous, urgence, revue_humaine.",
                "- specialiteConseillee doit etre soit une valeur exacte de cette liste soit une chaine vide: " + specialties,
                "- recommandations: phrases courtes, actionnables, non diagnostiques, en francais.",
                "- redFlags: liste des elements inquietants trouves dans les reponses; vide si aucun element net.",
                "Regles de securite:",
                "- Si des signaux graves ou une forte incertitude existent, mets urgent=true et orientation=urgence ou revue_humaine.",
                "- N invente jamais de specialite hors liste.",
                "- Si aucune specialite n est pertinente ou si le cas releve d une urgence, retourne une chaine vide.");
    }

    private String userPayload(PatientContext p, Map<String, Object> responses, String contexteLibre, List<String> available) {
        Map<String, Object> antecedents = J.of("diabete", p.diabete(), "hypertension", p.hypertension(), "hepatite", p.hepatite(),
                "autresPathologies", p.autresPathologies() == null ? "" : p.autresPathologies());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("patient", J.of("age", age(p.dateNaissance()), "groupeSanguin", p.groupeSanguin() == null ? "" : p.groupeSanguin(),
                "antecedents", antecedents));
        payload.put("questionnaire", responses);
        payload.put("contexteLibre", contexteLibre == null ? "" : contexteLibre.trim());
        payload.put("specialitesDisponibles", available);
        try {
            return mapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload);
        } catch (Exception e) {
            throw AppException.internal("Sérialisation impossible");
        }
    }

    static Integer age(Instant dateNaissance) {
        if (dateNaissance == null) return null;
        int years = Period.between(dateNaissance.atZone(ZoneOffset.UTC).toLocalDate(), LocalDate.now(ZoneOffset.UTC)).getYears();
        return years >= 0 ? years : null;
    }

    private static Map<String, Object> jsonSchema() {
        Map<String, Object> props = new LinkedHashMap<>();
        props.put("niveau", J.of("type", "string", "enum", TriageResult.NIVEAUX));
        props.put("urgent", J.of("type", "boolean"));
        props.put("specialiteConseillee", J.of("type", "string", "description",
                "Use one exact value from the provided specialties list when possible, otherwise return an empty string."));
        props.put("recommandations", J.of("type", "array", "items", J.of("type", "string"), "minItems", 1));
        props.put("redFlags", J.of("type", "array", "items", J.of("type", "string")));
        props.put("needsHumanReview", J.of("type", "boolean"));
        props.put("orientation", J.of("type", "string", "enum", TriageResult.ORIENTATIONS));
        return J.of("type", "object", "additionalProperties", false,
                "required", List.of("niveau", "urgent", "specialiteConseillee", "recommandations", "redFlags", "needsHumanReview", "orientation"),
                "properties", props);
    }
}
