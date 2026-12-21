package sn.santesn.api.modules.patient;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.santesn.api.common.AppException;
import sn.santesn.api.common.J;
import sn.santesn.api.common.Views;
import sn.santesn.api.domain.entity.*;
import sn.santesn.api.domain.enums.StatutRendezVous;
import sn.santesn.api.domain.repository.*;
import sn.santesn.api.modules.auth.AuthService;

/** Espace patient : profil, rendez-vous, consultations, dossier médical, paiements, pré-évaluation IA. */
@Service
public class PatientService {

    private final PatientRepository patients;
    private final UserRepository users;
    private final RendezVousRepository rdvs;
    private final ConsultationRepository consultations;
    private final OrdonnanceRepository ordonnances;
    private final PaiementRepository paiements;
    private final MedecinRepository medecins;
    private final PatientTriageEvaluationRepository triages;
    private final TriageAiService triageAi;

    public PatientService(PatientRepository patients, UserRepository users, RendezVousRepository rdvs,
                          ConsultationRepository consultations, OrdonnanceRepository ordonnances,
                          PaiementRepository paiements, MedecinRepository medecins,
                          PatientTriageEvaluationRepository triages, TriageAiService triageAi) {
        this.patients = patients;
        this.users = users;
        this.rdvs = rdvs;
        this.consultations = consultations;
        this.ordonnances = ordonnances;
        this.paiements = paiements;
        this.medecins = medecins;
        this.triages = triages;
        this.triageAi = triageAi;
    }

    private Patient patientOf(Integer userId) {
        return patients.findActiveByUserId(userId).orElseThrow(() -> AppException.notFound("Patient non trouvé"));
    }

