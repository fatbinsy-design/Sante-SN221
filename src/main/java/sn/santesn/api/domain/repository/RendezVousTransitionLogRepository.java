package sn.santesn.api.domain.repository;

import sn.santesn.api.domain.entity.RendezVousTransitionLog;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface RendezVousTransitionLogRepository extends JpaRepository<RendezVousTransitionLog, Integer>, JpaSpecificationExecutor<RendezVousTransitionLog> {
}
