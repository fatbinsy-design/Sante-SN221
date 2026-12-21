package sn.santesn.api.domain.repository;

import sn.santesn.api.domain.entity.Medicament;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface MedicamentRepository extends JpaRepository<Medicament, Integer>, JpaSpecificationExecutor<Medicament> {
}
