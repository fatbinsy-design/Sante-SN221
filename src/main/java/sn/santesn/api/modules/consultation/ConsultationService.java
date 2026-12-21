package sn.santesn.api.modules.consultation;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.santesn.api.common.AppEnv;
import sn.santesn.api.common.AppException;
import sn.santesn.api.common.Dates;
import sn.santesn.api.common.J;
import sn.santesn.api.common.Views;
import sn.santesn.api.domain.entity.Consultation;
import sn.santesn.api.domain.entity.ConsultationPresence;
import sn.santesn.api.domain.entity.Ordonnance;
import sn.santesn.api.domain.entity.Prestation;
import sn.santesn.api.domain.entity.RendezVous;
import sn.santesn.api.domain.enums.Role;
import sn.santesn.api.domain.enums.StatutConsultation;
import sn.santesn.api.domain.enums.StatutRendezVous;
import sn.santesn.api.domain.repository.*;
import sn.santesn.api.security.AuthUser;

/**
 * Consultations : démarrage depuis un rendez-vous payé, téléconsultation Jitsi Meet,
 * présence des participants (ping toutes les 30 s), mise à jour et archivage.
 */
@Service
public class ConsultationService {

    private static final Logger log = LoggerFactory.getLogger(ConsultationService.class);

    private final ConsultationRepository consultations;
    private final ConsultationPresenceRepository presences;
    private final RendezVousRepository rdvs;
    private final PatientRepository patients;
    private final MedecinRepository medecins;
    private final SecretaireRepository secretaires;
    private final OrdonnanceRepository ordonnances;
    private final MedicamentOnOrdonnanceRepository medOnOrd;
    private final MedicamentRepository medicaments;
    private final PrestationRepository prestations;
    private final UserRepository users;
    private final AppEnv env;

    public ConsultationService(ConsultationRepository consultations, ConsultationPresenceRepository presences,
                               RendezVousRepository rdvs, PatientRepository patients, MedecinRepository medecins,
                               SecretaireRepository secretaires, OrdonnanceRepository ordonnances,
                               MedicamentOnOrdonnanceRepository medOnOrd, MedicamentRepository medicaments,
                               PrestationRepository prestations, UserRepository users, AppEnv env) {
        this.consultations = consultations;
        this.presences = presences;
        this.rdvs = rdvs;
        this.patients = patients;
        this.medecins = medecins;
        this.secretaires = secretaires;
        this.ordonnances = ordonnances;
        this.medOnOrd = medOnOrd;
        this.medicaments = medicaments;
        this.prestations = prestations;
        this.users = users;
        this.env = env;
    }

    // ==================== VUES ====================

    private Map<String, Object> userIdEmailName(Integer userId) {
        return users.findById(userId).map(u -> J.of("id", u.getId(), "email", u.getEmail(), "name", u.getName())).orElse(null);
    }

    private Map<String, Object> patientWithUser(Integer id) {
        return patients.findById(id).map(p -> {
            Map<String, Object> m = Views.patient(p);
            m.put("user", userIdEmailName(p.getUserId()));
            return m;
        }).orElse(null);
    }

    private Map<String, Object> medecinWithUser(Integer id) {
        return medecins.findById(id).map(md -> {
            Map<String, Object> m = Views.medecin(md);
            m.put("user", userIdEmailName(md.getUserId()));
            return m;
        }).orElse(null);
    }

    private List<Map<String, Object>> activePrestations(Integer consultationId) {
        return prestations.findByConsultationIdAndIsArchivedFalse(consultationId).stream().map(Views::prestation).toList();
    }

    private Map<String, Object> ordonnanceOf(Integer consultationId) {
        return ordonnances.findByConsultationId(consultationId).map(Views::ordonnance).orElse(null);
    }

    private Map<String, Object> listView(Consultation c, boolean withRdv) {
        Map<String, Object> m = Views.consultation(c);
        m.put("patient", patientWithUser(c.getPatientId()));
        m.put("medecin", medecinWithUser(c.getMedecinId()));
        if (withRdv) m.put("rendezVous", c.getRendezVousId() == null ? null : rdvs.findById(c.getRendezVousId()).map(Views::rendezVous).orElse(null));
        m.put("ordonnance", ordonnanceOf(c.getId()));
        m.put("prestations", activePrestations(c.getId()));
        return m;
    }

