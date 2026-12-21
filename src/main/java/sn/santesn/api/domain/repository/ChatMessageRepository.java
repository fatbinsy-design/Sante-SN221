package sn.santesn.api.domain.repository;

import sn.santesn.api.domain.entity.ChatMessage;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Integer>, JpaSpecificationExecutor<ChatMessage> {

    Optional<ChatMessage> findFirstByThreadIdOrderByCreatedAtDesc(Integer threadId);

    @Query("select count(m) from ChatMessage m where m.threadId = :threadId and m.senderUserId <> :userId and m.readAt is null") long countUnread(@Param("threadId") Integer threadId, @Param("userId") Integer userId);

    List<ChatMessage> findByThreadIdOrderByIdDesc(Integer threadId, org.springframework.data.domain.Pageable pageable);

    List<ChatMessage> findByThreadIdAndIdLessThanOrderByIdDesc(Integer threadId, Integer beforeId, org.springframework.data.domain.Pageable pageable);

    @Modifying @Query("update ChatMessage m set m.readAt = :now where m.threadId = :threadId and m.senderUserId <> :userId and m.readAt is null") int markRead(@Param("threadId") Integer threadId, @Param("userId") Integer userId, @Param("now") java.time.Instant now);
}
