package sn.santesn.api.modules.admin;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.santesn.api.common.AppException;
import sn.santesn.api.common.Dates;
import sn.santesn.api.common.J;
import sn.santesn.api.common.Phones;
import sn.santesn.api.common.Views;
import sn.santesn.api.domain.entity.*;
import sn.santesn.api.domain.enums.Role;
import sn.santesn.api.domain.repository.*;

/**
 * Administration : gestion des comptes médecins, secrétaires et patients, archivage logique
 * (email et téléphone libérés) et restauration, statistiques globales.
 */
@Service
public class AdminService {

    private static final Pattern GMAIL = Pattern.compile("^[a-z0-9._%+-]+@gmail\\.com$", Pattern.CASE_INSENSITIVE);
    private static final Pattern ARCHIVED_EMAIL = Pattern.compile("^archived\\+\\d+\\+\\d+-(.+)$");
    private static final Pattern ARCHIVED_PHONE = Pattern.compile("^(.*)-arch-\\d+-\\d+$");

    private final UserRepository users;
    private final MedecinRepository medecins;
    private final SecretaireRepository secretaires;
    private final PatientRepository patients;
    private final RendezVousRepository rdvs;
    private final ConsultationRepository consultations;
    private final PasswordEncoder encoder;

    public AdminService(UserRepository users, MedecinRepository medecins, SecretaireRepository secretaires,
                        PatientRepository patients, RendezVousRepository rdvs, ConsultationRepository consultations,
                        PasswordEncoder encoder) {
        this.users = users;
        this.medecins = medecins;
        this.secretaires = secretaires;
        this.patients = patients;
        this.rdvs = rdvs;
        this.consultations = consultations;
        this.encoder = encoder;
    }

    // ==================== LISTES ====================

    private Map<String, Object> userSelect(Integer userId, boolean withCreatedAt) {
        return users.findById(userId).map(u -> {
            Map<String, Object> m = Views.safeUser(u);
            if (withCreatedAt) m.put("createdAt", u.getCreatedAt());
            return m;
        }).orElse(null);
    }

