package sn.santesn.api.modules.rendezvous;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.santesn.api.common.AppException;
import sn.santesn.api.common.Dates;
import sn.santesn.api.common.Includes;
import sn.santesn.api.common.J;
import sn.santesn.api.common.Views;
import sn.santesn.api.domain.entity.CreneauDisponible;
import sn.santesn.api.domain.entity.RendezVous;
import sn.santesn.api.domain.entity.RendezVousTransitionLog;
import sn.santesn.api.domain.entity.Secretaire;
import sn.santesn.api.domain.enums.Role;
import sn.santesn.api.domain.enums.StatutRendezVous;
import sn.santesn.api.domain.enums.TypeRendezVous;
import sn.santesn.api.domain.repository.CreneauDisponibleRepository;
import sn.santesn.api.domain.repository.MedecinRepository;
import sn.santesn.api.domain.repository.RendezVousRepository;
import sn.santesn.api.domain.repository.RendezVousTransitionLogRepository;
import sn.santesn.api.domain.repository.SecretaireRepository;
import sn.santesn.api.modules.rendezvous.SlotAvailability.DayAvailability;
import sn.santesn.api.security.AuthUser;

/**
 * Règles métier des rendez-vous : disponibilités, création, confirmation, paiement, annulation,
 * avec contrôle des transitions d'état et journalisation de chaque changement de statut.
 */
@Service
public class RendezVousService {

    private static final Logger log = LoggerFactory.getLogger(RendezVousService.class);

    private final RendezVousRepository rdvRepo;
    private final CreneauDisponibleRepository creneauRepo;
    private final MedecinRepository medecinRepo;
    private final SecretaireRepository secretaireRepo;
    private final RendezVousTransitionLogRepository logRepo;
    private final Includes includes;

    public RendezVousService(RendezVousRepository rdvRepo, CreneauDisponibleRepository creneauRepo,
                             MedecinRepository medecinRepo,
                             SecretaireRepository secretaireRepo, RendezVousTransitionLogRepository logRepo,
                             Includes includes) {
        this.rdvRepo = rdvRepo;
        this.creneauRepo = creneauRepo;
        this.medecinRepo = medecinRepo;
        this.secretaireRepo = secretaireRepo;
        this.logRepo = logRepo;
        this.includes = includes;
    }

    // ==================== DISPONIBILITÉS ====================

    List<String> getActiveCreneauxHeures(Integer medecinId, Instant date) {
        int jour = Dates.utcJsDay(date);
        List<String> heures = creneauRepo.findByMedecinIdAndJourAndActifTrueOrderByHeureAsc(medecinId, jour)
                .stream().map(CreneauDisponible::getHeure).toList();
        if (!heures.isEmpty()) return heures;
        // Valeurs par défaut quand le médecin n'a pas encore configuré ses créneaux (lundi → vendredi)
        if (jour >= 1 && jour <= 5) return SlotAvailability.DEFAULT_WEEKDAY_CRENEAUX_HEURES;
        return List.of();
    }

    List<String> getExistingHeures(Integer medecinId, Instant date, Integer excludeId) {
        return rdvRepo.findActiveOnDay(medecinId, Dates.startOfUtcDay(date), Dates.endOfUtcDay(date)).stream()
                .filter(r -> excludeId == null || !r.getId().equals(excludeId))
                .map(RendezVous::getHeure)
                .toList();
    }

    @Transactional(readOnly = true)
    public DayAvailability getDisponibilitePourCreneau(Integer medecinId, Instant date, String heure, Integer excludeId) {
        return SlotAvailability.compute(getActiveCreneauxHeures(medecinId, date),
                getExistingHeures(medecinId, date, excludeId), heure);
    }

    @Transactional(readOnly = true)
    public DayAvailability getDisponibilitePourValidation(Integer rdvId) {
        RendezVous rdv = findEntity(rdvId);
        return getDisponibilitePourCreneau(rdv.getMedecinId(), rdv.getDate(), rdv.getHeure(), rdv.getId());
    }

