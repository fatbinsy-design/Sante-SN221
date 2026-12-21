package sn.santesn.api.modules.medecin;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.santesn.api.common.AppException;
import sn.santesn.api.common.J;
import sn.santesn.api.common.Views;
import sn.santesn.api.domain.entity.CreneauDisponible;
import sn.santesn.api.domain.entity.Medecin;
import sn.santesn.api.domain.entity.User;
import sn.santesn.api.domain.repository.ConsultationRepository;
import sn.santesn.api.domain.repository.CreneauDisponibleRepository;
import sn.santesn.api.domain.repository.MedecinRepository;
import sn.santesn.api.domain.repository.SecretaireRepository;
import sn.santesn.api.domain.repository.UserRepository;
import sn.santesn.api.modules.auth.AuthService;

@Service
public class MedecinService {

    private final MedecinRepository medecins;
    private final UserRepository users;
    private final CreneauDisponibleRepository creneaux;
    private final SecretaireRepository secretaires;
    private final ConsultationRepository consultations;

    public MedecinService(MedecinRepository medecins, UserRepository users, CreneauDisponibleRepository creneaux,
                          SecretaireRepository secretaires, ConsultationRepository consultations) {
        this.medecins = medecins;
        this.users = users;
        this.creneaux = creneaux;
        this.secretaires = secretaires;
        this.consultations = consultations;
    }

    /** Médecin + user { email, avatarUrl } (format de l'API Node). */
    Map<String, Object> withUserEmail(Medecin m) {
        Map<String, Object> out = Views.medecin(m);
        User u = users.findById(m.getUserId()).orElse(null);
        out.put("user", u == null ? null : J.of("email", u.getEmail(), "avatarUrl", u.getAvatarUrl()));
        return out;
    }

    static Specification<Medecin> active() {
        return (root, q, cb) -> cb.and(cb.isFalse(root.get("isArchived")), cb.isFalse(root.get("user").get("isArchived")));
    }

