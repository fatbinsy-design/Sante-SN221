package sn.santesn.api.modules.rendezvous;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import sn.santesn.api.common.ApiResponse;
import sn.santesn.api.common.AppException;
import sn.santesn.api.common.Dates;
import sn.santesn.api.domain.entity.Medecin;
import sn.santesn.api.domain.entity.Patient;
import sn.santesn.api.domain.entity.PatientTriageEvaluation;
import sn.santesn.api.domain.entity.RendezVous;
import sn.santesn.api.domain.repository.MedecinRepository;
import sn.santesn.api.domain.repository.PatientRepository;
import sn.santesn.api.domain.repository.PatientTriageEvaluationRepository;
import sn.santesn.api.domain.repository.SecretaireRepository;
import sn.santesn.api.security.AuthUser;
import sn.santesn.api.security.CurrentUser;
import sn.santesn.api.security.RequireAuth;

@Tag(name = "Rendez-vous")
@RestController
@RequestMapping("/api/v1/rendez-vous")
public class RendezVousController {

    public record CreateRendezVousRequest(
            @NotNull(message = "Le champ \"medecin_id\" est obligatoire") @Positive(message = "ID médecin invalide") Integer medecin_id,
            @NotBlank(message = "Le champ \"date\" est obligatoire") String date,
            @NotNull(message = "Le champ \"heure\" est obligatoire") @Pattern(regexp = "^([01]\\d|2[0-3]):([0-5]\\d)$", message = "Format heure invalide (HH:mm requis)") String heure,
            @Size(max = 500) String motif,
            @NotNull(message = "Type de rendez-vous invalide") @Pattern(regexp = "en_ligne|presentiel|prestation", message = "Type de rendez-vous invalide") String type,
            Boolean urgent_ia,
            @Positive Integer triage_evaluation_id,
            String specialite,
            String prestation_type) {

        @AssertTrue(message = "Le type de prestation est requis pour un rendez-vous de type prestation")
        public boolean isPrestationTypeProvided() {
            return !"prestation".equals(type) || (prestation_type != null && !prestation_type.isBlank());
        }

        @AssertTrue(message = "Date invalide")
        public boolean isDateValid() {
            return date == null || Dates.parseOrNull(date) != null;
        }
    }

    public record ReasonBody(@Size(max = 500) String raison, @Size(max = 500) String raison_refus) {
        public String value() {
            if (raison_refus != null && !raison_refus.isBlank()) return raison_refus;
            return raison;
        }
    }

    private final RendezVousService service;
    private final PatientRepository patients;
    private final MedecinRepository medecins;
    private final SecretaireRepository secretaires;
    private final PatientTriageEvaluationRepository triages;

    public RendezVousController(RendezVousService service, PatientRepository patients, MedecinRepository medecins,
                                SecretaireRepository secretaires, PatientTriageEvaluationRepository triages) {
        this.service = service;
        this.patients = patients;
        this.medecins = medecins;
        this.secretaires = secretaires;
        this.triages = triages;
    }

    @GetMapping("/creneaux-disponibles")
    public Map<String, Object> creneauxDisponibles(@RequestParam Integer medecinId, @RequestParam String date) {
        if (medecinId <= 0) throw AppException.badRequest("medecinId invalide");
        Instant d = Dates.parseRequired(date, "Date invalide");
        return ApiResponse.success(service.getCreneauxDisponibles(medecinId, d));
    }

    @RequireAuth(roles = {"admin", "secretaire"})
    @GetMapping
    public Map<String, Object> findAll(@RequestParam(required = false) Integer page,
                                       @RequestParam(required = false) Integer limit,
                                       @RequestParam(required = false) String statut,
                                       @RequestParam(required = false) Integer patientId,
                                       @RequestParam(required = false) Integer medecinId) {
        int p = page != null && page > 0 ? page : 1;
        int l = limit != null && limit > 0 ? limit : 15;
        Page<Map<String, Object>> result = service.findAll(p, l, statut, patientId, medecinId);
        return ApiResponse.paginated(result.getContent(), result.getTotalElements(), p, l);
    }

