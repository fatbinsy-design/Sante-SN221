package sn.santesn.api.modules.paiement;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import sn.santesn.api.common.ApiResponse;
import sn.santesn.api.security.AuthUser;
import sn.santesn.api.security.CurrentUser;
import sn.santesn.api.security.RequireAuth;

@Tag(name = "Paiements", description = "Paiement des consultations (PayDunya : Wave, Orange Money, carte)")
@RestController
@RequestMapping("/api/v1/paiements")
public class PaiementController {

    static final String METHODES = "especes|carte_bancaire|mobile_money|virement|wave|orange_money";
    static final String METHODE_MSG = "Valeur invalide pour le champ \"methode\". Valeurs autorisées: especes, carte_bancaire, mobile_money, virement, wave, orange_money";

    public record CreatePaiementRequest(@NotNull @Positive Integer patientId, @NotNull @Positive Integer rendezVousId,
                                        @NotNull @Positive Double montant,
                                        @NotNull @Pattern(regexp = METHODES, message = METHODE_MSG) String methode) {}

    public record InitiatePaiementRequest(@NotNull @Positive Integer rendezVousId,
                                          @NotNull @Pattern(regexp = METHODES, message = METHODE_MSG) String methode) {}

    public record PayPaiementRequest(@Pattern(regexp = "^\\d{6}$", message = "Code de confirmation invalide (6 chiffres requis)") String confirmationCode) {}

    public record UpdatePaiementRequest(@Positive Double montant,
                                        @Pattern(regexp = METHODES, message = METHODE_MSG) String methode,
                                        String transactionId) {}

    public record SimulateRequest(Integer rendezVousId) {}

    private final PaiementService service;
    private final ObjectMapper mapper;

    public PaiementController(PaiementService service, ObjectMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire"})
    @GetMapping
    public Map<String, Object> getAll() {
        return ApiResponse.success(service.findAll(CurrentUser.get()), "Paiements récupérés avec succès");
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire", "patient"})
    @GetMapping("/patient/{patientId}")
    public Map<String, Object> byPatient(@PathVariable Integer patientId) {
        return ApiResponse.success(service.findByPatientId(patientId, CurrentUser.get()), "Paiements du patient récupérés avec succès");
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire", "patient"})
    @GetMapping("/rendez-vous/{rendezVousId}")
    public Map<String, Object> byRendezVous(@PathVariable Integer rendezVousId) {
        return ApiResponse.success(service.findByRendezVousId(rendezVousId, CurrentUser.get()), "Paiement récupéré avec succès");
    }

    /** Callback PayDunya : accepte du JSON ou un formulaire (data[token]=..., data[status]=..., data[hash]=...). */
    @Operation(summary = "Webhook PayDunya (public, signature vérifiée)")
    @PostMapping("/webhooks/paydunya")
    public Map<String, Object> webhook(HttpServletRequest request) throws IOException {
        Map<String, Object> payload;
        String contentType = request.getContentType();
        if (contentType != null && contentType.contains("json")) {
            @SuppressWarnings("unchecked")
            Map<String, Object> json = mapper.readValue(request.getInputStream(), Map.class);
            payload = json;
        } else {
            payload = parseBracketParams(request.getParameterMap());
        }
        return ApiResponse.success(service.handlePaydunyaWebhook(payload), "Webhook PayDunya traité");
    }

    /** Convertit "data[token]=x" en { data: { token: x } } (équivalent de express.urlencoded extended). */
    @SuppressWarnings("unchecked")
    static Map<String, Object> parseBracketParams(Map<String, String[]> params) {
        Map<String, Object> root = new LinkedHashMap<>();
        params.forEach((key, values) -> {
            String value = values.length > 0 ? values[0] : null;
            String[] parts = key.replace("]", "").split("\\[");
            Map<String, Object> cur = root;
            for (int i = 0; i < parts.length - 1; i++) {
                Object next = cur.get(parts[i]);
                if (!(next instanceof Map)) {
                    next = new LinkedHashMap<String, Object>();
                    cur.put(parts[i], next);
                }
                cur = (Map<String, Object>) next;
            }
            cur.put(parts[parts.length - 1], value);
        });
        return root;
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire", "patient"})
    @GetMapping("/{id}/facture/download")
    public ResponseEntity<byte[]> facture(@PathVariable Integer id) {
        PaiementService.Facture f = service.generateFacturePdf(id, CurrentUser.get());
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + f.filename() + "\"")
                .body(f.buffer());
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire", "patient"})
    @GetMapping("/{id}")
    public Map<String, Object> getById(@PathVariable Integer id) {
        return ApiResponse.success(service.findById(id, CurrentUser.get()), "Paiement récupéré avec succès");
    }

    @RequireAuth(roles = {"patient"})
    @PostMapping("/initier")
    public ResponseEntity<Map<String, Object>> initiate(@Valid @RequestBody InitiatePaiementRequest b) {
        AuthUser user = CurrentUser.get();
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                service.initiateForPatient(user.id(), b.rendezVousId(), b.methode()), "Paiement initié"));
    }

    @RequireAuth(roles = {"patient"})
    @PostMapping("/payer")
    public Map<String, Object> simulate(@RequestBody(required = false) SimulateRequest b) {
        return ApiResponse.success(service.simulate(CurrentUser.get(), b == null ? null : b.rendezVousId()), "Paiement simulé avec succès");
    }

    @RequireAuth(roles = {"patient"})
    @PostMapping("/{id}/payer")
    public Map<String, Object> pay(@PathVariable Integer id, @Valid @RequestBody(required = false) PayPaiementRequest b) {
        return ApiResponse.success(service.payForPatient(CurrentUser.get(), id, b == null ? null : b.confirmationCode()),
                "Paiement confirmé avec succès");
    }

    @RequireAuth(roles = {"admin", "secretaire", "patient"})
    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@Valid @RequestBody CreatePaiementRequest b) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                service.create(b.patientId(), b.rendezVousId(), b.montant(), b.methode(), CurrentUser.get()), "Paiement créé avec succès"));
    }

    @RequireAuth(roles = {"admin", "secretaire"})
    @PutMapping("/{id}")
    public Map<String, Object> update(@PathVariable Integer id, @Valid @RequestBody UpdatePaiementRequest b) {
        return ApiResponse.success(service.update(id, b.montant(), b.methode(), b.transactionId(), CurrentUser.get()),
                "Paiement mis à jour avec succès");
    }

    @RequireAuth(roles = {"admin", "secretaire"})
    @PutMapping("/{id}/confirm")
    public Map<String, Object> confirm(@PathVariable Integer id) {
        return ApiResponse.success(service.confirm(id, CurrentUser.get()), "Paiement confirmé avec succès");
    }

    @RequireAuth(roles = {"admin", "secretaire"})
    @PutMapping("/{id}/fail")
    public Map<String, Object> fail(@PathVariable Integer id) {
        return ApiResponse.success(service.fail(id, CurrentUser.get()), "Paiement marqué comme échoué");
    }

    @RequireAuth(roles = {"admin"})
    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Integer id) {
        service.delete(id);
        return ApiResponse.success(null, "Paiement archivé avec succès");
    }
}
