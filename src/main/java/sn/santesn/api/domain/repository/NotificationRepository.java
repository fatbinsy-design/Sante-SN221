package sn.santesn.api.domain.repository;

import sn.santesn.api.domain.entity.Notification;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface NotificationRepository extends JpaRepository<Notification, Integer>, JpaSpecificationExecutor<Notification> {

    List<Notification> findByUserIdAndIsArchivedFalseOrderByCreatedAtDesc(Integer userId);

    List<Notification> findByUserIdAndLuFalseAndIsArchivedFalseOrderByCreatedAtDesc(Integer userId);

    long countByUserIdAndLuFalseAndIsArchivedFalse(Integer userId);

    Optional<Notification> findByIdAndUserIdAndIsArchivedFalse(Integer id, Integer userId);

    @Modifying @Query("update Notification n set n.lu = true where n.userId = :userId and n.lu = false and n.isArchived = false") int markAllRead(@Param("userId") Integer userId);
}
