package sn.santesn.api.domain.repository;

import sn.santesn.api.domain.entity.Secretaire;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface SecretaireRepository extends JpaRepository<Secretaire, Integer>, JpaSpecificationExecutor<Secretaire> {

    Optional<Secretaire> findByUserId(Integer userId);

    Optional<Secretaire> findByIdAndIsArchivedFalse(Integer id);

    List<Secretaire> findByMedecinId(Integer medecinId);

    Optional<Secretaire> findFirstByUserIdAndIsArchivedFalse(Integer userId);

    List<Secretaire> findByIsArchivedTrueOrderByArchivedAtDesc();

    Optional<Secretaire> findFirstByTelephoneAndIsArchivedFalse(String telephone);

    Optional<Secretaire> findByIdAndIsArchivedTrue(Integer id);

    long countByIsArchivedFalse();

    @Query("select s from Secretaire s, User u where u.id = s.userId and s.isArchived = false and u.isArchived = false") List<Secretaire> findAllActive();
}
