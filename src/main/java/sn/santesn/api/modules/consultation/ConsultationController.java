package sn.santesn.api.modules.consultation;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import sn.santesn.api.common.ApiResponse;
import sn.santesn.api.security.CurrentUser;
import sn.santesn.api.security.RequireAuth;

@Tag(name = "Consultations", description = "Consultations et téléconsultation vidéo")
@RestController
@RequestMapping("/api/v1/consultations")
public class ConsultationController {

    public record CreateConsultationRequest(@NotNull @Positive Integer patientId, @NotNull @Positive Integer medecinId,
                                            @NotBlank String date,
                                            @NotNull @Pattern(regexp = "^([01]\\d|2[0-3]):([0-5]\\d)$", message = "Format heure invalide (HH:mm requis)") String heure,
                                            @NotBlank String type, @Positive Integer rendezVousId) {}

    public record UpdateConsultationRequest(String date, String heure, String type, String statut, Object constantes,
                                            String diagnostic, String observations) {}

    private final ConsultationService service;

    public ConsultationController(ConsultationService service) {
        this.service = service;
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire"})
    @GetMapping
    public Map<String, Object> getAll() {
        return ApiResponse.success(service.findAll(CurrentUser.get()), "Consultations récupérées avec succès");
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire", "patient"})
    @GetMapping("/patient/{patientId}")
    public Map<String, Object> byPatient(@PathVariable Integer patientId) {
        return ApiResponse.success(service.findByPatientId(patientId, CurrentUser.get()), "Consultations du patient récupérées avec succès");
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire"})
    @GetMapping("/medecin/{medecinId}")
    public Map<String, Object> byMedecin(@PathVariable Integer medecinId) {
        return ApiResponse.success(service.findByMedecinId(medecinId, CurrentUser.get()), "Consultations du médecin récupérées avec succès");
    }

    @RequireAuth(roles = {"admin", "medecin", "patient"})
    @GetMapping("/{id}/video-session")
    public Map<String, Object> getVideoSession(@PathVariable Integer id) {
        return ApiResponse.success(service.getVideoSession(id, CurrentUser.get()));
    }

    @RequireAuth(roles = {"admin", "medecin", "patient", "secretaire"})
    @GetMapping("/{id}/video-session/presence")
    public Map<String, Object> getPresence(@PathVariable Integer id) {
        return ApiResponse.success(service.getVideoPresence(id, CurrentUser.get()));
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire", "patient"})
    @GetMapping("/{id}")
    public Map<String, Object> getById(@PathVariable Integer id) {
        return ApiResponse.success(service.findById(id, CurrentUser.get()), "Consultation récupérée avec succès");
    }

    @RequireAuth(roles = {"admin", "medecin"})
    @PostMapping("/rendez-vous/{rendezVousId}/start")
    public Map<String, Object> startFromRendezVous(@PathVariable Integer rendezVousId) {
        return ApiResponse.success(service.startFromRendezVous(rendezVousId, CurrentUser.get()), "Consultation démarrée avec succès");
    }

    @RequireAuth(roles = {"admin", "medecin"})
    @PostMapping("/{id}/video-session/start")
    public Map<String, Object> startVideo(@PathVariable Integer id) {
        return ApiResponse.success(service.startVideoSession(id, CurrentUser.get()), "Session vidéo démarrée");
    }

    @RequireAuth(roles = {"admin", "medecin", "patient"})
    @PostMapping("/{id}/video-session/ping")
    public Map<String, Object> ping(@PathVariable Integer id) {
        return ApiResponse.success(service.pingVideoPresence(id, CurrentUser.get()));
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire"})
    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@Valid @RequestBody CreateConsultationRequest b) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                service.create(b.patientId(), b.medecinId(), b.date(), b.heure(), b.type(), b.rendezVousId()),
                "Consultation créée avec succès"));
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire"})
    @PutMapping("/{id}")
    public Map<String, Object> update(@PathVariable Integer id, @Valid @RequestBody UpdateConsultationRequest b) {
        return ApiResponse.success(service.update(id, new ConsultationService.UpdateCommand(b.date(), b.heure(), b.type(),
                b.statut(), b.constantes(), b.diagnostic(), b.observations()), CurrentUser.get()), "Consultation mise à jour avec succès");
    }

    @RequireAuth(roles = {"admin", "medecin"})
    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Integer id) {
        service.delete(id, CurrentUser.get());
        return ApiResponse.success(null, "Consultation archivée avec succès");
    }
}
