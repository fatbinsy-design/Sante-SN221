package sn.santesn.api.domain.repository;

import sn.santesn.api.domain.entity.Patient;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PatientRepository extends JpaRepository<Patient, Integer>, JpaSpecificationExecutor<Patient> {

    Optional<Patient> findByUserId(Integer userId);

    Optional<Patient> findFirstByUserId(Integer userId);

    Optional<Patient> findByIdAndIsArchivedFalse(Integer id);

    Optional<Patient> findByTelephone(String telephone);

    Optional<Patient> findFirstByUserIdAndIsArchivedFalse(Integer userId);

    @Query("select p from Patient p, User u where u.id = p.userId and p.isArchived = false and u.isArchived = false and p.userId = :userId") Optional<Patient> findActiveByUserId(@Param("userId") Integer userId);

    @Query("select count(p) > 0 from Patient p where p.telephone = :tel and p.isArchived = false and p.id <> :id") boolean telephoneTakenByOther(@Param("tel") String tel, @Param("id") Integer id);

    @Query("select distinct p from Patient p where p.isArchived = false and exists (select r.id from RendezVous r where r.patientId = p.id and r.medecinId = :medecinId)") List<Patient> findActiveWithRdvForMedecin(@Param("medecinId") Integer medecinId);

    List<Patient> findByIsArchivedTrueOrderByArchivedAtDesc();

    Optional<Patient> findFirstByTelephoneAndIsArchivedFalse(String telephone);

    Optional<Patient> findByIdAndIsArchivedTrue(Integer id);

    long countByIsArchivedFalse();

    @Query("select p from Patient p, User u where u.id = p.userId and p.isArchived = false and u.isArchived = false") List<Patient> findAllActive();
}
