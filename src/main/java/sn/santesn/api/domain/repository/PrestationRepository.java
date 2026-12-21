package sn.santesn.api.domain.repository;

import sn.santesn.api.domain.entity.Prestation;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PrestationRepository extends JpaRepository<Prestation, Integer>, JpaSpecificationExecutor<Prestation> {

    List<Prestation> findByConsultationIdAndIsArchivedFalse(Integer consultationId);

    List<Prestation> findByConsultationId(Integer consultationId);

    List<Prestation> findByIsArchivedFalseOrderByCreatedAtDesc();

    Optional<Prestation> findByIdAndIsArchivedFalse(Integer id);

    List<Prestation> findByPatientIdAndIsArchivedFalseOrderByCreatedAtDesc(Integer patientId);
}
