package sn.santesn.api.common;

import java.util.Map;
import org.springframework.stereotype.Component;
import sn.santesn.api.domain.repository.*;

/**
 * Chargement des relations à inclure dans les réponses (équivalent des "include" Prisma).
 * Les recherches se font par identifiant ; le cache de premier niveau JPA évite les requêtes répétées.
 */
@Component
public class Includes {

    private final UserRepository users;
    private final PatientRepository patients;
    private final MedecinRepository medecins;
    private final SecretaireRepository secretaires;
    private final ConsultationRepository consultations;
    private final PaiementRepository paiements;
    private final RendezVousRepository rendezVous;
    private final OrdonnanceRepository ordonnances;

    public Includes(UserRepository users, PatientRepository patients, MedecinRepository medecins,
                    SecretaireRepository secretaires, ConsultationRepository consultations,
                    PaiementRepository paiements, RendezVousRepository rendezVous, OrdonnanceRepository ordonnances) {
        this.users = users;
        this.patients = patients;
        this.medecins = medecins;
        this.secretaires = secretaires;
        this.consultations = consultations;
        this.paiements = paiements;
        this.rendezVous = rendezVous;
        this.ordonnances = ordonnances;
    }

    public Map<String, Object> safeUser(Integer userId) {
        return userId == null ? null : users.findById(userId).map(Views::safeUser).orElse(null);
    }

    public Map<String, Object> user(Integer userId) {
        return userId == null ? null : users.findById(userId).map(Views::user).orElse(null);
    }

    public Map<String, Object> patient(Integer id) {
        return id == null ? null : patients.findById(id).map(Views::patient).orElse(null);
    }

    public Map<String, Object> patientWithUser(Integer id) {
        if (id == null) return null;
        return patients.findById(id).map(p -> {
            Map<String, Object> m = Views.patient(p);
            m.put("user", safeUser(p.getUserId()));
            return m;
        }).orElse(null);
    }

    public Map<String, Object> medecin(Integer id) {
        return id == null ? null : medecins.findById(id).map(Views::medecin).orElse(null);
    }

    public Map<String, Object> medecinWithUser(Integer id) {
        if (id == null) return null;
        return medecins.findById(id).map(md -> {
            Map<String, Object> m = Views.medecin(md);
            m.put("user", safeUser(md.getUserId()));
            return m;
        }).orElse(null);
    }

    public Map<String, Object> secretaire(Integer id) {
        return id == null ? null : secretaires.findById(id).map(Views::secretaire).orElse(null);
    }

    public Map<String, Object> consultationOfRdv(Integer rdvId) {
        return rdvId == null ? null : consultations.findByRendezVousId(rdvId).map(Views::consultation).orElse(null);
    }

    public Map<String, Object> paiementOfRdv(Integer rdvId) {
        return rdvId == null ? null : paiements.findByRendezVousId(rdvId).map(Views::paiement).orElse(null);
    }

    public Map<String, Object> rendezVous(Integer id) {
        return id == null ? null : rendezVous.findById(id).map(Views::rendezVous).orElse(null);
    }

    public Map<String, Object> consultation(Integer id) {
        return id == null ? null : consultations.findById(id).map(Views::consultation).orElse(null);
    }

    public Map<String, Object> ordonnanceOfConsultation(Integer consultationId) {
        return consultationId == null ? null
                : ordonnances.findByConsultationId(consultationId).map(Views::ordonnance).orElse(null);
    }
}