    private Map<String, Object> simpleView(Consultation c) {
        Map<String, Object> m = Views.consultation(c);
        m.put("patient", patients.findById(c.getPatientId()).map(Views::patient).orElse(null));
        m.put("medecin", medecins.findById(c.getMedecinId()).map(Views::medecin).orElse(null));
        m.put("rendezVous", c.getRendezVousId() == null ? null : rdvs.findById(c.getRendezVousId()).map(Views::rendezVous).orElse(null));
        return m;
    }

    // ==================== CONTRÔLE D'ACCÈS ====================

    /** Patient, médecin ou secrétaire du médecin concerné ; l'admin a accès à tout. */
    void assertAccess(Consultation c, AuthUser actor) {
        if (actor.isAdmin()) return;
        if (actor.isPatient()) {
            if (actor.patientId() == null || !actor.patientId().equals(c.getPatientId())) throw AppException.forbidden("Accès interdit à cette consultation");
            return;
        }
        if (actor.isMedecin()) {
            if (actor.medecinId() == null || !actor.medecinId().equals(c.getMedecinId())) throw AppException.forbidden("Accès interdit à cette consultation");
            return;
        }
        if (actor.isSecretaire()) {
            Integer medecinId = actor.secretaireId() == null ? null
                    : secretaires.findByIdAndIsArchivedFalse(actor.secretaireId()).map(s -> s.getMedecinId()).orElse(null);
            if (medecinId == null || !medecinId.equals(c.getMedecinId())) throw AppException.forbidden("Accès interdit à cette consultation");
            return;
        }
        throw AppException.forbidden("Accès interdit à cette consultation");
    }

    private Consultation findActive(Integer id) {
        return consultations.findByIdAndIsArchivedFalse(id).orElseThrow(() -> AppException.notFound("Consultation non trouvée"));
    }

    // ==================== VIDÉO (Jitsi Meet) ====================

    private Map<String, Object> buildVideoSession(Integer consultationId) {
        String base = env.get("VIDEO_CALL_BASE_URL", "https://meet.jit.si").replaceAll("/$", "");
        String room = "sante-sn-consult-" + consultationId;
        return J.of("room", room, "joinUrl", base + "/" + room);
    }

