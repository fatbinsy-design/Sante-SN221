package sn.santesn.api.domain.repository;

import sn.santesn.api.domain.entity.PatientTriageEvaluation;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PatientTriageEvaluationRepository extends JpaRepository<PatientTriageEvaluation, Integer>, JpaSpecificationExecutor<PatientTriageEvaluation> {

    Optional<PatientTriageEvaluation> findByIdAndPatientId(Integer id, Integer patientId);

    long countByPatientId(Integer patientId);

    List<PatientTriageEvaluation> findByPatientIdOrderByCreatedAtDesc(Integer patientId, org.springframework.data.domain.Pageable pageable);
}
