package sn.santesn.api.modules.stats;

import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import sn.santesn.api.common.ApiResponse;
import sn.santesn.api.common.J;
import sn.santesn.api.domain.enums.StatutRendezVous;
import sn.santesn.api.domain.repository.*;
import sn.santesn.api.security.RequireAuth;

/** Statistiques du tableau de bord administrateur (requêtes d'agrégation). */
@Tag(name = "Statistiques")
@RestController
@RequestMapping("/api/v1/stats")
@RequireAuth(roles = {"admin"})
public class StatsController {

    private final PatientRepository patients;
    private final MedecinRepository medecins;
    private final SecretaireRepository secretaires;
    private final RendezVousRepository rdvs;
    private final ConsultationRepository consultations;
    private final CreneauDisponibleRepository creneaux;

    public StatsController(PatientRepository patients, MedecinRepository medecins, SecretaireRepository secretaires,
                           RendezVousRepository rdvs, ConsultationRepository consultations, CreneauDisponibleRepository creneaux) {
        this.patients = patients;
        this.medecins = medecins;
        this.secretaires = secretaires;
        this.rdvs = rdvs;
        this.consultations = consultations;
        this.creneaux = creneaux;
    }

    private static Instant startOfMonth() {
        return LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1).atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    @GetMapping("/dashboard")
    @Transactional(readOnly = true)
    public Map<String, Object> dashboard() {
        Instant som = startOfMonth();
        return ApiResponse.success(J.of(
                "totalPatients", patients.count(),
                "totalMedecins", medecins.count(),
                "totalRendezVous", rdvs.count(),
                "totalConsultations", consultations.count(),
                "rdvCeMois", rdvs.countByDateGreaterThanEqual(som),
                "consultationsCeMois", consultations.countByDateGreaterThanEqual(som)));
    }

    @GetMapping("/globales")
    @Transactional(readOnly = true)
    public Map<String, Object> globales() {
        Instant som = startOfMonth();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Instant sod = today.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant eod = today.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        long rdvCeMois = rdvs.countByDateGreaterThanEqual(som);
        long consultationsCeMois = consultations.countByDateGreaterThanEqual(som);
        long totalConsultations = consultations.count();
        return ApiResponse.success(J.of(
                "patients", J.of("total", patients.count(), "actifs", rdvs.countDistinctPatientsSince(som),
                        "rdv_ce_mois", rdvCeMois, "consultations_ce_mois", consultationsCeMois),
                "medecins", J.of("total", medecins.count(), "disponibles", creneaux.countDistinctMedecinsActifs(),
                        "rdv_ce_mois", rdvCeMois, "consultations_effectuees", totalConsultations),
                "secretaires", J.of("total", secretaires.count(), "rdv_geres_ce_mois", rdvCeMois,
                        "consultations_enregistrees", consultationsCeMois),
                "general", J.of("rdv_total", rdvs.count(), "consultations_total", totalConsultations,
                        "rdv_ce_jour", rdvs.countByDateGreaterThanEqualAndDateLessThan(sod, eod),
                        "rdv_en_attente", rdvs.countByStatut(StatutRendezVous.en_attente))));
    }

    @GetMapping("/graphiques")
    @Transactional(readOnly = true)
    public Map<String, Object> graphiques() {
        LocalDate first = LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1).minusMonths(5);
        Map<String, int[]> months = new LinkedHashMap<>();
        Map<String, String> labels = new LinkedHashMap<>();
        for (int i = 0; i < 6; i++) {
            LocalDate d = first.plusMonths(i);
            String key = d.getYear() + "-" + d.getMonthValue();
            months.put(key, new int[2]);
            labels.put(key, d.getMonth().getDisplayName(TextStyle.SHORT, Locale.FRENCH));
        }
        Instant start = first.atStartOfDay(ZoneOffset.UTC).toInstant();
        for (Instant i : consultations.findDatesSince(start)) {
            LocalDate d = i.atZone(ZoneOffset.UTC).toLocalDate();
            int[] c = months.get(d.getYear() + "-" + d.getMonthValue());
            if (c != null) c[0]++;
        }
        for (Instant i : rdvs.findDatesSince(start)) {
            LocalDate d = i.atZone(ZoneOffset.UTC).toLocalDate();
            int[] c = months.get(d.getYear() + "-" + d.getMonthValue());
            if (c != null) c[1]++;
        }
        List<Map<String, Object>> cons = new ArrayList<>();
        List<Map<String, Object>> rdv = new ArrayList<>();
        months.forEach((k, v) -> {
            cons.add(J.of("mois", labels.get(k), "count", v[0]));
            rdv.add(J.of("mois", labels.get(k), "count", v[1]));
        });
        List<Map<String, Object>> parStatut = rdvs.countByStatutGrouped().stream()
                .map(row -> J.of("statut", row[0], "count", row[1])).toList();
        return ApiResponse.success(J.of("consultationsParMois", cons, "rendezVousParMois", rdv, "rendezVousParStatut", parStatut));
    }
}
