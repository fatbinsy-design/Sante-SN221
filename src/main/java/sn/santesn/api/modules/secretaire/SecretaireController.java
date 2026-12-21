package sn.santesn.api.modules.secretaire;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import sn.santesn.api.common.ApiResponse;
import sn.santesn.api.common.AppException;
import sn.santesn.api.common.J;
import sn.santesn.api.common.Views;
import sn.santesn.api.domain.entity.*;
import sn.santesn.api.domain.enums.StatutRendezVous;
import sn.santesn.api.domain.repository.*;
import sn.santesn.api.modules.notification.NotificationService;
import sn.santesn.api.modules.rendezvous.RendezVousController.ReasonBody;
import sn.santesn.api.modules.rendezvous.RendezVousService;
import sn.santesn.api.modules.rendezvous.SlotAvailability.DayAvailability;
import sn.santesn.api.security.AuthUser;
import sn.santesn.api.security.CurrentUser;
import sn.santesn.api.security.RequireAuth;

/** Espace secrétaire : traitement des demandes de rendez-vous du médecin auquel elle est assignée. */
@Tag(name = "Secrétaire")
@RestController
@RequestMapping("/api/v1/secretaire")
@RequireAuth(roles = {"secretaire"})
public class SecretaireController {

    private static final DateTimeFormatter FR = DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZoneOffset.UTC);

    private final SecretaireRepository secretaires;
    private final RendezVousRepository rdvs;
    private final PatientRepository patients;
    private final MedecinRepository medecins;
    private final UserRepository users;
    private final ConsultationRepository consultations;
    private final RendezVousService rdvService;
    private final NotificationService notifications;

    public SecretaireController(SecretaireRepository secretaires, RendezVousRepository rdvs, PatientRepository patients,
                                MedecinRepository medecins, UserRepository users, ConsultationRepository consultations,
                                RendezVousService rdvService, NotificationService notifications) {
        this.secretaires = secretaires;
        this.rdvs = rdvs;
        this.patients = patients;
        this.medecins = medecins;
        this.users = users;
        this.consultations = consultations;
        this.rdvService = rdvService;
        this.notifications = notifications;
    }

    private Secretaire scope() {
        return secretaires.findFirstByUserIdAndIsArchivedFalse(CurrentUser.get().id())
                .orElseThrow(() -> AppException.forbidden("Accès refusé"));
    }

    /** Patient/médecin avec leur compte utilisateur (sans mot de passe). */
    private Map<String, Object> rdvWithPeople(RendezVous r) {
        Map<String, Object> m = Views.rendezVous(r);
        m.put("patient", patients.findById(r.getPatientId()).map(p -> {
            Map<String, Object> pm = Views.patient(p);
            pm.put("user", users.findById(p.getUserId()).map(Views::user).orElse(null));
            return pm;
        }).orElse(null));
        m.put("medecin", medecins.findById(r.getMedecinId()).map(md -> {
            Map<String, Object> mm = Views.medecin(md);
            mm.put("user", users.findById(md.getUserId()).map(Views::user).orElse(null));
            return mm;
        }).orElse(null));
        return m;
    }

    /** Pour chaque demande en attente, indique si le créneau est encore libre. */
    private Map<String, Object> withAvailability(RendezVous r, Map<String, Object> m) {
        if (r.getStatut() != StatutRendezVous.en_attente) {
            m.put("canValidate", null);
            m.put("validationReason", null);
            m.put("disponibiliteValidation", null);
            return m;
        }
        DayAvailability d = rdvService.getDisponibilitePourCreneau(r.getMedecinId(), r.getDate(), r.getHeure(), r.getId());
        m.put("canValidate", d.available());
        m.put("validationReason", d.reason());
        m.put("disponibiliteValidation", d);
        return m;
    }

    private void notifyAction(Integer rdvId, boolean confirmed, String raison) {
        RendezVous r = rdvs.findById(rdvId).orElse(null);
        if (r == null) return;
        Patient p = patients.findById(r.getPatientId()).orElse(null);
        Medecin md = medecins.findById(r.getMedecinId()).orElse(null);
        String base = "RDV " + r.getNumero() + " le " + FR.format(r.getDate()) + " à " + r.getHeure();
        if (p != null) {
            notifications.notify(p.getUserId(), confirmed ? "Rendez-vous confirmé" : "Rendez-vous rejeté",
                    confirmed ? base + " a été confirmé par le secrétariat."
                            : base + " a été rejeté" + (raison != null && !raison.isBlank() ? " (" + raison + ")" : "") + ".");
        }
        if (md != null) {
            notifications.notify(md.getUserId(), confirmed ? "Nouveau rendez-vous confirmé" : "Rendez-vous annulé",
                    confirmed ? base + " est désormais confirmé et visible dans votre planning."
                            : base + " a été annulé par le secrétariat.");
        }
    }

    // ==================== TABLEAU DE BORD ====================

    @GetMapping("/demandes/{id}/disponibilite")
    @Transactional(readOnly = true)
    public Map<String, Object> disponibilite(@PathVariable Integer id) {
        Secretaire s = scope();
        if (s.getMedecinId() == null) throw AppException.forbidden("Aucun médecin assigné");
        RendezVous r = rdvs.findById(id).orElseThrow(() -> AppException.notFound("Rendez-vous non trouvé"));
        if (!r.getMedecinId().equals(s.getMedecinId())) throw AppException.forbidden("Accès interdit pour ce rendez-vous");
        return ApiResponse.success(rdvService.getDisponibilitePourValidation(id));
    }

    @GetMapping("/dashboard/appointments/all")
    @Transactional(readOnly = true)
    public Map<String, Object> allAppointments() {
        Secretaire s = scope();
        if (s.getMedecinId() == null) return ApiResponse.success(List.of());
        return ApiResponse.success(rdvs.findByMedecinIdOrderByDateDesc(s.getMedecinId()).stream().map(r -> {
            Map<String, Object> m = rdvWithPeople(r);
            m.put("consultation", consultations.findByRendezVousId(r.getId()).map(Views::consultation).orElse(null));
            return withAvailability(r, m);
        }).toList());
    }

    @GetMapping("/dashboard/demandes")
    @Transactional(readOnly = true)
    public Map<String, Object> demandes() {
        Secretaire s = scope();
        if (s.getMedecinId() == null) return ApiResponse.success(List.of());
        return ApiResponse.success(rdvs.findByMedecinIdAndStatutOrderByCreatedAtDesc(s.getMedecinId(), StatutRendezVous.en_attente)
                .stream().map(r -> withAvailability(r, rdvWithPeople(r))).toList());
    }

    @GetMapping("/dashboard/patients")
    @Transactional(readOnly = true)
    public Map<String, Object> patients() {
        Secretaire s = scope();
        if (s.getMedecinId() == null) return ApiResponse.success(List.of());
        return ApiResponse.success(patients.findActiveWithRdvForMedecin(s.getMedecinId()).stream()
                .map(p -> users.findById(p.getUserId()).map(u -> {
                    Map<String, Object> m = Views.user(u);
                    m.put("patient", Views.patient(p));
                    return m;
                }).orElse(null))
                .filter(m -> m != null)
                .sorted((a, b) -> ((Instant) b.get("createdAt")).compareTo((Instant) a.get("createdAt")))
                .toList());
    }

    @GetMapping("/dashboard/medecins")
    @Transactional(readOnly = true)
    public Map<String, Object> medecins() {
        Secretaire s = scope();
        if (s.getMedecinId() == null) return ApiResponse.success(List.of());
        return ApiResponse.success(medecins.findByIdAndIsArchivedFalse(s.getMedecinId()).stream()
                .map(md -> users.findById(md.getUserId()).map(u -> {
                    Map<String, Object> m = Views.user(u);
                    m.put("medecin", Views.medecin(md));
                    return m;
                }).orElse(null))
                .filter(m -> m != null).toList());
    }

    @GetMapping("/dashboard/stats")
    @Transactional(readOnly = true)
    public Map<String, Object> stats() {
        Secretaire s = scope();
        if (s.getMedecinId() == null) {
            return ApiResponse.success(J.of("totalRendezVous", 0, "rendezVousAujourdhui", 0, "demandesEnAttente", 0, "totalPatients", 0));
        }
        Integer mid = s.getMedecinId();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Instant start = today.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant end = today.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        return ApiResponse.success(J.of(
                "totalRendezVous", rdvs.countByMedecinId(mid),
                "rendezVousAujourdhui", rdvs.countByMedecinIdAndDateGreaterThanEqualAndDateLessThan(mid, start, end),
                "demandesEnAttente", rdvs.countByMedecinIdAndStatut(mid, StatutRendezVous.en_attente),
                "totalPatients", patients.findActiveWithRdvForMedecin(mid).size()));
    }

    // ==================== ACTIONS SUR LES RENDEZ-VOUS ====================

    private Map<String, Object> confirmer(Integer id, String message) {
        AuthUser user = CurrentUser.get();
        Map<String, Object> rdv = rdvService.confirmer(id, user);
        notifyAction(id, true, null);
        return ApiResponse.success(rdv, message);
    }

    private Map<String, Object> annuler(Integer id, ReasonBody body, String message) {
        String raison = body == null ? null : body.raison();
        Map<String, Object> rdv = rdvService.annulerAvecContexte(id, CurrentUser.get(), raison);
        notifyAction(id, false, raison);
        return ApiResponse.success(rdv, message);
    }

    @PutMapping("/rendez-vous/{id}/valider")
    @Transactional
    public Map<String, Object> valider(@PathVariable Integer id) {
        return confirmer(id, "Rendez-vous validé");
    }

    @PutMapping("/rendez-vous/{id}/confirmer")
    @Transactional
    public Map<String, Object> confirmerRdv(@PathVariable Integer id) {
        return confirmer(id, "Rendez-vous confirmé");
    }

    @PutMapping("/rendez-vous/{id}/rejeter")
    @Transactional
    public Map<String, Object> rejeter(@PathVariable Integer id, @Valid @RequestBody(required = false) ReasonBody b) {
        return annuler(id, b, "Rendez-vous annulé");
    }

    @PutMapping("/rendez-vous/{id}/annuler")
    @Transactional
    public Map<String, Object> annulerRdv(@PathVariable Integer id, @Valid @RequestBody(required = false) ReasonBody b) {
        return annuler(id, b, "Rendez-vous annulé");
    }

    @RequestMapping(value = "/demandes/{id}/valider", method = RequestMethod.PUT)
    @Transactional
    public Map<String, Object> validerDemande(@PathVariable Integer id) {
        return confirmer(id, "Demande validée");
    }

    @PostMapping("/demandes/{id}/approuver")
    @Transactional
    public Map<String, Object> approuverDemande(@PathVariable Integer id) {
        return confirmer(id, "Demande validée");
    }

    @PutMapping("/demandes/{id}/rejeter")
    @Transactional
    public Map<String, Object> rejeterDemande(@PathVariable Integer id, @Valid @RequestBody(required = false) ReasonBody b) {
        return annuler(id, b, "Demande rejetée");
    }

    @PostMapping("/demandes/{id}/refuser")
    @Transactional
    public Map<String, Object> refuserDemande(@PathVariable Integer id, @Valid @RequestBody(required = false) ReasonBody b) {
        return annuler(id, b, "Demande rejetée");
    }
}
