package sn.santesn.api.domain.repository;

import sn.santesn.api.domain.entity.Medecin;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface MedecinRepository extends JpaRepository<Medecin, Integer>, JpaSpecificationExecutor<Medecin> {

    /** Sérialise les réservations concurrentes d'un même médecin pendant la transaction. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Medecin m where m.id = :id and m.isArchived = false")
    Optional<Medecin> findActiveByIdForUpdate(@Param("id") Integer id);

    Optional<Medecin> findByUserId(Integer userId);

    Optional<Medecin> findByIdAndIsArchivedFalse(Integer id);


    @Query("select m from Medecin m, User u where u.id = m.userId and m.isArchived = false and u.isArchived = false and m.id = :id") Optional<Medecin> findActiveById(@Param("id") Integer id);

    @Query("select m from Medecin m, User u where u.id = m.userId and m.isArchived = false and u.isArchived = false and m.userId = :userId") Optional<Medecin> findActiveByUserId(@Param("userId") Integer userId);

    @Query("select m from Medecin m, User u where u.id = m.userId and m.isArchived = false and u.isArchived = false and m.specialite = :specialite") List<Medecin> findActiveBySpecialite(@Param("specialite") String specialite);

    @Query("select m from Medecin m, User u where u.id = m.userId and m.isArchived = false and u.isArchived = false order by m.specialite asc, m.prenom asc, m.nom asc") List<Medecin> findAllActiveOrdered();

    @Query("select distinct m.specialite from Medecin m, User u where u.id = m.userId and m.isArchived = false and u.isArchived = false") List<String> findActiveSpecialites();

    List<Medecin> findByIsArchivedTrueOrderByArchivedAtDesc();

    Optional<Medecin> findFirstByTelephoneAndIsArchivedFalse(String telephone);

    Optional<Medecin> findByIdAndIsArchivedTrue(Integer id);

    long countByIsArchivedFalse();

    @Query("select m from Medecin m, User u where u.id = m.userId and m.isArchived = false and u.isArchived = false") List<Medecin> findAllActive();
}
