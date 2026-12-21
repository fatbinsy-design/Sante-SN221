package sn.santesn.api.domain.repository;

import sn.santesn.api.domain.entity.RendezVous;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface RendezVousRepository extends JpaRepository<RendezVous, Integer>, JpaSpecificationExecutor<RendezVous> {

    @Query("select r from RendezVous r where r.medecinId = :medecinId and r.date >= :start and r.date <= :end and r.statut <> sn.santesn.api.domain.enums.StatutRendezVous.annule order by r.heure asc") List<RendezVous> findActiveOnDay(@Param("medecinId") Integer medecinId, @Param("start") java.time.Instant start, @Param("end") java.time.Instant end);

    List<RendezVous> findByPatientIdOrderByDateDescHeureDesc(Integer patientId);

    List<RendezVous> findByMedecinIdOrderByDateAscHeureAsc(Integer medecinId);

    List<RendezVous> findByPatientIdOrderByDateDesc(Integer patientId);

    long countByPatientId(Integer patientId);

    long countByPatientIdAndDateGreaterThanEqualAndStatutIn(Integer patientId, java.time.Instant date, java.util.Collection<sn.santesn.api.domain.enums.StatutRendezVous> statuts);

    List<RendezVous> findByMedecinIdOrderByDateDesc(Integer medecinId);

    List<RendezVous> findByMedecinIdAndStatutOrderByCreatedAtDesc(Integer medecinId, sn.santesn.api.domain.enums.StatutRendezVous statut);

    long countByMedecinId(Integer medecinId);

    long countByMedecinIdAndStatut(Integer medecinId, sn.santesn.api.domain.enums.StatutRendezVous statut);

    long countByMedecinIdAndDateGreaterThanEqualAndDateLessThan(Integer medecinId, java.time.Instant start, java.time.Instant end);

    long countByDateGreaterThanEqual(java.time.Instant date);

    long countByDateGreaterThanEqualAndDateLessThan(java.time.Instant start, java.time.Instant end);

    long countByStatut(sn.santesn.api.domain.enums.StatutRendezVous statut);

    @Query("select count(distinct r.patientId) from RendezVous r where r.date >= :start") long countDistinctPatientsSince(@Param("start") java.time.Instant start);

    @Query("select r.date from RendezVous r where r.date >= :start") List<java.time.Instant> findDatesSince(@Param("start") java.time.Instant start);

    @Query("select r.statut, count(r) from RendezVous r group by r.statut") List<Object[]> countByStatutGrouped();
}
