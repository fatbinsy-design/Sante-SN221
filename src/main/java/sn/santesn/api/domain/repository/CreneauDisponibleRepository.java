package sn.santesn.api.domain.repository;

import sn.santesn.api.domain.entity.CreneauDisponible;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CreneauDisponibleRepository extends JpaRepository<CreneauDisponible, Integer>, JpaSpecificationExecutor<CreneauDisponible> {

    List<CreneauDisponible> findByMedecinIdAndJourAndActifTrueOrderByHeureAsc(Integer medecinId, Integer jour);

    List<CreneauDisponible> findByActifTrueOrderByJourAscHeureAsc();

    List<CreneauDisponible> findByMedecinIdOrderByJourAscHeureAsc(Integer medecinId);

    List<CreneauDisponible> findByMedecinIdAndActifTrueOrderByJourAscHeureAsc(Integer medecinId);

    Optional<CreneauDisponible> findFirstByMedecinIdAndJourAndHeure(Integer medecinId, Integer jour, String heure);

    @Query("select count(distinct c.medecinId) from CreneauDisponible c where c.actif = true") long countDistinctMedecinsActifs();
}
