package sn.santesn.api.security;

/**
 * Utilisateur authentifié extrait du jeton JWT (mêmes champs que le payload de l'API Node :
 * id, email, role et identifiant métier patientId / medecinId / secretaireId).
 */
public record AuthUser(Integer id, String email, String role, Integer patientId, Integer medecinId, Integer secretaireId) {

    public boolean hasRole(String r) {
        return r != null && r.equals(role);
    }

    public boolean isPatient() { return "patient".equals(role); }
    public boolean isMedecin() { return "medecin".equals(role); }
    public boolean isSecretaire() { return "secretaire".equals(role); }
    public boolean isAdmin() { return "admin".equals(role); }
}
