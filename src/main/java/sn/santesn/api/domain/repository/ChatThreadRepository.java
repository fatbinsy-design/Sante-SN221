package sn.santesn.api.domain.repository;

import sn.santesn.api.domain.entity.ChatThread;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ChatThreadRepository extends JpaRepository<ChatThread, Integer>, JpaSpecificationExecutor<ChatThread> {

    @Query("select t from ChatThread t where t.id = :id and (t.participantAUserId = :userId or t.participantBUserId = :userId)") Optional<ChatThread> findAccessible(@Param("id") Integer id, @Param("userId") Integer userId);

    @Query("select t from ChatThread t where t.participantAUserId = :userId or t.participantBUserId = :userId order by t.lastMessageAt desc") List<ChatThread> findForUser(@Param("userId") Integer userId);

    Optional<ChatThread> findByParticipantAUserIdAndParticipantBUserId(Integer a, Integer b);
}
