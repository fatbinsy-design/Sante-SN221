package sn.santesn.api.domain.repository;

import sn.santesn.api.domain.entity.Consultation;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ConsultationRepository extends JpaRepository<Consultation, Integer>, JpaSpecificationExecutor<Consultation> {

    Optional<Consultation> findByRendezVousId(Integer rendezVousId);

    long countByMedecinIdAndIsArchivedFalse(Integer medecinId);

    Optional<Consultation> findByIdAndIsArchivedFalse(Integer id);

    List<Consultation> findByIsArchivedFalseOrderByCreatedAtDesc();

    List<Consultation> findByPatientIdAndIsArchivedFalseOrderByDateDesc(Integer patientId);

    List<Consultation> findByMedecinIdAndIsArchivedFalseOrderByDateDesc(Integer medecinId);

    long countByPatientIdAndIsArchivedFalse(Integer patientId);

    long countByPatientIdAndIsArchivedFalseAndDateGreaterThanEqual(Integer patientId, java.time.Instant date);

    long countByDateGreaterThanEqual(java.time.Instant date);

    @Query("select c.date from Consultation c where c.date >= :start") List<java.time.Instant> findDatesSince(@Param("start") java.time.Instant start);
}