    @Transactional(readOnly = true)
    public Page<Map<String, Object>> findAll(int page, int limit, String specialite) {
        Specification<Medecin> spec = active();
        if (specialite != null && !specialite.isBlank()) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("specialite"), specialite));
        }
        return medecins.findAll(spec, PageRequest.of(page - 1, limit, Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(m -> {
                    Map<String, Object> out = Views.medecin(m);
                    out.put("user", J.of("email", users.findById(m.getUserId()).map(User::getEmail).orElse(null)));
                    return out;
                });
    }

    @Transactional(readOnly = true)
    public Map<String, Object> findById(Integer id) {
        Medecin m = medecins.findActiveById(id).orElseThrow(() -> AppException.notFound("Médecin non trouvé"));
        Map<String, Object> out = withUserEmail(m);
        out.put("creneaux", creneaux.findByMedecinIdOrderByJourAscHeureAsc(m.getId()).stream().map(Views::creneauDisponible).toList());
        out.put("secretaires", secretaires.findByMedecinId(m.getId()).stream().map(s -> {
            Map<String, Object> sm = Views.secretaire(s);
            User su = users.findById(s.getUserId()).orElse(null);
            sm.put("user", su == null ? null : J.of("email", su.getEmail(), "name", su.getName()));
            return sm;
        }).toList());
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> findByUserId(Integer userId) {
        Medecin m = medecins.findActiveByUserId(userId).orElseThrow(() -> AppException.notFound("Profil médecin non trouvé"));
        return withUserEmail(m);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> findBySpecialite(String specialite) {
        return medecins.findActiveBySpecialite(specialite).stream().map(this::withUserEmail).toList();
    }

    @Transactional(readOnly = true)
    public List<String> getSpecialites() {
        return medecins.findActiveSpecialites();
    }

    /** Catalogue public : médecins, spécialités (services) et statistiques globales. */
    @Transactional(readOnly = true)
    public Map<String, Object> getPublicCatalog() {
        List<Map<String, Object>> doctors = new ArrayList<>();
        for (Medecin m : medecins.findAllActiveOrdered()) {
            List<CreneauDisponible> slots = creneaux.findByMedecinIdAndActifTrueOrderByJourAscHeureAsc(m.getId());
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("id", m.getId());
            d.put("nom", m.getNom());
            d.put("prenom", m.getPrenom());
            d.put("nomComplet", (m.getPrenom() + " " + m.getNom()).trim());
            d.put("specialite", m.getSpecialite());
            d.put("tarifConsultation", m.getTarifConsultation());
            d.put("activeSlotCount", slots.size());
            d.put("consultationCount", consultations.countByMedecinIdAndIsArchivedFalse(m.getId()));
            d.put("nextAvailableSlot", slots.isEmpty() ? null : J.of("jour", slots.get(0).getJour(), "heure", slots.get(0).getHeure()));
            doctors.add(d);
        }

        Map<String, Map<String, Object>> acc = new LinkedHashMap<>();
        for (Map<String, Object> d : doctors) {
            String spec = (String) d.get("specialite");
            double tarif = ((Number) d.get("tarifConsultation")).doubleValue();
            int slotsCount = (Integer) d.get("activeSlotCount");
            @SuppressWarnings("unchecked")
            Map<String, Object> next = (Map<String, Object>) d.get("nextAvailableSlot");
            Map<String, Object> cur = acc.get(spec);
            if (cur == null) {
                cur = new LinkedHashMap<>();
                cur.put("specialite", spec);
                cur.put("doctorCount", 1);
                cur.put("activeSlotCount", slotsCount);
                cur.put("total", tarif);
                cur.put("min", tarif);
                cur.put("max", tarif);
                List<String> sample = new ArrayList<>();
                sample.add((String) d.get("nomComplet"));
                cur.put("sampleDoctors", sample);
                cur.put("nextAvailableSlot", next);
                acc.put(spec, cur);
                continue;
            }
            cur.put("doctorCount", (Integer) cur.get("doctorCount") + 1);
            cur.put("activeSlotCount", (Integer) cur.get("activeSlotCount") + slotsCount);
            cur.put("total", (Double) cur.get("total") + tarif);
            cur.put("min", Math.min((Double) cur.get("min"), tarif));
            cur.put("max", Math.max((Double) cur.get("max"), tarif));
            @SuppressWarnings("unchecked")
            List<String> sample = (List<String>) cur.get("sampleDoctors");
            if (sample.size() < 3) sample.add((String) d.get("nomComplet"));
            @SuppressWarnings("unchecked")
            Map<String, Object> best = (Map<String, Object>) cur.get("nextAvailableSlot");
            if (next != null && (best == null || (Integer) next.get("jour") < (Integer) best.get("jour")
                    || (next.get("jour").equals(best.get("jour")) && ((String) next.get("heure")).compareTo((String) best.get("heure")) < 0))) {
                cur.put("nextAvailableSlot", next);
            }
        }

        List<Map<String, Object>> services = new ArrayList<>();
        for (Map<String, Object> s : acc.values()) {
            int count = (Integer) s.get("doctorCount");
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("slug", toSlug((String) s.get("specialite")));
            out.put("specialite", s.get("specialite"));
            out.put("doctorCount", count);
            out.put("activeSlotCount", s.get("activeSlotCount"));
            out.put("averageTarifConsultation", count > 0 ? round2((Double) s.get("total") / count) : 0);
            out.put("minTarifConsultation", s.get("min"));
            out.put("maxTarifConsultation", s.get("max"));
            out.put("sampleDoctors", s.get("sampleDoctors"));
            out.put("nextAvailableSlot", s.get("nextAvailableSlot"));
            services.add(out);
        }
        services.sort(Comparator.<Map<String, Object>>comparingInt(s -> -((Integer) s.get("doctorCount")))
                .thenComparing(s -> (String) s.get("specialite"), java.text.Collator.getInstance(java.util.Locale.FRENCH)));

        double totalTarif = doctors.stream().mapToDouble(d -> ((Number) d.get("tarifConsultation")).doubleValue()).sum();
        int totalSlots = doctors.stream().mapToInt(d -> (Integer) d.get("activeSlotCount")).sum();
        return J.of("doctors", doctors, "services", services, "stats", J.of(
                "totalDoctors", doctors.size(),
                "totalSpecialities", services.size(),
                "totalActiveSlots", totalSlots,
                "averageTarifConsultation", doctors.isEmpty() ? 0 : round2(totalTarif / doctors.size())));
    }

    public record UpdateMedecinCommand(String prenom, String nom, String specialite, String telephone, String adresse,
                                       Double tarif_consultation, String email, String avatarUrl) {}

    @Transactional
    public Map<String, Object> update(Integer id, UpdateMedecinCommand in) {
        Medecin m = medecins.findById(id).orElseThrow(() -> AppException.notFound("Médecin non trouvé"));
        User u = users.findById(m.getUserId()).orElseThrow(() -> AppException.notFound("Médecin non trouvé"));
        String prenom = in.prenom() != null && !in.prenom().isBlank() ? in.prenom().trim() : m.getPrenom();
        String nom = in.nom() != null && !in.nom().isBlank() ? in.nom().trim() : m.getNom();
        String email = in.email() != null && !in.email().isBlank() ? in.email().trim().toLowerCase() : u.getEmail();
        boolean emailTaken = users.findActiveByEmailList(email).stream().anyMatch(x -> !x.getId().equals(u.getId()));
        if (emailTaken) throw AppException.badRequest("Cet email est déjà utilisé");

        u.setName((prenom + " " + nom).trim());
        u.setEmail(email);
        if (in.avatarUrl() != null) {
            String avatar = in.avatarUrl().trim();
            if (!avatar.isEmpty() && !AuthService.isValidAvatar(avatar)) {
                throw AppException.badRequest("Photo invalide. Utilisez une URL HTTP(S) ou importez une image PNG, JPG, WEBP ou GIF.");
            }
            u.setAvatarUrl(avatar.isEmpty() ? null : avatar);
        }
        users.save(u);

        m.setPrenom(prenom);
        m.setNom(nom);
        if (in.specialite() != null) m.setSpecialite(in.specialite().trim());
        if (in.telephone() != null) m.setTelephone(in.telephone().trim());
        if (in.adresse() != null) m.setAdresse(in.adresse().trim());
        if (in.tarif_consultation() != null) m.setTarifConsultation(in.tarif_consultation());
        medecins.save(m);
        return withUserEmail(m);
    }

    static String toSlug(String value) {
        String s = Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("[\\u0300-\\u036f]", "").toLowerCase();
        return s.replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
    }

    static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
