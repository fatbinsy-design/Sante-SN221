package sn.santesn.api.domain.repository;

import sn.santesn.api.domain.entity.Paiement;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PaiementRepository extends JpaRepository<Paiement, Integer>, JpaSpecificationExecutor<Paiement> {

    Optional<Paiement> findByRendezVousId(Integer rendezVousId);

    Optional<Paiement> findByIdAndIsArchivedFalse(Integer id);

    Optional<Paiement> findFirstByRendezVousIdAndIsArchivedFalse(Integer rendezVousId);

    List<Paiement> findByIsArchivedFalseOrderByCreatedAtDesc();

    @Query("select p from Paiement p, RendezVous r where r.id = p.rendezVousId and p.isArchived = false and r.medecinId = :medecinId order by p.createdAt desc") List<Paiement> findActiveByMedecin(@Param("medecinId") Integer medecinId);

    List<Paiement> findByPatientIdAndIsArchivedFalseOrderByCreatedAtDesc(Integer patientId);

    @Query("select p from Paiement p, RendezVous r where r.id = p.rendezVousId and p.isArchived = false and p.patientId = :patientId and r.medecinId = :medecinId order by p.createdAt desc") List<Paiement> findActiveByPatientAndMedecin(@Param("patientId") Integer patientId, @Param("medecinId") Integer medecinId);

    @Query("select p from Paiement p where p.isArchived = false and (p.transactionId = :a or p.transactionId = :b)") List<Paiement> findActiveByTransaction(@Param("a") String a, @Param("b") String b);
}
