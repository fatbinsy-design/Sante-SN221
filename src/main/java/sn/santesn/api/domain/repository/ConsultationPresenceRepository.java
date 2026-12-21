package sn.santesn.api.domain.repository;

import sn.santesn.api.domain.entity.ConsultationPresence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ConsultationPresenceRepository extends JpaRepository<ConsultationPresence, Integer>, JpaSpecificationExecutor<ConsultationPresence> {

    Optional<ConsultationPresence> findByConsultationIdAndRole(Integer consultationId, sn.santesn.api.domain.enums.Role role);
}
