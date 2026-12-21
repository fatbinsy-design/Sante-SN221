package sn.santesn.api.modules.prestation;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import sn.santesn.api.common.ApiResponse;
import sn.santesn.api.common.AppException;
import sn.santesn.api.common.Dates;
import sn.santesn.api.common.J;
import sn.santesn.api.common.Views;
import sn.santesn.api.domain.entity.Prestation;
import sn.santesn.api.domain.enums.StatutPrestation;
import sn.santesn.api.domain.repository.ConsultationRepository;
import sn.santesn.api.domain.repository.PatientRepository;
import sn.santesn.api.domain.repository.PrestationRepository;
import sn.santesn.api.domain.repository.UserRepository;
import sn.santesn.api.security.AuthUser;
import sn.santesn.api.security.CurrentUser;
import sn.santesn.api.security.RequireAuth;

/** Prestations (examens, analyses...) rattachées à un patient et éventuellement à une consultation. */
@Tag(name = "Prestations")
@RestController
@RequestMapping("/api/v1/prestations")
public class PrestationController {

    public record CreatePrestationRequest(@NotNull @Positive Integer patientId, @Positive Integer consultationId,
                                          @NotBlank String type, String resultat, String date_realisation) {}

    public record UpdatePrestationRequest(String type, String statut, String resultat, String date_realisation) {}

    private final PrestationRepository prestations;
    private final PatientRepository patients;
    private final ConsultationRepository consultations;
    private final UserRepository users;

    public PrestationController(PrestationRepository prestations, PatientRepository patients,
                                ConsultationRepository consultations, UserRepository users) {
        this.prestations = prestations;
        this.patients = patients;
        this.consultations = consultations;
        this.users = users;
    }

    private Map<String, Object> view(Prestation p, boolean patientWithUser) {
        Map<String, Object> m = Views.prestation(p);
        m.put("patient", patients.findById(p.getPatientId()).map(pt -> {
            Map<String, Object> pm = Views.patient(pt);
            if (patientWithUser) {
                pm.put("user", users.findById(pt.getUserId()).map(u -> J.of("id", u.getId(), "email", u.getEmail(), "name", u.getName())).orElse(null));
            }
            return pm;
        }).orElse(null));
        m.put("consultation", p.getConsultationId() == null ? null : consultations.findById(p.getConsultationId()).map(Views::consultation).orElse(null));
        return m;
    }

    private static void assertPatientOwner(AuthUser user, Integer patientId) {
        if (user.isPatient() && (user.patientId() == null || !user.patientId().equals(patientId))) {
            throw AppException.forbidden("Accès interdit");
        }
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire"})
    @GetMapping
    @Transactional(readOnly = true)
    public Map<String, Object> getAll() {
        return ApiResponse.success(prestations.findByIsArchivedFalseOrderByCreatedAtDesc().stream().map(p -> view(p, true)).toList(),
                "Prestations récupérées avec succès");
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire", "patient"})
    @GetMapping("/patient/{patientId}")
    @Transactional(readOnly = true)
    public Map<String, Object> byPatient(@PathVariable Integer patientId) {
        assertPatientOwner(CurrentUser.get(), patientId);
        return ApiResponse.success(prestations.findByPatientIdAndIsArchivedFalseOrderByCreatedAtDesc(patientId).stream()
                .map(p -> view(p, false)).toList(), "Prestations du patient récupérées avec succès");
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire"})
    @GetMapping("/consultation/{consultationId}")
    @Transactional(readOnly = true)
    public Map<String, Object> byConsultation(@PathVariable Integer consultationId) {
        return ApiResponse.success(prestations.findByConsultationIdAndIsArchivedFalse(consultationId).stream()
                .map(p -> view(p, false)).toList(), "Prestations récupérées avec succès");
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire", "patient"})
    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public Map<String, Object> getById(@PathVariable Integer id) {
        Prestation p = prestations.findByIdAndIsArchivedFalse(id).orElseThrow(() -> AppException.notFound("Prestation non trouvée"));
        assertPatientOwner(CurrentUser.get(), p.getPatientId());
        return ApiResponse.success(view(p, true), "Prestation récupérée avec succès");
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire"})
    @PostMapping
    @Transactional
    public ResponseEntity<Map<String, Object>> create(@Valid @RequestBody CreatePrestationRequest b) {
        patients.findByIdAndIsArchivedFalse(b.patientId()).orElseThrow(() -> AppException.notFound("Patient non trouvé"));
        if (b.consultationId() != null) {
            consultations.findByIdAndIsArchivedFalse(b.consultationId()).orElseThrow(() -> AppException.notFound("Consultation non trouvée"));
        }
        Prestation p = new Prestation();
        p.setPatientId(b.patientId());
        p.setConsultationId(b.consultationId());
        p.setType(b.type());
        p.setResultat(b.resultat());
        p.setDateRealisation(Dates.parseOrNull(b.date_realisation()));
        p.setStatut(StatutPrestation.en_attente);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(view(prestations.save(p), false), "Prestation créée avec succès"));
    }

    @RequireAuth(roles = {"admin", "medecin", "secretaire"})
    @PutMapping("/{id}")
    @Transactional
    public Map<String, Object> update(@PathVariable Integer id, @RequestBody UpdatePrestationRequest b) {
        Prestation p = prestations.findByIdAndIsArchivedFalse(id).orElseThrow(() -> AppException.notFound("Prestation non trouvée"));
        if (b.type() != null) p.setType(b.type());
        if (b.statut() != null) {
            try {
                p.setStatut(StatutPrestation.valueOf(b.statut()));
            } catch (IllegalArgumentException e) {
                throw AppException.badRequest("Statut de prestation invalide: " + b.statut());
            }
        }
        if (b.resultat() != null) p.setResultat(b.resultat());
        if (b.date_realisation() != null && !b.date_realisation().isBlank()) p.setDateRealisation(Dates.parseRequired(b.date_realisation(), "Date invalide"));
        return ApiResponse.success(view(prestations.save(p), false), "Prestation mise à jour avec succès");
    }

    @RequireAuth(roles = {"admin", "medecin"})
    @DeleteMapping("/{id}")
    @Transactional
    public Map<String, Object> delete(@PathVariable Integer id) {
        Prestation p = prestations.findByIdAndIsArchivedFalse(id).orElseThrow(() -> AppException.notFound("Prestation non trouvée"));
        p.setIsArchived(true);
        p.setArchivedAt(Instant.now());
        prestations.save(p);
        return ApiResponse.success(null, "Prestation archivée avec succès");
    }
}
