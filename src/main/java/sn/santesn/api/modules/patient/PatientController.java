package sn.santesn.api.modules.patient;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import sn.santesn.api.common.ApiResponse;
import sn.santesn.api.common.AppException;
import sn.santesn.api.modules.auth.AuthDtos;
import sn.santesn.api.security.CurrentUser;
import sn.santesn.api.security.RequireAuth;

@Tag(name = "Patient", description = "Espace patient et pré-évaluation IA")
@RestController
@RequestMapping("/api/v1/patient")
@RequireAuth(roles = {"patient"})
public class PatientController {

    public record UpdateProfileRequest(String prenom, String nom, String telephone,
                                       @Pattern(regexp = AuthDtos.GMAIL_REGEX, message = AuthDtos.GMAIL_MESSAGE) String email,
                                       @Size(max = 2_000_000, message = "Image trop volumineuse") String avatarUrl) {}

    public record TriageRequest(@NotEmpty(message = "Au moins une réponse est requise") Map<String, Object> responses,
                                @Size(max = 2000) String contexteLibre) {}

    private final PatientService service;

    public PatientController(PatientService service) {
        this.service = service;
    }

    private Integer userId() {
        return CurrentUser.get().id();
    }

    @GetMapping("/profile")
    public Map<String, Object> profile() {
        return ApiResponse.success(service.getProfile(userId()));
    }

    @PutMapping("/profile")
    public Map<String, Object> updateProfile(@Valid @RequestBody UpdateProfileRequest b) {
        return ApiResponse.success(service.updateProfile(userId(), b.prenom(), b.nom(), b.telephone(), b.email(), b.avatarUrl()), "Profil mis à jour");
    }

    @GetMapping("/triage-evaluations")
    public Map<String, Object> triageHistory(@RequestParam(required = false) Integer limit) {
        int l = limit == null ? 10 : Math.min(Math.max(limit, 1), 50);
        return ApiResponse.success(service.getTriageHistory(userId(), l));
    }

    @PostMapping({"/triage-evaluations", "/triage-evaluations/run"})
    public ResponseEntity<Map<String, Object>> runTriage(@Valid @RequestBody TriageRequest b) {
        // Chaque réponse doit être un texte non vide ou une liste non vide de textes
        for (Map.Entry<String, Object> e : b.responses().entrySet()) {
            Object v = e.getValue();
            boolean ok = (v instanceof String s && !s.trim().isEmpty())
                    || (v instanceof List<?> l && !l.isEmpty() && l.stream().allMatch(x -> x instanceof String s && !s.trim().isEmpty()));
            if (!ok) throw AppException.badRequest("Réponse invalide", List.of(Map.of("field", "responses." + e.getKey(), "message", "Réponse invalide", "code", "INVALID_FORMAT")));
        }
        String ctx = b.contexteLibre() == null ? null : b.contexteLibre().trim();
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(service.runTriage(userId(), b.responses(), ctx), "Évaluation IA enregistrée"));
    }

    @GetMapping("/mes-rendez-vous")
    public Map<String, Object> mesRendezVous() {
        return ApiResponse.success(service.getMesRendezVous(userId()));
    }

    @GetMapping("/mes-consultations")
    public Map<String, Object> mesConsultations() {
        return ApiResponse.success(service.getMesConsultations(userId()));
    }

    @GetMapping("/dossier-medical")
    public Map<String, Object> dossierMedical() {
        return ApiResponse.success(service.getMedicalRecord(userId()));
    }

    @GetMapping("/mes-paiements")
    public Map<String, Object> mesPaiements() {
        return ApiResponse.success(service.getMesPaiements(userId()));
    }

    @GetMapping("/dashboard/summary")
    public Map<String, Object> dashboard() {
        return ApiResponse.success(service.getDashboardSummary(userId()));
    }
}
