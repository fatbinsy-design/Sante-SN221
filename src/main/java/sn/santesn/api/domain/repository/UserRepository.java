package sn.santesn.api.domain.repository;

import sn.santesn.api.domain.entity.User;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface UserRepository extends JpaRepository<User, Integer>, JpaSpecificationExecutor<User> {

    @Query("select u from User u where lower(u.email) = lower(:email) and u.isArchived = false") List<User> findActiveByEmailList(@Param("email") String email);

    Optional<User> findByIdAndIsArchivedFalse(Integer id);

    Optional<User> findFirstByRememberTokenStartingWithAndIsArchivedFalse(String prefix);

    @Query("select u from User u where u.email = :email and u.isArchived = false and u.id <> :id") List<User> findOtherActiveByEmail(@Param("email") String email, @Param("id") Integer id);

    Optional<User> findByEmail(String email);

    default Optional<User> findActiveByEmail(String email) {
        return findActiveByEmailList(email).stream().findFirst();
    }

    @Query("select u from User u where u.id <> :id and u.isArchived = false order by u.role asc, u.name asc") List<User> findContacts(@Param("id") Integer id);
}