    private Map<String, Object> secretaireView(Secretaire s) {
        Map<String, Object> m = Views.secretaire(s);
        m.put("user", userSelect(s.getUserId(), true));
        m.put("medecin", s.getMedecinId() == null ? null : medecins.findById(s.getMedecinId()).map(md -> {
            Map<String, Object> mm = Views.medecin(md);
            mm.put("user", J.of("name", users.findById(md.getUserId()).map(User::getName).orElse(null)));
            return mm;
        }).orElse(null));
        return m;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getMedecins() {
        return medecins.findAllActive().stream().map(md -> {
            Map<String, Object> m = Views.medecin(md);
            m.put("user", userSelect(md.getUserId(), false));
            return m;
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getSecretaires() {
        return secretaires.findAllActive().stream().map(this::secretaireView).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getPatients() {
        return patients.findAllActive().stream().map(p -> {
            Map<String, Object> m = Views.patient(p);
            m.put("user", userSelect(p.getUserId(), false));
            return m;
        }).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getStats() {
        return J.of("totalPatients", patients.countByIsArchivedFalse(),
                "totalMedecins", medecins.countByIsArchivedFalse(),
                "totalSecretaires", secretaires.countByIsArchivedFalse(),
                "totalRendezVous", rdvs.count(),
                "totalConsultations", consultations.count());
    }

    // ==================== VALIDATIONS COMMUNES ====================

    private void checkRequired(String email, String password, String nom, String prenom, String telephone, String specialite, boolean needSpecialite) {
        List<String> missing = new ArrayList<>();
        if (blank(email)) missing.add("email");
        if (blank(password)) missing.add("mot de passe");
        if (blank(nom)) missing.add("nom");
        if (blank(prenom)) missing.add("prénom");
        if (needSpecialite && blank(specialite)) missing.add("spécialité");
        if (blank(telephone)) missing.add("téléphone");
        if (!missing.isEmpty()) throw AppException.badRequest("Champ(s) obligatoire(s) manquant(s): " + String.join(", ", missing));
        if (!Phones.isValid(telephone)) throw AppException.badRequest(Phones.INVALID_MESSAGE);
        if (!GMAIL.matcher(email.trim()).matches()) throw AppException.badRequest("Adresse email invalide. Utilisez uniquement le format votrenom@gmail.com");
        if (password.length() < 8) throw AppException.badRequest("Le mot de passe doit contenir au moins 8 caractères");
    }

    private void checkEmailFree(String email, Integer exceptUserId) {
        boolean taken = users.findActiveByEmailList(email).stream().anyMatch(u -> exceptUserId == null || !u.getId().equals(exceptUserId));
        if (taken) throw AppException.badRequest("Cet email est déjà utilisé");
    }

    /** Le numéro doit être unique parmi les profils actifs (médecins, patients, secrétaires). */
    private void checkPhoneFree(String tel, String selfType, Integer selfId) {
        medecins.findFirstByTelephoneAndIsArchivedFalse(tel).filter(m -> !("medecin".equals(selfType) && m.getId().equals(selfId)))
                .ifPresent(m -> { throw AppException.badRequest("medecin".equals(selfType) ? "Ce numéro de téléphone est déjà utilisé" : "Ce numéro de téléphone est déjà utilisé par un médecin"); });
        patients.findFirstByTelephoneAndIsArchivedFalse(tel).filter(p -> !("patient".equals(selfType) && p.getId().equals(selfId)))
                .ifPresent(p -> { throw AppException.badRequest("patient".equals(selfType) ? "Ce numéro de téléphone est déjà utilisé" : "Ce numéro de téléphone est déjà utilisé par un patient"); });
        secretaires.findFirstByTelephoneAndIsArchivedFalse(tel).filter(s -> !("secretaire".equals(selfType) && s.getId().equals(selfId)))
                .ifPresent(s -> { throw AppException.badRequest("secretaire".equals(selfType) ? "Ce numéro de téléphone est déjà utilisé" : "Ce numéro de téléphone est déjà utilisé par un(e) secrétaire"); });
    }

    private User createUser(String email, String password, String name, Role role) {
        User u = new User();
        u.setEmail(email.trim().toLowerCase());
        u.setPassword(encoder.encode(password));
        u.setName(name);
        u.setRole(role);
        return users.save(u);
    }

    // ==================== MÉDECINS ====================

    public record MedecinInput(String email, String password, String name, String nom, String prenom, String specialite,
                               String telephone, String adresse, Double tarif_consultation) {}

    @Transactional
    public Map<String, Object> createMedecin(MedecinInput in) {
        checkRequired(in.email(), in.password(), in.nom(), in.prenom(), in.telephone(), in.specialite(), true);
        checkEmailFree(in.email().trim().toLowerCase(), null);
        String tel = Phones.format(in.telephone());
        checkPhoneFree(tel, "medecin", null);
        String fullName = !blank(in.name()) ? in.name() : (in.prenom() + " " + in.nom()).trim();
        User u = createUser(in.email(), in.password(), fullName, Role.medecin);
        Medecin md = new Medecin();
        md.setUserId(u.getId());
        md.setNom(in.nom());
        md.setPrenom(in.prenom());
        md.setSpecialite(in.specialite());
        md.setTelephone(tel);
        md.setAdresse(in.adresse());
        md.setTarifConsultation(in.tarif_consultation() != null ? in.tarif_consultation() : 0.0);
        return Views.medecin(medecins.save(md));
    }

    @Transactional
    public Map<String, Object> updateMedecin(Integer id, MedecinInput in) {
        Medecin md = medecins.findByIdAndIsArchivedFalse(id).orElseThrow(() -> AppException.notFound("Médecin non trouvé"));
        User u = users.findById(md.getUserId()).orElseThrow();
        String nom = in.nom() == null ? null : in.nom().trim();
        String prenom = in.prenom() == null ? null : in.prenom().trim();
        String specialite = in.specialite() == null ? null : in.specialite().trim();
        String email = in.email() == null ? null : in.email().trim().toLowerCase();
        String tel = in.telephone() == null ? null : Phones.format(in.telephone());
        if (nom != null && nom.isEmpty()) throw AppException.badRequest("Nom requis");
        if (prenom != null && prenom.isEmpty()) throw AppException.badRequest("Prénom requis");
        if (specialite != null && specialite.isEmpty()) throw AppException.badRequest("Spécialité requise");
        if (email != null && !email.isEmpty() && !GMAIL.matcher(email).matches()) throw AppException.badRequest("Adresse email invalide. Utilisez uniquement le format votrenom@gmail.com");
        if (!blank(in.password()) && in.password().length() < 8) throw AppException.badRequest("Le mot de passe doit contenir au moins 8 caractères");
        if (tel != null && !tel.isEmpty() && !Phones.isValid(tel)) throw AppException.badRequest(Phones.INVALID_MESSAGE);
        if (email != null && !email.isEmpty() && !email.equals(u.getEmail())) checkEmailFree(email, u.getId());
        if (tel != null && !tel.isEmpty() && !tel.equals(md.getTelephone())) checkPhoneFree(tel, "medecin", md.getId());

        if (nom != null) md.setNom(nom);
        if (prenom != null) md.setPrenom(prenom);
        if (specialite != null) md.setSpecialite(specialite);
        if (tel != null) md.setTelephone(tel);
        if (in.adresse() != null) md.setAdresse(in.adresse());
        if (in.tarif_consultation() != null) md.setTarifConsultation(in.tarif_consultation());
        if (email != null) u.setEmail(email);
        if (nom != null || prenom != null) u.setName((md.getPrenom() + " " + md.getNom()).trim());
        if (!blank(in.password())) u.setPassword(encoder.encode(in.password()));
        users.save(u);
        medecins.save(md);
        Map<String, Object> m = Views.medecin(md);
        m.put("user", userSelect(u.getId(), true));
        return m;
    }

    // ==================== SECRÉTAIRES ====================

    public record SecretaireInput(String email, String password, String name, String nom, String prenom, String telephone,
                                  Object medecinId, boolean medecinIdProvided) {}

    private Integer resolveMedecinId(Object raw) {
        if (raw == null || "".equals(raw)) return null;
        int id;
        try {
            double d = Double.parseDouble(raw.toString());
            if (d != Math.floor(d) || d <= 0) throw new NumberFormatException();
            id = (int) d;
        } catch (NumberFormatException e) {
            throw AppException.badRequest("Médecin assigné invalide");
        }
        medecins.findByIdAndIsArchivedFalse(id).orElseThrow(() -> AppException.badRequest("Médecin assigné introuvable"));
        return id;
    }

    @Transactional
    public Map<String, Object> createSecretaire(SecretaireInput in) {
        checkRequired(in.email(), in.password(), in.nom(), in.prenom(), in.telephone(), null, false);
        checkEmailFree(in.email().trim().toLowerCase(), null);
        String tel = Phones.format(in.telephone());
        checkPhoneFree(tel, "secretaire", null);
        Integer medecinId = in.medecinId() == null || "".equals(in.medecinId()) ? null : resolveMedecinId(in.medecinId());
        String fullName = !blank(in.name()) ? in.name() : (in.prenom() + " " + in.nom()).trim();
        User u = createUser(in.email(), in.password(), fullName, Role.secretaire);
        Secretaire s = new Secretaire();
        s.setUserId(u.getId());
        s.setNom(in.nom());
        s.setPrenom(in.prenom());
        s.setTelephone(tel);
        s.setMedecinId(medecinId);
        return Views.secretaire(secretaires.save(s));
    }

    @Transactional
    public Map<String, Object> updateSecretaire(Integer id, SecretaireInput in) {
        Secretaire s = secretaires.findByIdAndIsArchivedFalse(id).orElseThrow(() -> AppException.notFound("Secrétaire non trouvé"));
        User u = users.findById(s.getUserId()).orElseThrow();
        String nom = in.nom() == null ? null : in.nom().trim();
        String prenom = in.prenom() == null ? null : in.prenom().trim();
        String email = in.email() == null ? null : in.email().trim().toLowerCase();
        String tel = in.telephone() == null ? null : Phones.format(in.telephone());
        if (nom != null && nom.isEmpty()) throw AppException.badRequest("Nom requis");
        if (prenom != null && prenom.isEmpty()) throw AppException.badRequest("Prénom requis");
        if (email != null && !email.isEmpty() && !GMAIL.matcher(email).matches()) throw AppException.badRequest("Adresse email invalide. Utilisez uniquement le format votrenom@gmail.com");
        if (!blank(in.password()) && in.password().length() < 8) throw AppException.badRequest("Le mot de passe doit contenir au moins 8 caractères");
        if (tel != null && !tel.isEmpty() && !Phones.isValid(tel)) throw AppException.badRequest(Phones.INVALID_MESSAGE);
        if (email != null && !email.isEmpty() && !email.equals(u.getEmail())) checkEmailFree(email, u.getId());
        if (tel != null && !tel.isEmpty() && !tel.equals(s.getTelephone())) checkPhoneFree(tel, "secretaire", s.getId());

        if (in.medecinIdProvided()) s.setMedecinId(resolveMedecinId(in.medecinId()));
        if (nom != null) s.setNom(nom);
        if (prenom != null) s.setPrenom(prenom);
        if (tel != null) s.setTelephone(tel);
        if (email != null) u.setEmail(email);
        if (nom != null || prenom != null) u.setName((s.getPrenom() + " " + s.getNom()).trim());
        if (!blank(in.password())) u.setPassword(encoder.encode(in.password()));
        users.save(u);
        return secretaireView(secretaires.save(s));
    }

    // ==================== PATIENTS ====================

    public record PatientInput(String email, String password, String name, String nom, String prenom, String telephone,
                               String date_naissance, String adresse, String groupe_sanguin, Boolean diabete,
                               Boolean hypertension, Boolean hepatite, String autres_pathologies) {}

    @Transactional
    public Map<String, Object> createPatient(PatientInput in) {
        checkRequired(in.email(), in.password(), in.nom(), in.prenom(), in.telephone(), null, false);
        checkEmailFree(in.email().trim().toLowerCase(), null);
        String tel = Phones.format(in.telephone());
        checkPhoneFree(tel, "patient", null);
        String fullName = !blank(in.name()) ? in.name() : (in.prenom() + " " + in.nom()).trim();
        User u = createUser(in.email(), in.password(), fullName, Role.patient);
        Patient p = new Patient();
        p.setUserId(u.getId());
        p.setNom(in.nom());
        p.setPrenom(in.prenom());
        p.setTelephone(tel);
        p.setDateNaissance(Dates.parseOrNull(in.date_naissance()));
        p.setAdresse(in.adresse());
        p.setGroupeSanguin(in.groupe_sanguin());
        return Views.patient(patients.save(p));
    }

    /** Met à jour uniquement les champs fournis (les autres restent inchangés). */
    @Transactional
    public Map<String, Object> updatePatient(Integer id, PatientInput in, boolean dateProvided) {
        Patient p = patients.findByIdAndIsArchivedFalse(id).orElseThrow(() -> AppException.notFound("Patient non trouvé"));
        if (in.telephone() != null) {
            String tel = Phones.format(in.telephone());
            if (!Phones.isValid(tel)) throw AppException.badRequest(Phones.INVALID_MESSAGE);
            if (!tel.equals(p.getTelephone())) checkPhoneFree(tel, "patient", p.getId());
            p.setTelephone(tel);
        }
        if (dateProvided) p.setDateNaissance(Dates.parseOrNull(in.date_naissance()));
        if (in.adresse() != null) p.setAdresse(in.adresse());
        if (in.groupe_sanguin() != null) p.setGroupeSanguin(in.groupe_sanguin());
        if (in.diabete() != null) p.setDiabete(in.diabete());
        if (in.hypertension() != null) p.setHypertension(in.hypertension());
        if (in.hepatite() != null) p.setHepatite(in.hepatite());
        if (in.autres_pathologies() != null) p.setAutresPathologies(in.autres_pathologies());
        return Views.patient(patients.save(p));
    }

    // ==================== ARCHIVAGE / RESTAURATION ====================

    private void archiveUser(Integer userId) {
        User u = users.findById(userId).orElse(null);
        if (u == null) return;
        String email = u.getEmail() != null ? u.getEmail() : "user" + userId + "@archive.local";
        u.setIsArchived(true);
        u.setArchivedAt(Instant.now());
        u.setRememberToken(null);
        u.setEmail("archived+" + userId + "+" + System.currentTimeMillis() + "-" + email);
        users.save(u);
    }

    private static String archivedPhone(String phone, Integer id) {
        return phone + "-arch-" + id + "-" + System.currentTimeMillis();
    }

    @Transactional
    public void archive(String type, Integer id) {
        switch (type) {
            case "medecin" -> {
                Medecin md = medecins.findByIdAndIsArchivedFalse(id).orElseThrow(() -> AppException.notFound("Médecin non trouvé"));
                md.setIsArchived(true);
                md.setArchivedAt(Instant.now());
                md.setTelephone(archivedPhone(md.getTelephone(), md.getId()));
                medecins.save(md);
                archiveUser(md.getUserId());
            }
            case "secretaire" -> {
                Secretaire s = secretaires.findByIdAndIsArchivedFalse(id).orElseThrow(() -> AppException.notFound("Secrétaire non trouvé"));
                s.setIsArchived(true);
                s.setArchivedAt(Instant.now());
                s.setTelephone(archivedPhone(s.getTelephone(), s.getId()));
                secretaires.save(s);
                archiveUser(s.getUserId());
            }
            case "patient" -> {
                Patient p = patients.findByIdAndIsArchivedFalse(id).orElseThrow(() -> AppException.notFound("Patient non trouvé"));
                p.setIsArchived(true);
                p.setArchivedAt(Instant.now());
                p.setTelephone(archivedPhone(p.getTelephone(), p.getId()));
                patients.save(p);
                archiveUser(p.getUserId());
            }
            default -> throw AppException.badRequest("Type invalide");
        }
    }

    static String originalEmail(String archived) {
        Matcher m = ARCHIVED_EMAIL.matcher(archived);
        return m.matches() ? m.group(1) : archived;
    }

    static String originalPhone(String archived) {
        Matcher m = ARCHIVED_PHONE.matcher(archived);
        return m.matches() ? m.group(1) : archived;
    }

    private void restoreUser(Integer userId, String restoredEmail) {
        User u = users.findById(userId).orElseThrow();
        u.setIsArchived(false);
        u.setArchivedAt(null);
        u.setEmail(restoredEmail);
        users.save(u);
    }

    private String checkRestoreEmail(Integer userId) {
        User u = users.findById(userId).orElseThrow();
        String email = originalEmail(u.getEmail());
        boolean taken = users.findActiveByEmailList(email).stream().anyMatch(x -> !x.getId().equals(userId));
        if (taken) throw AppException.conflict("Impossible de restaurer: email déjà utilisé");
        return email;
    }

    @Transactional
    public String restore(String type, Integer id) {
        switch (type) {
            case "medecin" -> {
                Medecin md = medecins.findByIdAndIsArchivedTrue(id).orElseThrow(() -> AppException.notFound("Médecin archivé non trouvé"));
                String email = checkRestoreEmail(md.getUserId());
                String phone = originalPhone(md.getTelephone());
                medecins.findFirstByTelephoneAndIsArchivedFalse(phone).filter(x -> !x.getId().equals(md.getId()))
                        .ifPresent(x -> { throw AppException.conflict("Impossible de restaurer: téléphone déjà utilisé"); });
                md.setIsArchived(false);
                md.setArchivedAt(null);
                md.setTelephone(phone);
                medecins.save(md);
                restoreUser(md.getUserId(), email);
                return "Médecin restauré avec succès";
            }
            case "secretaire" -> {
                Secretaire s = secretaires.findByIdAndIsArchivedTrue(id).orElseThrow(() -> AppException.notFound("Secrétaire archivée non trouvée"));
                String email = checkRestoreEmail(s.getUserId());
                String phone = originalPhone(s.getTelephone());
                secretaires.findFirstByTelephoneAndIsArchivedFalse(phone).filter(x -> !x.getId().equals(s.getId()))
                        .ifPresent(x -> { throw AppException.conflict("Impossible de restaurer: téléphone déjà utilisé"); });
                s.setIsArchived(false);
                s.setArchivedAt(null);
                s.setTelephone(phone);
                secretaires.save(s);
                restoreUser(s.getUserId(), email);
                return "Secrétaire restaurée avec succès";
            }
            case "patient" -> {
                Patient p = patients.findByIdAndIsArchivedTrue(id).orElseThrow(() -> AppException.notFound("Patient archivé non trouvé"));
                String email = checkRestoreEmail(p.getUserId());
                String phone = originalPhone(p.getTelephone());
                patients.findFirstByTelephoneAndIsArchivedFalse(phone).filter(x -> !x.getId().equals(p.getId()))
                        .ifPresent(x -> { throw AppException.conflict("Impossible de restaurer: téléphone déjà utilisé"); });
                p.setIsArchived(false);
                p.setArchivedAt(null);
                p.setTelephone(phone);
                patients.save(p);
                restoreUser(p.getUserId(), email);
                return "Patient restauré avec succès";
            }
            default -> throw AppException.badRequest("Type ou identifiant invalide");
        }
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getArchives(String type) {
        List<Map<String, Object>> out = new ArrayList<>();
        boolean all = "all".equals(type);
        if (all || "medecin".equals(type)) {
            for (Medecin md : medecins.findByIsArchivedTrueOrderByArchivedAtDesc()) {
                out.add(J.of("type", "medecin", "id", md.getId(), "userId", md.getUserId(),
                        "nomComplet", "Dr. " + md.getPrenom() + " " + md.getNom(),
                        "email", users.findById(md.getUserId()).map(User::getEmail).orElse(null),
                        "telephone", md.getTelephone(),
                        "archivedAt", md.getArchivedAt() != null ? md.getArchivedAt() : md.getUpdatedAt(),
                        "createdAt", md.getCreatedAt(), "details", J.of("specialite", md.getSpecialite())));
            }
        }
        if (all || "secretaire".equals(type)) {
            for (Secretaire s : secretaires.findByIsArchivedTrueOrderByArchivedAtDesc()) {
                String medecinAssigne = s.getMedecinId() == null ? null
                        : medecins.findById(s.getMedecinId()).map(md -> "Dr. " + md.getPrenom() + " " + md.getNom()).orElse(null);
                out.add(J.of("type", "secretaire", "id", s.getId(), "userId", s.getUserId(),
                        "nomComplet", s.getPrenom() + " " + s.getNom(),
                        "email", users.findById(s.getUserId()).map(User::getEmail).orElse(null),
                        "telephone", s.getTelephone(),
                        "archivedAt", s.getArchivedAt() != null ? s.getArchivedAt() : s.getUpdatedAt(),
                        "createdAt", s.getCreatedAt(), "details", J.of("medecinAssigne", medecinAssigne)));
            }
        }
        if (all || "patient".equals(type)) {
            for (Patient p : patients.findByIsArchivedTrueOrderByArchivedAtDesc()) {
                out.add(J.of("type", "patient", "id", p.getId(), "userId", p.getUserId(),
                        "nomComplet", p.getPrenom() + " " + p.getNom(),
                        "email", users.findById(p.getUserId()).map(User::getEmail).orElse(null),
                        "telephone", p.getTelephone(),
                        "archivedAt", p.getArchivedAt() != null ? p.getArchivedAt() : p.getUpdatedAt(),
                        "createdAt", p.getCreatedAt(), "details", J.of("groupeSanguin", p.getGroupeSanguin())));
            }
        }
        out.sort(Comparator.comparing((Map<String, Object> m) -> (Instant) m.get("archivedAt"),
                Comparator.nullsLast(Comparator.reverseOrder())));
        return out;
    }

    private static boolean blank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
