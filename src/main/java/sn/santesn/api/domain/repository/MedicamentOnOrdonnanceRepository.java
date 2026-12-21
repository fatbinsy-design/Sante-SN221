package sn.santesn.api.domain.repository;

import sn.santesn.api.domain.entity.MedicamentOnOrdonnance;
import sn.santesn.api.domain.entity.MedicamentOnOrdonnanceId;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface MedicamentOnOrdonnanceRepository extends JpaRepository<MedicamentOnOrdonnance, MedicamentOnOrdonnanceId>, JpaSpecificationExecutor<MedicamentOnOrdonnance> {

    List<MedicamentOnOrdonnance> findByOrdonnanceId(Integer ordonnanceId);

    void deleteByOrdonnanceId(Integer ordonnanceId);
}