    /** Création par le patient : une pré-évaluation IA est obligatoire et la spécialité doit correspondre. */
    @RequireAuth(roles = {"patient"})
    @PostMapping
    @Transactional
    public ResponseEntity<Map<String, Object>> create(@Valid @RequestBody CreateRendezVousRequest body) {
        AuthUser user = CurrentUser.get();
        Patient patient = patients.findFirstByUserId(user.id())
                .orElseThrow(() -> AppException.forbidden("Profil patient requis"));
        if (body.triage_evaluation_id() == null) {
            throw AppException.badRequest("Une pré-évaluation IA est requise avant de prendre un rendez-vous");
        }
        PatientTriageEvaluation triage = triages.findByIdAndPatientId(body.triage_evaluation_id(), patient.getId())
                .orElseThrow(() -> AppException.badRequest("Évaluation IA introuvable pour ce patient"));

        String conseillee = triage.getSpecialiteConseillee();
        if (conseillee != null && !conseillee.isEmpty() && !"prestation".equals(body.type())) {
            Medecin medecin = medecins.findById(body.medecin_id())
                    .orElseThrow(() -> AppException.badRequest("Médecin introuvable"));
            if (!conseillee.equals(medecin.getSpecialite())) {
                throw AppException.badRequest("L'IA recommande un médecin en " + conseillee
                        + ". Veuillez choisir un médecin de cette spécialité.");
            }
        }
        String motif = body.motif() != null && !body.motif().isEmpty() ? body.motif() : body.specialite();
        Map<String, Object> rdv = service.create(new RendezVousService.CreateCommand(
                patient.getId(), body.medecin_id(), Dates.parseRequired(body.date(), "Date invalide"), body.heure(),
                body.type(), motif, body.prestation_type(), Boolean.TRUE.equals(triage.getUrgent())));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(rdv, "Rendez-vous créé avec succès"));
    }

    @RequireAuth(roles = {"patient"})
    @GetMapping("/mes-rdv")
    public Map<String, Object> mesRendezVous() {
        Integer patientId = CurrentUser.get().patientId();
        if (patientId == null) throw AppException.forbidden("Profil patient requis");
        return ApiResponse.success(service.mesRendezVous(patientId));
    }

    @RequireAuth(roles = {"medecin"})
    @GetMapping("/medecin/list")
    public Map<String, Object> medecinList() {
        Integer medecinId = CurrentUser.get().medecinId();
        if (medecinId == null) throw AppException.forbidden("Profil médecin requis");
        return ApiResponse.success(service.medecinList(medecinId));
    }

    @RequireAuth(roles = {"secretaire"})
    @PostMapping("/{id}/confirmer")
    public Map<String, Object> confirmer(@PathVariable Integer id) {
        return ApiResponse.success(service.confirmer(id, CurrentUser.get()), "Rendez-vous confirmé");
    }

    @RequireAuth(roles = {"patient"})
    @PostMapping("/{id}/payer")
    public Map<String, Object> payer(@PathVariable Integer id) {
        return ApiResponse.success(service.payer(id, CurrentUser.get()), "Paiement enregistré");
    }

    /** Lecture d'un rendez-vous : chaque rôle ne voit que les rendez-vous qui le concernent. */
    @RequireAuth
    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public Map<String, Object> findById(@PathVariable Integer id) {
        AuthUser user = CurrentUser.get();
        RendezVous rdv = service.findEntity(id);
        if (user.isPatient() && (user.patientId() == null || !user.patientId().equals(rdv.getPatientId()))) {
            throw AppException.forbidden("Accès interdit");
        }
        if (user.isMedecin() && (user.medecinId() == null || !user.medecinId().equals(rdv.getMedecinId()))) {
            throw AppException.forbidden("Accès interdit");
        }
        if (user.isSecretaire()) {
            if (user.secretaireId() == null) throw AppException.forbidden("Profil secrétaire requis");
            Integer medecinId = secretaires.findByIdAndIsArchivedFalse(user.secretaireId())
                    .map(s -> s.getMedecinId()).orElse(null);
            if (medecinId == null || !medecinId.equals(rdv.getMedecinId())) throw AppException.forbidden("Accès interdit");
        }
        return ApiResponse.success(service.findById(id));
    }

    @RequireAuth
    @DeleteMapping("/{id}")
    public Map<String, Object> annuler(@PathVariable Integer id, @Valid @RequestBody(required = false) ReasonBody body) {
        String raison = body == null ? null : body.value();
        service.annulerAvecContexte(id, CurrentUser.get(), raison);
        return ApiResponse.success(null, "Rendez-vous annulé");
    }
}
