package sn.santesn.api.modules.paiement;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import sn.santesn.api.common.AppEnv;
import sn.santesn.api.common.AppException;
import sn.santesn.api.common.J;

/** Client HTTP de la passerelle PayDunya (Wave, Orange Money, carte). */
@Component
public class PaydunyaClient {

    private static final String DEFAULT_BASE_URL = "https://app.paydunya.com";

    private final AppEnv env;
    private final RestClient http = RestClient.create();

    public PaydunyaClient(AppEnv env) {
        this.env = env;
    }

    public record InvoiceInput(double amount, String description, String reference, Map<String, Object> customData,
                               List<String> channels, String callbackUrl, String returnUrl, String cancelUrl) {}

    /** Traduit le message d'activation de compte PayDunya en explication lisible. */
    public String normalizeProviderMessage(String message) {
        if (message == null || message.isBlank()) return null;
        String lower = message.toLowerCase();
        boolean missingActivation = lower.contains("logon to your paydunya account")
                || (lower.contains("activation") && lower.contains("email confirmation"));
        if (!missingActivation) return message.trim();
        return "Le compte PayDunya utilisé par l'application n'est pas encore opérationnel. "
                + "Connectez-vous à PayDunya, confirmez l'adresse e-mail du compte et terminez son activation, puis réessayez. "
                + "Vérifiez aussi que les clés utilisées correspondent bien au mode test/live configuré.";
    }

    private String baseUrl() {
        return env.get("PAYDUNYA_BASE_URL", DEFAULT_BASE_URL).replaceAll("/+$", "");
    }

    public boolean isConfigured() {
        return notBlank(env.get("PAYDUNYA_MASTER_KEY")) && notBlank(env.get("PAYDUNYA_PRIVATE_KEY"))
                && notBlank(env.get("PAYDUNYA_TOKEN"));
    }

    private void requireConfig() {
        if (!isConfigured()) {
            throw new AppException("Configuration PayDunya incomplète. Définissez PAYDUNYA_MASTER_KEY, PAYDUNYA_PRIVATE_KEY et PAYDUNYA_TOKEN.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    private void headers(org.springframework.http.HttpHeaders h) {
        h.setContentType(MediaType.APPLICATION_JSON);
        h.setAccept(List.of(MediaType.APPLICATION_JSON));
        h.set("PAYDUNYA-MASTER-KEY", env.get("PAYDUNYA_MASTER_KEY"));
        h.set("PAYDUNYA-PRIVATE-KEY", env.get("PAYDUNYA_PRIVATE_KEY"));
        h.set("PAYDUNYA-TOKEN", env.get("PAYDUNYA_TOKEN"));
        h.set("PAYDUNYA-MODE", env.get("PAYDUNYA_MODE", "test"));
    }

    /** Vérifie la signature du callback : SHA-512 de la clé maître. */
    public void assertWebhookSignature(String incomingHash) {
        requireConfig();
        if (!notBlank(incomingHash)) throw AppException.badRequest("Hash PayDunya manquant dans le callback");
        String expected;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-512");
            expected = HexFormat.of().formatHex(md.digest(env.get("PAYDUNYA_MASTER_KEY").getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw AppException.internal("Vérification de signature impossible");
        }
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), incomingHash.trim().getBytes(StandardCharsets.UTF_8))) {
            throw AppException.unauthorized("Signature PayDunya invalide");
        }
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> createCheckoutInvoice(InvoiceInput in) {
        requireConfig();
        if (!(in.amount() > 0)) throw AppException.badRequest("Montant de paiement invalide");
        double amount = Math.round(in.amount() * 100.0) / 100.0;

        Map<String, Object> customData = new LinkedHashMap<>();
        customData.put("reference", in.reference());
        if (in.customData() != null) customData.putAll(in.customData());

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("invoice", J.of("total_amount", amount, "description", in.description(),
                "items", List.of(J.of("name", in.description(), "quantity", 1, "unit_price", amount, "total_price", amount))));
        payload.put("store", J.of("name", env.get("PAYDUNYA_STORE_NAME", "Sante SN"),
                "tagline", env.get("PAYDUNYA_STORE_TAGLINE", "Paiement des consultations"),
                "website_url", env.get("FRONTEND_URL")));
        payload.put("custom_data", customData);
        Map<String, Object> actions = J.compact("cancel_url", blankToNull(in.cancelUrl()),
                "return_url", blankToNull(in.returnUrl()), "callback_url", blankToNull(in.callbackUrl()));
        if (!actions.isEmpty()) payload.put("actions", actions);
        if (in.channels() != null && !in.channels().isEmpty()) payload.put("channels", in.channels());

        try {
            Map<String, Object> data = http.post().uri(baseUrl() + "/api/v1/checkout-invoice/create")
                    .headers(this::headers).body(payload).retrieve().body(Map.class);
            return data == null ? Map.of() : data;
        } catch (RestClientResponseException e) {
            Map<String, Object> data = safeJson(e);
            String msg = normalizeProviderMessage(firstString(data, "description", "response_text"));
            throw AppException.of(e.getStatusCode().value(), msg != null ? msg : "Création de session PayDunya impossible");
        }
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> confirmCheckoutInvoice(String token) {
        requireConfig();
        if (!notBlank(token)) throw AppException.badRequest("Token de paiement PayDunya invalide");
        try {
            Map<String, Object> data = http.get().uri(baseUrl() + "/api/v1/checkout-invoice/confirm/" + token.trim())
                    .headers(this::headers).retrieve().body(Map.class);
            return data == null ? Map.of() : data;
        } catch (RestClientResponseException e) {
            Map<String, Object> data = safeJson(e);
            String msg = normalizeProviderMessage(firstString(data, "response_text", "response_message"));
            throw AppException.of(e.getStatusCode().value(), msg != null ? msg : "Vérification du paiement PayDunya impossible");
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> safeJson(RestClientResponseException e) {
        try {
            Map<String, Object> m = e.getResponseBodyAs(Map.class);
            return m == null ? Map.of() : m;
        } catch (Exception ignored) {
            return Map.of();
        }
    }

    static String firstString(Map<String, Object> data, String... keys) {
        for (String k : keys) {
            Object v = data.get(k);
            if (v instanceof String s && !s.isBlank()) return s;
        }
        return null;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private static String blankToNull(String s) {
        return notBlank(s) ? s.trim() : null;
    }
}
