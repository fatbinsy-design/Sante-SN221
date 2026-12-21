package sn.santesn.api.modules.ordonnance;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.santesn.api.common.AppException;
import sn.santesn.api.common.J;
import sn.santesn.api.common.SimplePdf;
import sn.santesn.api.common.Views;
import sn.santesn.api.domain.entity.*;
import sn.santesn.api.domain.repository.*;
import sn.santesn.api.security.AuthUser;

/** Ordonnances : création par le médecin, lecture selon le rôle, export PDF. */
@Service
public class OrdonnanceService {

    private final OrdonnanceRepository ordonnances;
    private final MedicamentOnOrdonnanceRepository medOnOrd;
    private final MedicamentRepository medicaments;
    private final ConsultationRepository consultations;
    private final PatientRepository patients;
    private final MedecinRepository medecins;
    private final SecretaireRepository secretaires;
    private final UserRepository users;

    public OrdonnanceService(OrdonnanceRepository ordonnances, MedicamentOnOrdonnanceRepository medOnOrd,
                             MedicamentRepository medicaments, ConsultationRepository consultations,
                             PatientRepository patients, MedecinRepository medecins,
                             SecretaireRepository secretaires, UserRepository users) {
        this.ordonnances = ordonnances;
        this.medOnOrd = medOnOrd;
        this.medicaments = medicaments;
        this.consultations = consultations;
        this.patients = patients;
        this.medecins = medecins;
        this.secretaires = secretaires;
        this.users = users;
    }

    // ==================== ACCÈS ====================

    private Integer secretaireMedecinId(AuthUser actor) {
        if (actor.secretaireId() == null) throw AppException.forbidden("Accès interdit à cette ordonnance");
        return secretaires.findByIdAndIsArchivedFalse(actor.secretaireId()).map(Secretaire::getMedecinId)
                .orElseThrow(() -> AppException.forbidden("Accès interdit à cette ordonnance"));
    }

    /** Filtre de lecture : le patient voit ses ordonnances, le médecin les siennes, la secrétaire celles de son médecin. */
    private Specification<Ordonnance> scope(AuthUser actor) {
        Specification<Ordonnance> spec = (root, q, cb) -> cb.isFalse(root.get("isArchived"));
        if (actor == null || actor.isAdmin()) return spec;
        if (actor.isPatient()) {
            if (actor.patientId() == null) throw AppException.forbidden("Accès interdit à cette ordonnance");
            Integer pid = actor.patientId();
            return spec.and((root, q, cb) -> cb.equal(root.get("patientId"), pid));
        }
        if (actor.isMedecin()) {
            if (actor.medecinId() == null) throw AppException.forbidden("Accès interdit à cette ordonnance");
            Integer mid = actor.medecinId();
            return spec.and((root, q, cb) -> cb.equal(root.get("medecinId"), mid));
        }
        if (actor.isSecretaire()) {
            Integer mid = secretaireMedecinId(actor);
            return spec.and((root, q, cb) -> cb.equal(root.get("medecinId"), mid));
        }
        throw AppException.forbidden("Accès interdit à cette ordonnance");
    }

    private void assertWriteAccess(Integer medecinId, AuthUser actor) {
        if (actor == null || actor.isAdmin()) return;
        if (actor.isMedecin()) {
            if (actor.medecinId() == null || !actor.medecinId().equals(medecinId)) throw AppException.forbidden("Accès interdit à cette ordonnance");
            return;
        }
        if (actor.isSecretaire()) {
            if (!secretaireMedecinId(actor).equals(medecinId)) throw AppException.forbidden("Accès interdit à cette ordonnance");
            return;
        }
        throw AppException.forbidden("Accès interdit à cette ordonnance");
    }

    // ==================== VUES ====================

    private Map<String, Object> userIdEmailName(Integer userId) {
        return users.findById(userId).map(u -> J.of("id", u.getId(), "email", u.getEmail(), "name", u.getName())).orElse(null);
    }

    private List<Map<String, Object>> medicamentsOf(Integer ordonnanceId) {
        return medOnOrd.findByOrdonnanceId(ordonnanceId).stream().map(mo -> {
            Map<String, Object> m = Views.medicamentOnOrdonnance(mo);
            m.put("medicament", medicaments.findById(mo.getMedicamentId()).map(Views::medicament).orElse(null));
            return m;
        }).toList();
    }

