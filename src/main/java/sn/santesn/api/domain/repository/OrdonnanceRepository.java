package sn.santesn.api.domain.repository;

import sn.santesn.api.domain.entity.Ordonnance;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface OrdonnanceRepository extends JpaRepository<Ordonnance, Integer>, JpaSpecificationExecutor<Ordonnance> {

    Optional<Ordonnance> findByConsultationId(Integer consultationId);

    Optional<Ordonnance> findFirstByConsultationIdAndIsArchivedFalse(Integer consultationId);

    long countByPatientIdAndIsArchivedFalse(Integer patientId);
}
