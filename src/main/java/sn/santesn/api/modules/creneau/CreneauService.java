package sn.santesn.api.modules.creneau;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sn.santesn.api.common.AppException;
import sn.santesn.api.common.Includes;
import sn.santesn.api.common.Views;
import sn.santesn.api.domain.entity.CreneauDisponible;
import sn.santesn.api.domain.repository.CreneauDisponibleRepository;
import sn.santesn.api.domain.repository.MedecinRepository;

/** Gestion des créneaux hebdomadaires des médecins (jour 0 = dimanche ... 6 = samedi). */
@Service
public class CreneauService {

    private final CreneauDisponibleRepository repo;
    private final MedecinRepository medecins;
    private final Includes includes;

    public CreneauService(CreneauDisponibleRepository repo, MedecinRepository medecins, Includes includes) {
        this.repo = repo;
        this.medecins = medecins;
        this.includes = includes;
    }

    private Map<String, Object> withMedecin(CreneauDisponible c) {
        Map<String, Object> m = Views.creneauDisponible(c);
        m.put("medecin", includes.medecin(c.getMedecinId()));
        return m;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> findAll() {
        return repo.findByActifTrueOrderByJourAscHeureAsc().stream().map(c -> {
            Map<String, Object> m = Views.creneauDisponible(c);
            m.put("medecin", includes.medecinWithUser(c.getMedecinId()));
            return m;
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> findByMedecinId(Integer medecinId, boolean includeInactive) {
        List<CreneauDisponible> list = includeInactive
                ? repo.findByMedecinIdOrderByJourAscHeureAsc(medecinId)
                : repo.findByMedecinIdAndActifTrueOrderByJourAscHeureAsc(medecinId);
        return list.stream().map(Views::creneauDisponible).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> findByMedecinIdAndDay(Integer medecinId, Integer jour) {
        return repo.findByMedecinIdAndJourAndActifTrueOrderByHeureAsc(medecinId, jour).stream()
                .map(Views::creneauDisponible).toList();
    }

    @Transactional
    public Map<String, Object> create(Integer medecinId, Integer jour, String heure, Boolean actif) {
        medecins.findById(medecinId).orElseThrow(() -> AppException.notFound("Médecin non trouvé"));
        var existing = repo.findFirstByMedecinIdAndJourAndHeure(medecinId, jour, heure);
        if (existing.isPresent()) {
            CreneauDisponible c = existing.get();
            if (!Boolean.TRUE.equals(c.getActif())) {
                c.setActif(true);
                return withMedecin(repo.save(c));
            }
            throw AppException.badRequest("Un créneau similaire existe déjà");
        }
        CreneauDisponible c = new CreneauDisponible();
        c.setMedecinId(medecinId);
        c.setJour(jour);
        c.setHeure(heure);
        c.setActif(actif == null || actif);
        return withMedecin(repo.save(c));
    }

    public record CreneauInput(Integer jour, String heure, Boolean actif) {}

    @Transactional
    public List<Map<String, Object>> createMultiple(Integer medecinId, List<CreneauInput> creneaux) {
        medecins.findById(medecinId).orElseThrow(() -> AppException.notFound("Médecin non trouvé"));
        List<Map<String, Object>> out = new ArrayList<>();
        for (CreneauInput in : creneaux) {
            var existing = repo.findFirstByMedecinIdAndJourAndHeure(medecinId, in.jour(), in.heure());
            if (existing.isEmpty()) {
                CreneauDisponible c = new CreneauDisponible();
                c.setMedecinId(medecinId);
                c.setJour(in.jour());
                c.setHeure(in.heure());
                c.setActif(!Boolean.FALSE.equals(in.actif()));
                out.add(Views.creneauDisponible(repo.save(c)));
            } else if (!Boolean.TRUE.equals(existing.get().getActif())) {
                CreneauDisponible c = existing.get();
                c.setActif(true);
                out.add(Views.creneauDisponible(repo.save(c)));
            }
        }
        return out;
    }

    private CreneauDisponible find(Integer id) {
        return repo.findById(id).orElseThrow(() -> AppException.notFound("Créneau non trouvé"));
    }

    @Transactional
    public Map<String, Object> update(Integer id, Integer jour, String heure, Boolean actif) {
        CreneauDisponible c = find(id);
        if (jour != null) c.setJour(jour);
        if (heure != null) c.setHeure(heure);
        if (actif != null) c.setActif(actif);
        return withMedecin(repo.save(c));
    }

    @Transactional
    public Map<String, Object> toggleActive(Integer id) {
        CreneauDisponible c = find(id);
        c.setActif(!Boolean.TRUE.equals(c.getActif()));
        return withMedecin(repo.save(c));
    }

    /** Suppression logique : le créneau est désactivé, pas effacé. */
    @Transactional
    public void delete(Integer id) {
        CreneauDisponible c = find(id);
        c.setActif(false);
        repo.save(c);
    }
}