    @Transactional
    public Map<String, Object> startVideoSession(Integer id, AuthUser actor) {
        Consultation c = findActive(id);
        assertAccess(c, actor);
        if (!actor.isMedecin() && !actor.isAdmin()) throw AppException.forbidden("Seul le médecin peut démarrer l'appel vidéo");
        if (c.getStatut() == StatutConsultation.en_attente) {
            c.setStatut(StatutConsultation.en_cours);
            consultations.save(c);
        }
        if (c.getStatut() != StatutConsultation.en_cours && c.getStatut() != StatutConsultation.termine) {
            throw AppException.badRequest("Consultation non éligible à un appel vidéo");
        }
        return buildVideoSession(c.getId());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getVideoSession(Integer id, AuthUser actor) {
        Consultation c = findActive(id);
        assertAccess(c, actor);
        if (c.getStatut() != StatutConsultation.en_cours) throw AppException.badRequest("L'appel vidéo n'est pas encore disponible");
        return buildVideoSession(c.getId());
    }

    @Transactional
    public Map<String, Object> pingVideoPresence(Integer id, AuthUser actor) {
        if (actor.id() == null) throw AppException.unauthorized("Utilisateur non identifié");
        if (!actor.isPatient() && !actor.isMedecin()) throw AppException.forbidden("Rôle non autorisé pour la présence vidéo");
        Consultation c = findActive(id);
        assertAccess(c, actor);
        Role role = Role.valueOf(actor.role());
        ConsultationPresence p = presences.findByConsultationIdAndRole(id, role).orElseGet(() -> {
            ConsultationPresence np = new ConsultationPresence();
            np.setConsultationId(id);
            np.setRole(role);
            return np;
        });
        p.setUserId(actor.id());
        p.setLastSeenAt(Instant.now());
        presences.save(p);
        return J.of("ok", true);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getVideoPresence(Integer id, AuthUser actor) {
        Consultation c = findActive(id);
        assertAccess(c, actor);
        int timeout = env.getInt("VIDEO_PRESENCE_TIMEOUT_SECONDS", 30);
        Instant cutoff = Instant.now().minusSeconds(timeout);
        Instant patientSeen = presences.findByConsultationIdAndRole(id, Role.patient).map(ConsultationPresence::getLastSeenAt).orElse(null);
        Instant medecinSeen = presences.findByConsultationIdAndRole(id, Role.medecin).map(ConsultationPresence::getLastSeenAt).orElse(null);
        return J.of("timeoutSeconds", timeout,
                "patientOnline", patientSeen != null && !patientSeen.isBefore(cutoff),
                "medecinOnline", medecinSeen != null && !medecinSeen.isBefore(cutoff),
                "patientLastSeenAt", patientSeen,
                "medecinLastSeenAt", medecinSeen);
    }

    // ==================== CYCLE DE VIE ====================

    @Transactional
    public Map<String, Object> startFromRendezVous(Integer rdvId, AuthUser actor) {
        RendezVous r = rdvs.findById(rdvId).orElseThrow(() -> AppException.notFound("Rendez-vous non trouvé"));
        if (actor.isMedecin() && (actor.medecinId() == null || !actor.medecinId().equals(r.getMedecinId()))) {
            throw AppException.forbidden("Accès interdit à ce rendez-vous");
        }
        if (r.getStatut() != StatutRendezVous.paye) throw AppException.badRequest("Le rendez-vous doit être payé avant de démarrer la consultation");
        var existing = consultations.findByRendezVousId(r.getId());
        if (existing.isPresent()) {
            Consultation c = existing.get();
            if (c.getStatut() == StatutConsultation.en_attente) c.setStatut(StatutConsultation.en_cours);
            return simpleView(consultations.save(c));
        }
        Consultation c = new Consultation();
        c.setRendezVousId(r.getId());
        c.setPatientId(r.getPatientId());
        c.setMedecinId(r.getMedecinId());
        c.setDate(r.getDate());
        c.setHeure(r.getHeure());
        c.setType(r.getType().name());
        c.setStatut(StatutConsultation.en_cours);
        return simpleView(consultations.save(c));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> findAll(AuthUser actor) {
        List<Consultation> list = consultations.findByIsArchivedFalseOrderByCreatedAtDesc();
        if (!actor.isAdmin()) {
            list = list.stream().filter(c -> {
                try { assertAccess(c, actor); return true; } catch (AppException e) { return false; }
            }).toList();
        }
        return list.stream().map(c -> listView(c, true)).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> findById(Integer id, AuthUser actor) {
        Consultation c = findActive(id);
        assertAccess(c, actor);
        Map<String, Object> m = Views.consultation(c);
        m.put("patient", patientWithUser(c.getPatientId()));
        m.put("medecin", medecinWithUser(c.getMedecinId()));
        m.put("rendezVous", c.getRendezVousId() == null ? null : rdvs.findById(c.getRendezVousId()).map(Views::rendezVous).orElse(null));
        m.put("ordonnance", ordonnances.findByConsultationId(c.getId()).map(o -> {
            Map<String, Object> om = Views.ordonnance(o);
            om.put("medicaments", medOnOrd.findByOrdonnanceId(o.getId()).stream().map(mo -> {
                Map<String, Object> mm = Views.medicamentOnOrdonnance(mo);
                mm.put("medicament", medicaments.findById(mo.getMedicamentId()).map(Views::medicament).orElse(null));
                return mm;
            }).toList());
            return om;
        }).orElse(null));
        m.put("prestations", activePrestations(c.getId()));
        return m;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> findByPatientId(Integer patientId, AuthUser actor) {
        List<Consultation> rows = consultations.findByPatientIdAndIsArchivedFalseOrderByDateDesc(patientId);
        for (Consultation c : rows) assertAccess(c, actor);
        return rows.stream().map(c -> listView(c, false)).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> findByMedecinId(Integer medecinId, AuthUser actor) {
        List<Consultation> rows = consultations.findByMedecinIdAndIsArchivedFalseOrderByDateDesc(medecinId);
        for (Consultation c : rows) assertAccess(c, actor);
        return rows.stream().map(c -> listView(c, false)).toList();
    }

    @Transactional
    public Map<String, Object> create(Integer patientId, Integer medecinId, String date, String heure, String type, Integer rendezVousId) {
        patients.findByIdAndIsArchivedFalse(patientId).orElseThrow(() -> AppException.notFound("Patient non trouvé"));
        medecins.findByIdAndIsArchivedFalse(medecinId).orElseThrow(() -> AppException.notFound("Médecin non trouvé"));
        if (rendezVousId != null) {
            RendezVous r = rdvs.findById(rendezVousId).orElseThrow(() -> AppException.notFound("Rendez-vous non trouvé"));
            if (r.getStatut() != StatutRendezVous.paye) throw AppException.badRequest("Le rendez-vous doit être payé avant de démarrer une consultation");
        }
        Consultation c = new Consultation();
        c.setPatientId(patientId);
        c.setMedecinId(medecinId);
        c.setDate(Dates.parseRequired(date, "Date invalide"));
        c.setHeure(heure);
        c.setType(type);
        c.setRendezVousId(rendezVousId);
        c.setStatut(StatutConsultation.en_attente);
        c = consultations.save(c);
        Map<String, Object> m = Views.consultation(c);
        m.put("patient", patients.findById(patientId).map(Views::patient).orElse(null));
        m.put("medecin", medecins.findById(medecinId).map(Views::medecin).orElse(null));
        return m;
    }

    public record UpdateCommand(String date, String heure, String type, String statut, Object constantes,
                                String diagnostic, String observations) {}

    @Transactional
    public Map<String, Object> update(Integer id, UpdateCommand in, AuthUser actor) {
        Consultation c = findActive(id);
        assertAccess(c, actor);
        if (in.date() != null && !in.date().isBlank()) c.setDate(Dates.parseRequired(in.date(), "Date invalide"));
        if (in.heure() != null) c.setHeure(in.heure());
        if (in.type() != null) c.setType(in.type());
        if (in.statut() != null) {
            try {
                c.setStatut(StatutConsultation.valueOf(in.statut()));
            } catch (IllegalArgumentException e) {
                throw AppException.badRequest("Statut de consultation invalide: " + in.statut());
            }
        }
        if (in.constantes() != null) {
            if (!(in.constantes() instanceof Map<?, ?> cm)) throw AppException.badRequest("Le champ \"constantes\" doit être un objet");
            @SuppressWarnings("unchecked")
            Map<String, Object> constantes = (Map<String, Object>) cm;
            c.setConstantes(constantes);
        }
        if (in.diagnostic() != null) c.setDiagnostic(in.diagnostic());
        if (in.observations() != null) c.setObservations(in.observations());
        c = consultations.save(c);
        Map<String, Object> m = Views.consultation(c);
        m.put("patient", patients.findById(c.getPatientId()).map(Views::patient).orElse(null));
        m.put("medecin", medecins.findById(c.getMedecinId()).map(Views::medecin).orElse(null));
        m.put("ordonnance", ordonnanceOf(c.getId()));
        m.put("prestations", activePrestations(c.getId()));
        return m;
    }

    /** Archivage de la consultation, de son ordonnance et de ses prestations. */
    @Transactional
    public void delete(Integer id, AuthUser actor) {
        Consultation c = findActive(id);
        assertAccess(c, actor);
        Instant now = Instant.now();
        ordonnances.findFirstByConsultationIdAndIsArchivedFalse(id).ifPresent(o -> {
            o.setIsArchived(true);
            o.setArchivedAt(now);
            ordonnances.save(o);
        });
        for (Prestation p : prestations.findByConsultationId(id)) {
            p.setIsArchived(true);
            p.setArchivedAt(now);
            prestations.save(p);
        }
        c.setIsArchived(true);
        c.setArchivedAt(now);
        consultations.save(c);
        log.info("Consultation {} archivée", id);
    }
}
