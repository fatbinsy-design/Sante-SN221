package sn.santesn.api.modules.ordonnance;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import sn.santesn.api.common.ApiResponse;
import sn.santesn.api.security.CurrentUser;
import sn.santesn.api.security.RequireAuth;

@Tag(name = "Ordonnances")
@RestController
@RequestMapping("/api/v1/ordonnances")
public class OrdonnanceController {

    public record MedicamentLineRequest(@NotNull @Positive Integer medicamentId, @NotBlank String posologie,
                                        @NotBlank String duree, @Positive Integer quantite) {}

    public record CreateOrdonnanceRequest(@NotNull @Positive Integer consultationId, @Positive Integer patientId,
                                          @Positive Integer medecinId, @NotBlank String contenu,
                                          List<@Valid MedicamentLineRequest> medicaments) {}

    public record UpdateOrdonnanceRequest(String contenu) {}

    private final OrdonnanceService service;

    public OrdonnanceController(OrdonnanceService service) {
        this.service = service;
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire"})
    @GetMapping
    public Map<String, Object> getAll() {
        return ApiResponse.success(service.findAll(CurrentUser.get()), "Ordonnances récupérées avec succès");
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire", "patient"})
    @GetMapping("/consultation/{consultationId}")
    public Map<String, Object> byConsultation(@PathVariable Integer consultationId) {
        return ApiResponse.success(service.findByConsultationId(consultationId, CurrentUser.get()), "Ordonnance récupérée avec succès");
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire", "patient"})
    @GetMapping("/patient/{patientId}")
    public Map<String, Object> byPatient(@PathVariable Integer patientId) {
        return ApiResponse.success(service.findByPatientId(patientId, CurrentUser.get()), "Ordonnances du patient récupérées avec succès");
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire", "patient"})
    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> download(@PathVariable Integer id) {
        OrdonnanceService.PdfFile f = service.generatePdf(id, CurrentUser.get());
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + f.filename() + "\"")
                .body(f.buffer());
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire", "patient"})
    @GetMapping("/{id}")
    public Map<String, Object> getById(@PathVariable Integer id) {
        return ApiResponse.success(service.findById(id, CurrentUser.get()), "Ordonnance récupérée avec succès");
    }

    @RequireAuth(roles = {"medecin"})
    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@Valid @RequestBody CreateOrdonnanceRequest b) {
        List<OrdonnanceService.MedicamentLine> lignes = b.medicaments() == null ? null : b.medicaments().stream()
                .map(m -> new OrdonnanceService.MedicamentLine(m.medicamentId(), m.posologie(), m.duree(), m.quantite())).toList();
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                service.create(b.consultationId(), b.patientId(), b.medecinId(), b.contenu(), lignes, CurrentUser.get()),
                "Ordonnance créée avec succès"));
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire"})
    @PutMapping("/{id}")
    public Map<String, Object> update(@PathVariable Integer id, @RequestBody UpdateOrdonnanceRequest b) {
        return ApiResponse.success(service.update(id, b.contenu(), CurrentUser.get()), "Ordonnance mise à jour avec succès");
    }

    @RequireAuth(roles = {"admin", "medecin"})
    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Integer id) {
        service.delete(id, CurrentUser.get());
        return ApiResponse.success(null, "Ordonnance archivée avec succès");
    }
}
