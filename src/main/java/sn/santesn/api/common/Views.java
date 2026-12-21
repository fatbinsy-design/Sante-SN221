package sn.santesn.api.common;

import java.util.LinkedHashMap;
import java.util.Map;
import sn.santesn.api.domain.entity.*;

/**
 * Conversion des entités JPA en objets JSON avec les mêmes noms de champs que les réponses Prisma
 * (ex. date_naissance, tarif_consultation). Le mot de passe n'est jamais exposé.
 */
public final class Views {

    private Views() {}

    public static Map<String, Object> user(User e) {
        if (e == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("email", e.getEmail());
        m.put("name", e.getName());
        m.put("avatarUrl", e.getAvatarUrl());
        m.put("role", e.getRole());
        m.put("emailVerifiedAt", e.getEmailVerifiedAt());
        m.put("isArchived", e.getIsArchived());
        m.put("archivedAt", e.getArchivedAt());
        m.put("createdAt", e.getCreatedAt());
        m.put("updatedAt", e.getUpdatedAt());
        return m;
    }

    public static Map<String, Object> patient(Patient e) {
        if (e == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("userId", e.getUserId());
        m.put("nom", e.getNom());
        m.put("prenom", e.getPrenom());
        m.put("telephone", e.getTelephone());
        m.put("date_naissance", e.getDateNaissance());
        m.put("adresse", e.getAdresse());
        m.put("groupe_sanguin", e.getGroupeSanguin());
        m.put("diabete", e.getDiabete());
        m.put("hypertension", e.getHypertension());
        m.put("hepatite", e.getHepatite());
        m.put("autres_pathologies", e.getAutresPathologies());
        m.put("isArchived", e.getIsArchived());
        m.put("archivedAt", e.getArchivedAt());
        m.put("createdAt", e.getCreatedAt());
        m.put("updatedAt", e.getUpdatedAt());
        return m;
    }

    public static Map<String, Object> medecin(Medecin e) {
        if (e == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("userId", e.getUserId());
        m.put("nom", e.getNom());
        m.put("prenom", e.getPrenom());
        m.put("specialite", e.getSpecialite());
        m.put("telephone", e.getTelephone());
        m.put("adresse", e.getAdresse());
        m.put("tarif_consultation", e.getTarifConsultation());
        m.put("isArchived", e.getIsArchived());
        m.put("archivedAt", e.getArchivedAt());
        m.put("createdAt", e.getCreatedAt());
        m.put("updatedAt", e.getUpdatedAt());
        return m;
    }

    public static Map<String, Object> secretaire(Secretaire e) {
        if (e == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("userId", e.getUserId());
        m.put("medecinId", e.getMedecinId());
        m.put("nom", e.getNom());
        m.put("prenom", e.getPrenom());
        m.put("telephone", e.getTelephone());
        m.put("isArchived", e.getIsArchived());
        m.put("archivedAt", e.getArchivedAt());
        m.put("createdAt", e.getCreatedAt());
        m.put("updatedAt", e.getUpdatedAt());
        return m;
    }

    public static Map<String, Object> rendezVous(RendezVous e) {
        if (e == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("numero", e.getNumero());
        m.put("date", e.getDate());
        m.put("heure", e.getHeure());
        m.put("patientId", e.getPatientId());
        m.put("medecinId", e.getMedecinId());
        m.put("type", e.getType());
        m.put("statut", e.getStatut());
        m.put("urgent_ia", e.getUrgentIa());
        m.put("motif", e.getMotif());
        m.put("raison_refus", e.getRaisonRefus());
        m.put("prestation_type", e.getPrestationType());
        m.put("createdAt", e.getCreatedAt());
        m.put("updatedAt", e.getUpdatedAt());
        return m;
    }

    public static Map<String, Object> rendezVousTransitionLog(RendezVousTransitionLog e) {
        if (e == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("rendezVousId", e.getRendezVousId());
        m.put("fromStatut", e.getFromStatut());
        m.put("toStatut", e.getToStatut());
        m.put("actorRole", e.getActorRole());
        m.put("actorUserId", e.getActorUserId());
        m.put("reason", e.getReason());
        m.put("metadata", e.getMetadata());
        m.put("createdAt", e.getCreatedAt());
        return m;
    }

    public static Map<String, Object> consultation(Consultation e) {
        if (e == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("rendezVousId", e.getRendezVousId());
        m.put("patientId", e.getPatientId());
        m.put("medecinId", e.getMedecinId());
        m.put("date", e.getDate());
        m.put("heure", e.getHeure());
        m.put("type", e.getType());
        m.put("statut", e.getStatut());
        m.put("constantes", e.getConstantes());
        m.put("diagnostic", e.getDiagnostic());
        m.put("observations", e.getObservations());
        m.put("isArchived", e.getIsArchived());
        m.put("archivedAt", e.getArchivedAt());
        m.put("createdAt", e.getCreatedAt());
        m.put("updatedAt", e.getUpdatedAt());
        return m;
    }

    public static Map<String, Object> consultationPresence(ConsultationPresence e) {
        if (e == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("consultationId", e.getConsultationId());
        m.put("role", e.getRole());
        m.put("userId", e.getUserId());
        m.put("lastSeenAt", e.getLastSeenAt());
        m.put("createdAt", e.getCreatedAt());
        m.put("updatedAt", e.getUpdatedAt());
        return m;
    }

    public static Map<String, Object> ordonnance(Ordonnance e) {
        if (e == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("consultationId", e.getConsultationId());
        m.put("patientId", e.getPatientId());
        m.put("medecinId", e.getMedecinId());
        m.put("contenu", e.getContenu());
        m.put("date_creation", e.getDateCreation());
        m.put("isArchived", e.getIsArchived());
        m.put("archivedAt", e.getArchivedAt());
        m.put("createdAt", e.getCreatedAt());
        m.put("updatedAt", e.getUpdatedAt());
        return m;
    }

    public static Map<String, Object> medicament(Medicament e) {
        if (e == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("nom", e.getNom());
        m.put("forme", e.getForme());
        m.put("dosage", e.getDosage());
        m.put("createdAt", e.getCreatedAt());
        m.put("updatedAt", e.getUpdatedAt());
        return m;
    }

    public static Map<String, Object> medicamentOnOrdonnance(MedicamentOnOrdonnance e) {
        if (e == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ordonnanceId", e.getOrdonnanceId());
        m.put("medicamentId", e.getMedicamentId());
        m.put("posologie", e.getPosologie());
        m.put("duree", e.getDuree());
        m.put("quantite", e.getQuantite());
        return m;
    }

    public static Map<String, Object> paiement(Paiement e) {
        if (e == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("patientId", e.getPatientId());
        m.put("rendezVousId", e.getRendezVousId());
        m.put("montant", e.getMontant());
        m.put("methode", e.getMethode());
        m.put("statut", e.getStatut());
        m.put("transactionId", e.getTransactionId());
        m.put("date_paiement", e.getDatePaiement());
        m.put("isArchived", e.getIsArchived());
        m.put("archivedAt", e.getArchivedAt());
        m.put("createdAt", e.getCreatedAt());
        m.put("updatedAt", e.getUpdatedAt());
        return m;
    }

    public static Map<String, Object> prestation(Prestation e) {
        if (e == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("consultationId", e.getConsultationId());
        m.put("patientId", e.getPatientId());
        m.put("type", e.getType());
        m.put("statut", e.getStatut());
        m.put("resultat", e.getResultat());
        m.put("date_realisation", e.getDateRealisation());
        m.put("isArchived", e.getIsArchived());
        m.put("archivedAt", e.getArchivedAt());
        m.put("createdAt", e.getCreatedAt());
        m.put("updatedAt", e.getUpdatedAt());
        return m;
    }

    public static Map<String, Object> creneauDisponible(CreneauDisponible e) {
        if (e == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("medecinId", e.getMedecinId());
        m.put("jour", e.getJour());
        m.put("heure", e.getHeure());
        m.put("actif", e.getActif());
        return m;
    }

    public static Map<String, Object> notification(Notification e) {
        if (e == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("userId", e.getUserId());
        m.put("titre", e.getTitre());
        m.put("message", e.getMessage());
        m.put("lu", e.getLu());
        m.put("isArchived", e.getIsArchived());
        m.put("archivedAt", e.getArchivedAt());
        m.put("createdAt", e.getCreatedAt());
        return m;
    }

    public static Map<String, Object> chatThread(ChatThread e) {
        if (e == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("participantAUserId", e.getParticipantAUserId());
        m.put("participantBUserId", e.getParticipantBUserId());
        m.put("lastMessageAt", e.getLastMessageAt());
        m.put("createdAt", e.getCreatedAt());
        m.put("updatedAt", e.getUpdatedAt());
        return m;
    }

    public static Map<String, Object> chatMessage(ChatMessage e) {
        if (e == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("threadId", e.getThreadId());
        m.put("senderUserId", e.getSenderUserId());
        m.put("content", e.getContent());
        m.put("readAt", e.getReadAt());
        m.put("createdAt", e.getCreatedAt());
        return m;
    }

    public static Map<String, Object> patientTriageEvaluation(PatientTriageEvaluation e) {
        if (e == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("patientId", e.getPatientId());
        m.put("responses", e.getResponses());
        m.put("niveau", e.getNiveau());
        m.put("urgent", e.getUrgent());
        m.put("specialiteConseillee", e.getSpecialiteConseillee());
        m.put("recommandations", e.getRecommandations());
        m.put("redFlags", e.getRedFlags());
        m.put("needsHumanReview", e.getNeedsHumanReview());
        m.put("orientation", e.getOrientation());
        m.put("aiModel", e.getAiModel());
        m.put("createdAt", e.getCreatedAt());
        return m;
    }

    public static Map<String, Object> appSetting(AppSetting e) {
        if (e == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("key", e.getKey());
        m.put("value", e.getValue());
        m.put("createdAt", e.getCreatedAt());
        m.put("updatedAt", e.getUpdatedAt());
        return m;
    }

    public static Map<String, Object> userSetting(UserSetting e) {
        if (e == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", e.getId());
        m.put("userId", e.getUserId());
        m.put("value", e.getValue());
        m.put("createdAt", e.getCreatedAt());
        m.put("updatedAt", e.getUpdatedAt());
        return m;
    }

    /** Équivalent de SAFE_USER_SELECT : { id, email, name, role }. */
    public static Map<String, Object> safeUser(User u) {
        if (u == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("email", u.getEmail());
        m.put("name", u.getName());
        m.put("role", u.getRole());
        return m;
    }

    /** Patient + user (champs sûrs). */
    public static Map<String, Object> patientWithUser(Patient p) {
        if (p == null) return null;
        Map<String, Object> m = patient(p);
        m.put("user", safeUser(p.getUser()));
        return m;
    }

    /** Médecin + user (champs sûrs). */
    public static Map<String, Object> medecinWithUser(Medecin md) {
        if (md == null) return null;
        Map<String, Object> m = medecin(md);
        m.put("user", safeUser(md.getUser()));
        return m;
    }
}
