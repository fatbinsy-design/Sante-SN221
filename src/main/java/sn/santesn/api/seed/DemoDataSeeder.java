package sn.santesn.api.seed;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import sn.santesn.api.common.AppEnv;
import sn.santesn.api.domain.entity.*;
import sn.santesn.api.domain.enums.Role;
import sn.santesn.api.domain.repository.*;

/**
 * Données de démonstration (comptes fictifs) – équivalent de prisma/seed.safe.ts.
 * Activé uniquement si APP_SEED_DEMO=true ; idempotent : rien n'est recréé si l'email existe déjà.
 * Mot de passe de tous les comptes : password123 (à ne jamais utiliser en production).
 */
@Component
public class DemoDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final String DEMO_PASSWORD = "password123";

    record Doc(String key, String email, String name, String nom, String prenom, String specialite, String tel, String adresse, double tarif) {}
    record Sec(String email, String name, String nom, String prenom, String tel, String medecinKey) {}
    record Pat(String email, String name, String nom, String prenom, String tel, String naissance, String adresse, String groupe,
               boolean diabete, boolean hypertension, boolean hepatite, String autres) {}

    static final List<Doc> DOCTORS = List.of(
            new Doc("male", "dr.maley@gmail.com", "Dr Male", "Male", "Youssou", "Cardiologie", "221771234567", "Dakar, Senegal", 25000),
            new Doc("diop", "dr.diop@gmail.com", "Dr Diop", "Diop", "Moussa", "Dermatologie", "221771234568", "Dakar, Senegal", 20000),
            new Doc("sall", "dr.sall@gmail.com", "Dr Sall", "Sall", "Mamadou", "Generaliste", "221771234569", "Thies, Senegal", 15000),
            new Doc("faye", "dr.oumar.faye@santesn.demo", "Dr Oumar Faye", "Faye", "Oumar", "Pediatrie", "221771234570", "Saint-Louis, Senegal", 18000),
            new Doc("ba", "dr.khady.ba@santesn.demo", "Dr Khady Ba", "Ba", "Khady", "Gynecologie", "221771234571", "Kaolack, Senegal", 22000));

    static final List<Sec> SECRETARIES = List.of(
            new Sec("fatou@gmail.com", "Fatou Secretaire", "Seck", "Fatou", "221771111111", "male"),
            new Sec("mariam@gmail.com", "Mariam Secretaire", "Toure", "Mariam", "221771111112", "diop"),
            new Sec("aminata.cisse@santesn.demo", "Aminata Cisse", "Cisse", "Aminata", "221771111113", "faye"),
            new Sec("astou.sow@santesn.demo", "Astou Sow", "Sow", "Astou", "221771111114", "ba"));

    static final List<Pat> PATIENTS = List.of(
            new Pat("patient1@gmail.com", "Patient Test 1", "Diallo", "Amadou", "221771222222", "1990-05-15", "Dakar, Senegal", "O+", false, true, false, "Asthme leger"),
            new Pat("patient2@gmail.com", "Patient Test 2", "Ndiaye", "Aicha", "221771222223", "1985-08-22", "Pikine, Senegal", "A+", true, false, false, null),
            new Pat("patient3@gmail.com", "Patient Test 3", "Sarr", "Moussa", "221771222224", "1978-12-10", "Guediawaye, Senegal", "B+", false, true, true, "Hepatite B chronique"),
            new Pat("patient4@gmail.com", "Patient Test 4", "Ba", "Fatou", "221771222225", "1995-03-25", "Dakar, Senegal", "AB+", false, false, false, null),
            new Pat("patient5@gmail.com", "Patient Test 5", "Sene", "Ousmane", "221771222226", "1982-07-08", "Thies, Senegal", "O-", true, true, false, "Diabete type 2, Hypertension"));

    static final List<String[]> MEDICAMENTS = List.of(
            new String[]{"Paracetamol", "Comprime", "500mg"}, new String[]{"Amoxicilline", "Gelule", "500mg"},
            new String[]{"Aspirine", "Comprime", "100mg"}, new String[]{"Metformine", "Comprime", "850mg"},
            new String[]{"Captopril", "Comprime", "25mg"}, new String[]{"Ibuprofene", "Comprime", "400mg"});

    static final List<String> HEURES = List.of("09:00", "09:30", "10:00", "10:30", "11:00", "14:00", "14:30", "15:00");

    private final AppEnv env;
    private final UserRepository users;
    private final MedecinRepository medecins;
    private final SecretaireRepository secretaires;
    private final PatientRepository patients;
    private final CreneauDisponibleRepository creneaux;
    private final MedicamentRepository medicaments;
    private final PasswordEncoder encoder;

    public DemoDataSeeder(AppEnv env, UserRepository users, MedecinRepository medecins, SecretaireRepository secretaires,
                          PatientRepository patients, CreneauDisponibleRepository creneaux, MedicamentRepository medicaments,
                          PasswordEncoder encoder) {
        this.env = env;
        this.users = users;
        this.medecins = medecins;
        this.secretaires = secretaires;
        this.patients = patients;
        this.creneaux = creneaux;
        this.medicaments = medicaments;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!env.isTrue("APP_SEED_DEMO")) return;
        log.info("[Seed] Création des données de démonstration...");
        String hash = encoder.encode(DEMO_PASSWORD);

        userIfAbsent("admin.santesn@gmail.com", "Admin Principal", Role.admin, hash);

        Map<String, Integer> medecinIds = new HashMap<>();
        for (Doc d : DOCTORS) {
            User u = userIfAbsent(d.email(), d.name(), Role.medecin, hash);
            Medecin m = medecins.findByUserId(u.getId()).orElseGet(() -> {
                Medecin nm = new Medecin();
                nm.setUserId(u.getId());
                nm.setNom(d.nom());
                nm.setPrenom(d.prenom());
                nm.setSpecialite(d.specialite());
                nm.setTelephone(d.tel());
                nm.setAdresse(d.adresse());
                nm.setTarifConsultation(d.tarif());
                return medecins.save(nm);
            });
            medecinIds.put(d.key(), m.getId());
            for (int jour = 1; jour <= 5; jour++) {
                for (String h : HEURES) {
                    if (creneaux.findFirstByMedecinIdAndJourAndHeure(m.getId(), jour, h).isEmpty()) {
                        CreneauDisponible c = new CreneauDisponible();
                        c.setMedecinId(m.getId());
                        c.setJour(jour);
                        c.setHeure(h);
                        c.setActif(true);
                        creneaux.save(c);
                    }
                }
            }
        }
        for (Sec s : SECRETARIES) {
            User u = userIfAbsent(s.email(), s.name(), Role.secretaire, hash);
            if (secretaires.findByUserId(u.getId()).isEmpty()) {
                Secretaire sec = new Secretaire();
                sec.setUserId(u.getId());
                sec.setNom(s.nom());
                sec.setPrenom(s.prenom());
                sec.setTelephone(s.tel());
                sec.setMedecinId(medecinIds.get(s.medecinKey()));
                secretaires.save(sec);
            }
        }
        for (Pat p : PATIENTS) {
            User u = userIfAbsent(p.email(), p.name(), Role.patient, hash);
            if (patients.findByUserId(u.getId()).isEmpty() && patients.findByTelephone(p.tel()).isEmpty()) {
                Patient pt = new Patient();
                pt.setUserId(u.getId());
                pt.setNom(p.nom());
                pt.setPrenom(p.prenom());
                pt.setTelephone(p.tel());
                pt.setDateNaissance(LocalDate.parse(p.naissance()).atStartOfDay(ZoneOffset.UTC).toInstant());
                pt.setAdresse(p.adresse());
                pt.setGroupeSanguin(p.groupe());
                pt.setDiabete(p.diabete());
                pt.setHypertension(p.hypertension());
                pt.setHepatite(p.hepatite());
                pt.setAutresPathologies(p.autres());
                patients.save(pt);
            }
        }
        if (medicaments.count() == 0) {
            for (String[] m : MEDICAMENTS) {
                Medicament med = new Medicament();
                med.setNom(m[0]);
                med.setForme(m[1]);
                med.setDosage(m[2]);
                medicaments.save(med);
            }
        }
        log.info("[Seed] Données de démonstration prêtes (mot de passe : {}).", DEMO_PASSWORD);
    }

    private User userIfAbsent(String email, String name, Role role, String hash) {
        return users.findByEmail(email).orElseGet(() -> {
            User u = new User();
            u.setEmail(email);
            u.setName(name);
            u.setRole(role);
            u.setPassword(hash);
            return users.save(u);
        });
    }
}