    private Map<String, Object> fullView(Ordonnance o) {
        Map<String, Object> m = Views.ordonnance(o);
        m.put("patient", patients.findById(o.getPatientId()).map(p -> {
            Map<String, Object> pm = Views.patient(p);
            pm.put("user", userIdEmailName(p.getUserId()));
            return pm;
        }).orElse(null));
        m.put("medecin", medecins.findById(o.getMedecinId()).map(md -> {
            Map<String, Object> mm = Views.medecin(md);
            mm.put("user", userIdEmailName(md.getUserId()));
            return mm;
        }).orElse(null));
        m.put("consultation", consultations.findById(o.getConsultationId()).map(Views::consultation).orElse(null));
        m.put("medicaments", medicamentsOf(o.getId()));
        return m;
    }

    private Map<String, Object> simpleView(Ordonnance o) {
        Map<String, Object> m = Views.ordonnance(o);
        m.put("patient", patients.findById(o.getPatientId()).map(Views::patient).orElse(null));
        m.put("medecin", medecins.findById(o.getMedecinId()).map(Views::medecin).orElse(null));
        m.put("medicaments", medicamentsOf(o.getId()));
        return m;
    }

    // ==================== LECTURE ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> findAll(AuthUser actor) {
        return ordonnances.findAll(scope(actor), Sort.by(Sort.Direction.DESC, "dateCreation")).stream().map(this::fullView).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> findById(Integer id, AuthUser actor) {
        Specification<Ordonnance> spec = scope(actor).and((root, q, cb) -> cb.equal(root.get("id"), id));
        Ordonnance o = ordonnances.findOne(spec).orElseThrow(() -> AppException.notFound("Ordonnance non trouvée"));
        return fullView(o);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> findByConsultationId(Integer consultationId, AuthUser actor) {
        Specification<Ordonnance> spec = scope(actor).and((root, q, cb) -> cb.equal(root.get("consultationId"), consultationId));
        return ordonnances.findAll(spec).stream().findFirst().map(o -> {
            Map<String, Object> m = simpleView(o);
            m.put("consultation", consultations.findById(o.getConsultationId()).map(Views::consultation).orElse(null));
            return m;
        }).orElse(null);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> findByPatientId(Integer patientId, AuthUser actor) {
        Specification<Ordonnance> spec = scope(actor).and((root, q, cb) -> cb.equal(root.get("patientId"), patientId));
        return ordonnances.findAll(spec, Sort.by(Sort.Direction.DESC, "dateCreation")).stream().map(o -> {
            Map<String, Object> m = Views.ordonnance(o);
            m.put("patient", patients.findById(o.getPatientId()).map(Views::patient).orElse(null));
            m.put("medecin", medecins.findById(o.getMedecinId()).map(md -> {
                Map<String, Object> mm = Views.medecin(md);
                mm.put("user", userIdEmailName(md.getUserId()));
                return mm;
            }).orElse(null));
            m.put("consultation", consultations.findById(o.getConsultationId()).map(Views::consultation).orElse(null));
            m.put("medicaments", medicamentsOf(o.getId()));
            return m;
        }).toList();
    }

    // ==================== ÉCRITURE ====================

    public record MedicamentLine(Integer medicamentId, String posologie, String duree, Integer quantite) {}

    @Transactional
    public Map<String, Object> create(Integer consultationId, Integer patientId, Integer medecinId, String contenu,
                                      List<MedicamentLine> lignes, AuthUser actor) {
        if (actor == null || !actor.isMedecin()) throw AppException.forbidden("Seul un médecin peut générer une ordonnance");
        Consultation c = consultations.findByIdAndIsArchivedFalse(consultationId)
                .orElseThrow(() -> AppException.notFound("Consultation non trouvée"));
        Integer pid = patientId != null ? patientId : c.getPatientId();
        Integer mid = medecinId != null ? medecinId : c.getMedecinId();
        if (!pid.equals(c.getPatientId())) throw AppException.badRequest("Le patient ne correspond pas à la consultation");
        if (!mid.equals(c.getMedecinId())) throw AppException.badRequest("Le médecin ne correspond pas à la consultation");
        assertWriteAccess(mid, actor);
        if (ordonnances.findFirstByConsultationIdAndIsArchivedFalse(consultationId).isPresent()) {
            throw AppException.badRequest("Une ordonnance existe déjà pour cette consultation");
        }
        Ordonnance o = new Ordonnance();
        o.setConsultationId(consultationId);
        o.setPatientId(pid);
        o.setMedecinId(mid);
        o.setContenu(contenu);
        o.setDateCreation(Instant.now());
        o = ordonnances.save(o);
        if (lignes != null) {
            for (MedicamentLine l : lignes) {
                medicaments.findById(l.medicamentId()).orElseThrow(() -> AppException.notFound("Médicament non trouvé: " + l.medicamentId()));
                MedicamentOnOrdonnance mo = new MedicamentOnOrdonnance();
                mo.setOrdonnanceId(o.getId());
                mo.setMedicamentId(l.medicamentId());
                mo.setPosologie(l.posologie());
                mo.setDuree(l.duree());
                mo.setQuantite(l.quantite() != null && l.quantite() > 0 ? l.quantite() : 1);
                medOnOrd.save(mo);
            }
        }
        return simpleView(o);
    }

    @Transactional
    public Map<String, Object> update(Integer id, String contenu, AuthUser actor) {
        Ordonnance o = ordonnances.findById(id).filter(x -> !Boolean.TRUE.equals(x.getIsArchived()))
                .orElseThrow(() -> AppException.notFound("Ordonnance non trouvée"));
        assertWriteAccess(o.getMedecinId(), actor);
        if (contenu != null) o.setContenu(contenu);
        return simpleView(ordonnances.save(o));
    }

    @Transactional
    public void delete(Integer id, AuthUser actor) {
        Ordonnance o = ordonnances.findById(id).filter(x -> !Boolean.TRUE.equals(x.getIsArchived()))
                .orElseThrow(() -> AppException.notFound("Ordonnance non trouvée"));
        assertWriteAccess(o.getMedecinId(), actor);
        o.setIsArchived(true);
        o.setArchivedAt(Instant.now());
        ordonnances.save(o);
    }

    // ==================== PDF ====================

    public record PdfFile(byte[] buffer, String filename) {}

    @Transactional(readOnly = true)
    public PdfFile generatePdf(Integer id, AuthUser actor) {
        Specification<Ordonnance> spec = scope(actor).and((root, q, cb) -> cb.equal(root.get("id"), id));
        Ordonnance o = ordonnances.findById(id).filter(x -> !Boolean.TRUE.equals(x.getIsArchived()))
                .orElseThrow(() -> AppException.notFound("Ordonnance non trouvée"));
        if (ordonnances.findOne(spec).isEmpty()) throw AppException.forbidden("Accès interdit à cette ordonnance");

        Patient p = patients.findById(o.getPatientId()).orElseThrow();
        Medecin md = medecins.findById(o.getMedecinId()).orElseThrow();
        User pu = users.findById(p.getUserId()).orElse(null);
        User mu = users.findById(md.getUserId()).orElse(null);
        String medecinName = mu != null && mu.getName() != null ? mu.getName() : md.getPrenom() + " " + md.getNom();
        String patientName = pu != null && pu.getName() != null ? pu.getName() : p.getPrenom() + " " + p.getNom();
        String numero = "ORD-" + o.getId() + "-" + DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC).format(o.getDateCreation());

        List<MedicamentOnOrdonnance> meds = medOnOrd.findByOrdonnanceId(o.getId());
        List<String> medLines = new ArrayList<>();
        for (int i = 0; i < meds.size(); i++) {
            MedicamentOnOrdonnance m = meds.get(i);
            String nom = medicaments.findById(m.getMedicamentId()).map(Medicament::getNom).orElse("?");
            medLines.add((i + 1) + ". " + nom + " - " + m.getPosologie() + " - " + m.getDuree() + " - Qté: " + m.getQuantite());
        }
        if (medLines.isEmpty()) medLines.add("Aucun medicament renseigne");

        List<String> lines = new ArrayList<>(List.of(
                "Numero ordonnance: " + numero,
                "Date emission: " + DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZoneOffset.UTC).format(o.getDateCreation()),
                "",
                "Patient: " + patientName,
                "Email patient: " + (pu != null ? pu.getEmail() : "N/A"),
                "Medecin: " + medecinName,
                "Specialite: " + md.getSpecialite(),
                "",
                "Contenu/Instructions: " + (o.getContenu() != null && !o.getContenu().isEmpty() ? o.getContenu() : "N/A"),
                "",
                "Medicaments:"));
        lines.addAll(medLines);
        lines.add("");
        lines.add("Document medical confidentiel - Sante SN.");
        return new PdfFile(SimplePdf.build("Ordonnance Medicale - Sante SN", lines), numero + ".pdf");
    }
}