    private Map<String, Object> medecinWithUserName(Integer medecinId) {
        return medecins.findById(medecinId).map(md -> {
            Map<String, Object> m = Views.medecin(md);
            m.put("user", J.of("name", users.findById(md.getUserId()).map(User::getName).orElse(null)));
            return m;
        }).orElse(null);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getProfile(Integer userId) {
        Patient p = patientOf(userId);
        Map<String, Object> m = Views.patient(p);
        User u = users.findById(p.getUserId()).orElseThrow();
        m.put("user", J.of("id", u.getId(), "email", u.getEmail(), "name", u.getName(), "role", u.getRole(), "avatarUrl", u.getAvatarUrl()));
        return m;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getMesRendezVous(Integer userId) {
        Patient p = patientOf(userId);
        return rdvs.findByPatientIdOrderByDateDesc(p.getId()).stream().map(r -> {
            Map<String, Object> m = Views.rendezVous(r);
            m.put("medecin", medecinWithUserName(r.getMedecinId()));
            return m;
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getMesConsultations(Integer userId) {
        Patient p = patientOf(userId);
        return consultations.findByPatientIdAndIsArchivedFalseOrderByDateDesc(p.getId()).stream().map(c -> {
            Map<String, Object> m = Views.consultation(c);
            m.put("medecin", medecinWithUserName(c.getMedecinId()));
            m.put("ordonnance", ordonnances.findByConsultationId(c.getId()).map(Views::ordonnance).orElse(null));
            return m;
        }).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getMedicalRecord(Integer userId) {
        Patient p = patientOf(userId);
        User u = users.findById(p.getUserId()).orElseThrow();
        List<Consultation> recent = consultations.findByPatientIdAndIsArchivedFalseOrderByDateDesc(p.getId()).stream().limit(5).toList();
        Map<String, Object> patient = J.of("id", p.getId(), "prenom", p.getPrenom(), "nom", p.getNom(), "email", u.getEmail(),
                "telephone", p.getTelephone(), "adresse", p.getAdresse(), "dateNaissance", p.getDateNaissance(),
                "groupeSanguin", p.getGroupeSanguin(), "diabete", p.getDiabete(), "hypertension", p.getHypertension(),
                "hepatite", p.getHepatite(), "autresPathologies", p.getAutresPathologies());
        Map<String, Object> summary = J.of(
                "consultationsCount", consultations.countByPatientIdAndIsArchivedFalse(p.getId()),
                "ordonnancesCount", ordonnances.countByPatientIdAndIsArchivedFalse(p.getId()),
                "upcomingAppointmentsCount", rdvs.countByPatientIdAndDateGreaterThanEqualAndStatutIn(p.getId(), Instant.now(),
                        List.of(StatutRendezVous.en_attente, StatutRendezVous.confirme, StatutRendezVous.paye)),
                "triageCount", triages.countByPatientId(p.getId()),
                "lastConsultationAt", recent.isEmpty() ? null : recent.get(0).getDate());
        List<Map<String, Object>> recentList = recent.stream().map(c -> {
            Medecin md = medecins.findById(c.getMedecinId()).orElse(null);
            return J.of("id", c.getId(), "date", c.getDate(), "diagnostic", c.getDiagnostic(), "notes", c.getObservations(),
                    "ordonnanceId", ordonnances.findByConsultationId(c.getId()).map(Ordonnance::getId).orElse(null),
                    "medecin", md == null ? null : J.of("prenom", md.getPrenom(), "nom", md.getNom(), "specialite", md.getSpecialite()));
        }).toList();
        return J.of("patient", patient, "summary", summary, "recentConsultations", recentList);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getDashboardSummary(Integer userId) {
        Patient p = patientOf(userId);
        Instant now = Instant.now();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Instant startOfMonth = today.withDayOfMonth(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        return J.of(
                "totalRendezVous", rdvs.countByPatientId(p.getId()),
                "upcomingRendezVous", rdvs.countByPatientIdAndDateGreaterThanEqualAndStatutIn(p.getId(), now,
                        List.of(StatutRendezVous.confirme, StatutRendezVous.en_attente)),
                "totalConsultations", consultations.countByPatientIdAndIsArchivedFalse(p.getId()),
                "consultationsThisMonth", consultations.countByPatientIdAndIsArchivedFalseAndDateGreaterThanEqual(p.getId(), startOfMonth));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getMesPaiements(Integer userId) {
        Patient p = patientOf(userId);
        User u = users.findById(p.getUserId()).orElseThrow();
        Map<String, Object> patientInfo = J.of("id", p.getId(), "prenom", p.getPrenom(), "nom", p.getNom(),
                "telephone", p.getTelephone(), "date_naissance", p.getDateNaissance(),
                "user", J.of("name", u.getName(), "email", u.getEmail()));
        return paiements.findByPatientIdAndIsArchivedFalseOrderByCreatedAtDesc(p.getId()).stream().map(pa -> {
            Map<String, Object> m = Views.paiement(pa);
            m.put("patient", patientInfo);
            m.put("rendezVous", rdvs.findById(pa.getRendezVousId()).map(r -> {
                Map<String, Object> rm = Views.rendezVous(r);
                Medecin md = medecins.findById(r.getMedecinId()).orElse(null);
                rm.put("medecin", md == null ? null : J.of("id", md.getId(), "prenom", md.getPrenom(), "nom", md.getNom(),
                        "specialite", md.getSpecialite(), "user", J.of("name", users.findById(md.getUserId()).map(User::getName).orElse(null))));
                return rm;
            }).orElse(null));
            return m;
        }).toList();
    }

    @Transactional
    public Map<String, Object> updateProfile(Integer userId, String prenom, String nom, String telephone, String email, String avatarUrl) {
        Patient p = patientOf(userId);
        User u = users.findById(p.getUserId()).orElseThrow();
        String newPrenom = prenom != null && !prenom.isBlank() ? prenom.trim() : p.getPrenom();
        String newNom = nom != null && !nom.isBlank() ? nom.trim() : p.getNom();
        String newTel = telephone != null && !telephone.isBlank() ? telephone.trim() : p.getTelephone();
        String newEmail = email != null && !email.isBlank() ? email.trim().toLowerCase() : u.getEmail();
        if (newPrenom == null || newPrenom.isEmpty() || newNom == null || newNom.isEmpty()) throw AppException.badRequest("Prénom et nom requis");
        if (newTel == null || newTel.isEmpty()) throw AppException.badRequest("Téléphone requis");
        if (!users.findOtherActiveByEmail(newEmail, u.getId()).isEmpty()) throw AppException.badRequest("Cet email est déjà utilisé");
        if (patients.telephoneTakenByOther(newTel, p.getId())) throw AppException.badRequest("Ce numéro de téléphone est déjà utilisé");

        u.setName((newPrenom + " " + newNom).trim());
        u.setEmail(newEmail);
        if (avatarUrl != null) {
            String a = avatarUrl.trim();
            if (!a.isEmpty() && !AuthService.isValidAvatar(a)) {
                throw AppException.badRequest("Photo invalide. Utilisez une URL HTTP(S) ou importez une image PNG, JPG, WEBP ou GIF.");
            }
            u.setAvatarUrl(a.isEmpty() ? null : a);
        }
        users.save(u);
        p.setPrenom(newPrenom);
        p.setNom(newNom);
        p.setTelephone(newTel);
        patients.save(p);
        return getProfile(userId);
    }

    // ==================== PRÉ-ÉVALUATION IA ====================

    static Map<String, Object> triageView(PatientTriageEvaluation e) {
        return J.of("id", e.getId(), "niveau", e.getNiveau(), "urgent", e.getUrgent(),
                "specialiteConseillee", e.getSpecialiteConseillee(),
                "recommandations", stringList(e.getRecommandations()), "redFlags", stringList(e.getRedFlags()),
                "needsHumanReview", e.getNeedsHumanReview(), "orientation", e.getOrientation(),
                "aiModel", e.getAiModel(), "createdAt", e.getCreatedAt());
    }

    static List<String> stringList(Object value) {
        if (!(value instanceof List<?> l)) return List.of();
        return l.stream().filter(x -> x instanceof String s && !s.trim().isEmpty()).map(Object::toString).toList();
    }

    @Transactional
    public Map<String, Object> runTriage(Integer userId, Map<String, Object> responses, String contexteLibre) {
        Patient p = patientOf(userId);
        List<String> specialites = medecins.findActiveSpecialites().stream().map(String::trim).filter(s -> !s.isEmpty()).sorted().toList();
        TriageResult t = triageAi.evaluate(new TriageAiService.PatientContext(p.getDateNaissance(), p.getGroupeSanguin(),
                Boolean.TRUE.equals(p.getDiabete()), Boolean.TRUE.equals(p.getHypertension()), Boolean.TRUE.equals(p.getHepatite()),
                p.getAutresPathologies()), responses, contexteLibre, specialites);

        PatientTriageEvaluation e = new PatientTriageEvaluation();
        e.setPatientId(p.getId());
        e.setResponses(responses);
        e.setNiveau(t.niveau());
        e.setUrgent(t.urgent());
        e.setSpecialiteConseillee(t.specialiteConseillee() == null || t.specialiteConseillee().isBlank() ? null : t.specialiteConseillee().trim());
        e.setRecommandations(t.recommandations());
        e.setRedFlags(t.redFlags());
        e.setNeedsHumanReview(t.needsHumanReview());
        e.setOrientation(t.orientation());
        e.setAiModel(t.aiModel());
        return triageView(triages.save(e));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getTriageHistory(Integer userId, int limit) {
        Patient p = patientOf(userId);
        return triages.findByPatientIdOrderByCreatedAtDesc(p.getId(), PageRequest.of(0, limit)).stream()
                .map(PatientService::triageView).toList();
    }
}
