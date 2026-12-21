package sn.santesn.api.modules.admin;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import sn.santesn.api.common.ApiResponse;
import sn.santesn.api.common.AppException;
import sn.santesn.api.security.RequireAuth;

/**
 * Routes d'administration. Les corps de requête sont lus en JSON libre (comme l'API Node)
 * car l'interface d'administration envoie des champs partiels ; la validation est faite dans le service.
 */
@Tag(name = "Administration")
@RestController
@RequestMapping("/api/v1/admin")
@RequireAuth(roles = {"admin"})
public class AdminController {

    private final AdminService service;

    public AdminController(AdminService service) {
        this.service = service;
    }

    private static String str(JsonNode b, String k) {
        JsonNode n = b.get(k);
        return n == null || n.isNull() ? null : n.asText();
    }

    private static Double dbl(JsonNode b, String k) {
        JsonNode n = b.get(k);
        if (n == null || n.isNull() || n.asText().isBlank()) return null;
        try {
            return Double.parseDouble(n.asText());
        } catch (NumberFormatException e) {
            throw AppException.badRequest("Valeur numérique invalide pour \"" + k + "\"");
        }
    }

    private static Boolean bool(JsonNode b, String k) {
        JsonNode n = b.get(k);
        return n == null || n.isNull() ? null : n.asBoolean();
    }

    private static Object raw(JsonNode b, String k) {
        JsonNode n = b.get(k);
        if (n == null || n.isNull()) return null;
        return n.isNumber() ? n.numberValue() : n.asText();
    }

    @GetMapping("/medecins")
    public Map<String, Object> medecins() {
        return ApiResponse.success(service.getMedecins());
    }

    @GetMapping("/secretaires")
    public Map<String, Object> secretaires() {
        return ApiResponse.success(service.getSecretaires());
    }

    @GetMapping("/patients")
    public Map<String, Object> patients() {
        return ApiResponse.success(service.getPatients());
    }

    @GetMapping("/stats")
    public Map<String, Object> stats() {
        return ApiResponse.success(service.getStats());
    }

    @GetMapping("/archives")
    public Map<String, Object> archives(@RequestParam(required = false, defaultValue = "all") String type) {
        String t = type.toLowerCase();
        if (!t.matches("all|medecin|secretaire|patient")) {
            throw AppException.badRequest("Type invalide. Utilisez all, medecin, secretaire ou patient");
        }
        return ApiResponse.success(service.getArchives(t), "Archives chargées");
    }

    @PostMapping("/archives/{type}/{id}/restore")
    public Map<String, Object> restore(@PathVariable String type, @PathVariable Integer id) {
        String t = type.toLowerCase();
        if (!t.matches("medecin|secretaire|patient") || id <= 0) throw AppException.badRequest("Type ou identifiant invalide");
        return ApiResponse.success(null, service.restore(t, id));
    }

    private AdminService.MedecinInput medecinInput(JsonNode b) {
        return new AdminService.MedecinInput(str(b, "email"), str(b, "password"), str(b, "name"), str(b, "nom"), str(b, "prenom"),
                str(b, "specialite"), str(b, "telephone"), str(b, "adresse"), dbl(b, "tarif_consultation"));
    }

    @PostMapping("/medecins")
    public Map<String, Object> createMedecin(@RequestBody JsonNode b) {
        return ApiResponse.success(service.createMedecin(medecinInput(b)), "Médecin créé avec succès");
    }

    @PutMapping("/medecins/{id}")
    public Map<String, Object> updateMedecin(@PathVariable Integer id, @RequestBody JsonNode b) {
        return ApiResponse.success(service.updateMedecin(id, medecinInput(b)), "Médecin mis à jour");
    }

    @DeleteMapping("/medecins/{id}")
    public Map<String, Object> deleteMedecin(@PathVariable Integer id) {
        service.archive("medecin", id);
        return ApiResponse.success(null, "Médecin archivé");
    }

    private AdminService.SecretaireInput secretaireInput(JsonNode b) {
        return new AdminService.SecretaireInput(str(b, "email"), str(b, "password"), str(b, "name"), str(b, "nom"), str(b, "prenom"),
                str(b, "telephone"), raw(b, "medecinId"), b.has("medecinId"));
    }

    @PostMapping("/secretaires")
    public Map<String, Object> createSecretaire(@RequestBody JsonNode b) {
        return ApiResponse.success(service.createSecretaire(secretaireInput(b)), "Secrétaire créé avec succès");
    }

    @PutMapping("/secretaires/{id}")
    public Map<String, Object> updateSecretaire(@PathVariable Integer id, @RequestBody JsonNode b) {
        return ApiResponse.success(service.updateSecretaire(id, secretaireInput(b)), "Secrétaire mis à jour");
    }

    @DeleteMapping("/secretaires/{id}")
    public Map<String, Object> deleteSecretaire(@PathVariable Integer id) {
        service.archive("secretaire", id);
        return ApiResponse.success(null, "Secrétaire archivé");
    }

    private AdminService.PatientInput patientInput(JsonNode b) {
        return new AdminService.PatientInput(str(b, "email"), str(b, "password"), str(b, "name"), str(b, "nom"), str(b, "prenom"),
                str(b, "telephone"), str(b, "date_naissance"), str(b, "adresse"), str(b, "groupe_sanguin"),
                bool(b, "diabete"), bool(b, "hypertension"), bool(b, "hepatite"), str(b, "autres_pathologies"));
    }

    @PostMapping("/patients")
    public Map<String, Object> createPatient(@RequestBody JsonNode b) {
        return ApiResponse.success(service.createPatient(patientInput(b)), "Patient créé avec succès");
    }

    @PutMapping("/patients/{id}")
    public Map<String, Object> updatePatient(@PathVariable Integer id, @RequestBody JsonNode b) {
        return ApiResponse.success(service.updatePatient(id, patientInput(b), b.has("date_naissance")), "Patient mis à jour");
    }

    @DeleteMapping("/patients/{id}")
    public Map<String, Object> deletePatient(@PathVariable Integer id) {
        service.archive("patient", id);
        return ApiResponse.success(null, "Patient archivé");
    }
}