    @Transactional(readOnly = true)
    public List<String> getCreneauxDisponibles(Integer medecinId, Instant date) {
        return getDisponibilitePourCreneau(medecinId, date, null, null).creneauxDisponibles();
    }

    // ==================== LECTURE ====================

    public RendezVous findEntity(Integer id) {
        return rdvRepo.findById(id).orElseThrow(() -> AppException.notFound("Rendez-vous non trouvé"));
    }

    public Map<String, Object> withPatientMedecin(RendezVous r) {
        Map<String, Object> m = Views.rendezVous(r);
        m.put("patient", includes.patientWithUser(r.getPatientId()));
        m.put("medecin", includes.medecinWithUser(r.getMedecinId()));
        return m;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> findById(Integer id) {
        RendezVous r = findEntity(id);
        Map<String, Object> m = withPatientMedecin(r);
        m.put("consultation", includes.consultationOfRdv(r.getId()));
        m.put("paiement", includes.paiementOfRdv(r.getId()));
        return m;
    }

    @Transactional(readOnly = true)
    public Page<Map<String, Object>> findAll(int page, int limit, String statut, Integer patientId, Integer medecinId) {
        Specification<RendezVous> spec = (root, q, cb) -> cb.conjunction();
        if (statut != null && !statut.isBlank()) {
            StatutRendezVous s = parseStatut(statut);
            spec = spec.and((root, q, cb) -> cb.equal(root.get("statut"), s));
        }
        if (patientId != null && patientId > 0) spec = spec.and((root, q, cb) -> cb.equal(root.get("patientId"), patientId));
        if (medecinId != null && medecinId > 0) spec = spec.and((root, q, cb) -> cb.equal(root.get("medecinId"), medecinId));
        PageRequest pr = PageRequest.of(page - 1, limit, Sort.by(Sort.Order.asc("date"), Sort.Order.asc("heure")));
        return rdvRepo.findAll(spec, pr).map(this::withPatientMedecin);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> mesRendezVous(Integer patientId) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (RendezVous r : rdvRepo.findByPatientIdOrderByDateDescHeureDesc(patientId)) {
            Map<String, Object> m = Views.rendezVous(r);
            m.put("medecin", includes.medecinWithUser(r.getMedecinId()));
            m.put("consultation", includes.consultationOfRdv(r.getId()));
            out.add(m);
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> medecinList(Integer medecinId) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (RendezVous r : rdvRepo.findByMedecinIdOrderByDateAscHeureAsc(medecinId)) {
            Map<String, Object> m = Views.rendezVous(r);
            m.put("patient", includes.patientWithUser(r.getPatientId()));
            m.put("consultation", includes.consultationOfRdv(r.getId()));
            out.add(m);
        }
        return out;
    }

    // ==================== CRÉATION ====================

    public record CreateCommand(Integer patientId, Integer medecinId, Instant date, String heure, String type,
                                String motif, String prestationType, boolean urgentIa) {}

    @Transactional
    public Map<String, Object> create(CreateCommand c) {
        // Le verrou est conservé jusqu'au commit : deux créations simultanées pour le même
        // médecin ne peuvent pas toutes deux valider le même créneau libre.
        medecinRepo.findActiveByIdForUpdate(c.medecinId())
                .orElseThrow(() -> AppException.notFound("Médecin non trouvé"));
        DayAvailability dispo = getDisponibilitePourCreneau(c.medecinId(), c.date(), c.heure(), null);
        if (!dispo.available()) {
            throw AppException.badRequest(dispo.reason() != null ? dispo.reason() : "Le médecin n'est pas disponible à cette heure");
        }
        RendezVous r = new RendezVous();
        r.setNumero(generateNumero());
        r.setPatientId(c.patientId());
        r.setMedecinId(c.medecinId());
        r.setDate(c.date());
        r.setHeure(c.heure());
        r.setType(TypeRendezVous.valueOf(c.type()));
        r.setUrgentIa(c.urgentIa());
        r.setMotif(c.motif());
        r.setPrestationType(c.prestationType());
        r.setStatut(StatutRendezVous.en_attente);
        r = rdvRepo.save(r);
        return withPatientMedecin(r);
    }

    public static String generateNumero() {
        return "RDV-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 9);
    }

    // ==================== TRANSITIONS ====================

    private void assertTransitionAllowed(StatutRendezVous current, StatutRendezVous next) {
        if (current == next) throw AppException.badRequest("Le rendez-vous est déjà au statut " + next);
        if (!RendezVousTransitions.canTransition(current, next)) {
            throw AppException.badRequest("Transition invalide: " + current + " -> " + next);
        }
    }

    private void assertOwnerForPatient(RendezVous r, AuthUser actor) {
        if (actor.patientId() == null || !actor.patientId().equals(r.getPatientId())) {
            throw AppException.forbidden("Accès interdit pour ce rendez-vous");
        }
    }

    private void assertOwnerForMedecin(RendezVous r, AuthUser actor) {
        if (actor.medecinId() == null || !actor.medecinId().equals(r.getMedecinId())) {
            throw AppException.forbidden("Accès interdit pour ce rendez-vous");
        }
    }

    /** Une secrétaire ne peut agir que sur les rendez-vous du médecin auquel elle est assignée. */
    public void assertOwnerForSecretaire(RendezVous r, AuthUser actor) {
        if (actor.secretaireId() == null) throw AppException.forbidden("Profil secrétaire requis");
        Integer medecinId = secretaireRepo.findByIdAndIsArchivedFalse(actor.secretaireId())
                .map(Secretaire::getMedecinId).orElse(null);
        if (medecinId == null || !medecinId.equals(r.getMedecinId())) {
            throw AppException.forbidden("Accès interdit pour ce rendez-vous");
        }
    }

    private void logTransition(Integer rdvId, StatutRendezVous from, StatutRendezVous to, AuthUser actor, String reason) {
        try {
            RendezVousTransitionLog entry = new RendezVousTransitionLog();
            entry.setRendezVousId(rdvId);
            entry.setFromStatut(from);
            entry.setToStatut(to);
            entry.setActorRole(parseRole(actor.role()));
            entry.setActorUserId(actor.id());
            entry.setReason(reason);
            entry.setMetadata(J.of("actorPatientId", actor.patientId(), "actorMedecinId", actor.medecinId(),
                    "actorSecretaireId", actor.secretaireId()));
            logRepo.save(entry);
        } catch (Exception e) {
            // Le journal d'audit ne doit pas bloquer le parcours métier
            log.warn("[Audit] Impossible d'écrire le log de transition RDV: {}", e.getMessage());
        }
    }

    /** Annulation possible par le patient uniquement si le rendez-vous est dans plus de 48 h. */
    boolean peutAnnuler(RendezVous r) {
        if (r.getStatut() == StatutRendezVous.annule) return false;
        Instant datetime;
        try {
            datetime = LocalDateTime.parse(Dates.isoDate(r.getDate()) + "T" + r.getHeure()).toInstant(ZoneOffset.UTC);
        } catch (Exception e) {
            return false;
        }
        double diffHeures = (datetime.toEpochMilli() - System.currentTimeMillis()) / (1000.0 * 60 * 60);
        return diffHeures >= 48;
    }

    @Transactional
    public Map<String, Object> annulerAvecContexte(Integer id, AuthUser actor, String raison) {
        RendezVous r = findEntity(id);
        StatutRendezVous from = r.getStatut();
        assertTransitionAllowed(from, StatutRendezVous.annule);
        if (!actor.isPatient() && (raison == null || raison.isBlank())) {
            throw AppException.badRequest("La raison de rejet/annulation est obligatoire");
        }
        if (actor.isPatient()) {
            assertOwnerForPatient(r, actor);
            if (!peutAnnuler(r)) throw AppException.badRequest("Impossible d'annuler ce rendez-vous (délai < 48h)");
        } else if (actor.isMedecin()) {
            assertOwnerForMedecin(r, actor);
        } else if (actor.isSecretaire()) {
            assertOwnerForSecretaire(r, actor);
        } else if (!actor.isAdmin()) {
            throw AppException.forbidden("Rôle non autorisé pour cette action");
        }
        String reason = raison == null ? null : raison.trim();
        String trace = actor.id() != null ? actor.role() + "#" + actor.id() : actor.role();
        r.setStatut(StatutRendezVous.annule);
        r.setRaisonRefus(reason != null && !reason.isEmpty() ? "[" + trace + "] " + reason : null);
        r = rdvRepo.save(r);
        logTransition(id, from, StatutRendezVous.annule, actor, reason);
        return Views.rendezVous(r);
    }

    @Transactional
    public Map<String, Object> confirmer(Integer id, AuthUser actor) {
        RendezVous r = findEntity(id);
        StatutRendezVous from = r.getStatut();
        assertTransitionAllowed(from, StatutRendezVous.confirme);
        if (!actor.isSecretaire()) throw AppException.forbidden("Seule une secrétaire peut confirmer ce rendez-vous");
        assertOwnerForSecretaire(r, actor);
        DayAvailability dispo = getDisponibilitePourCreneau(r.getMedecinId(), r.getDate(), r.getHeure(), r.getId());
        if (!dispo.available()) {
            throw AppException.badRequest("Validation impossible: " + (dispo.reason() != null ? dispo.reason() : "médecin non disponible"));
        }
        r.setStatut(StatutRendezVous.confirme);
        r.setRaisonRefus(null);
        r = rdvRepo.save(r);
        logTransition(id, from, StatutRendezVous.confirme, actor, null);
        return Views.rendezVous(r);
    }

    @Transactional
    public Map<String, Object> payer(Integer id, AuthUser actor) {
        RendezVous r = findEntity(id);
        StatutRendezVous from = r.getStatut();
        assertTransitionAllowed(from, StatutRendezVous.paye);
        if (actor.isPatient()) {
            assertOwnerForPatient(r, actor);
        } else if (actor.isSecretaire()) {
            assertOwnerForSecretaire(r, actor);
        } else if (!actor.isAdmin()) {
            throw AppException.forbidden("Rôle non autorisé pour enregistrer ce paiement");
        }
        r.setStatut(StatutRendezVous.paye);
        r = rdvRepo.save(r);
        logTransition(id, from, StatutRendezVous.paye, actor, null);
        return Views.rendezVous(r);
    }

    /** Passage au statut "termine" (fin de consultation), avec journalisation. */
    @Transactional
    public void marquerTermine(RendezVous r, AuthUser actor) {
        StatutRendezVous from = r.getStatut();
        if (!RendezVousTransitions.canTransition(from, StatutRendezVous.termine)) return;
        r.setStatut(StatutRendezVous.termine);
        rdvRepo.save(r);
        logTransition(r.getId(), from, StatutRendezVous.termine, actor, null);
    }

    /**
     * Change le statut sans contrôle de transition (utilisé par les flux de paiement, comme l'API Node)
     * mais conserve la traçabilité dans le journal des transitions.
     */
    @Transactional
    public void appliquerStatut(RendezVous r, StatutRendezVous to, AuthUser actor, String reason) {
        StatutRendezVous from = r.getStatut();
        if (from == to) return;
        r.setStatut(to);
        rdvRepo.save(r);
        logTransition(r.getId(), from, to, actor, reason);
    }

    public static final AuthUser SYSTEM_ACTOR = new AuthUser(null, null, "system", null, null, null);

    // ==================== OUTILS ====================

    public static StatutRendezVous parseStatut(String s) {
        try {
            return StatutRendezVous.valueOf(s);
        } catch (IllegalArgumentException e) {
            throw AppException.badRequest("Statut invalide: " + s);
        }
    }

    private static Role parseRole(String role) {
        try {
            return role == null ? null : Role.valueOf(role);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
