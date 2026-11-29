package com.example.aalmari.repository;

import com.example.aalmari.model.Notification;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {
    Optional<Notification> findByDedupKey(String dedupKey);

    @Query("select n from Notification n where n.recipientId=:recipientId and n.recipientRole=:role "
         + "and (:category is null or n.category=:category) "
         + "and (:unread=false or (n.read=false and (n.createdAt>:lastSeen))) "
         + "and (:cursorTime is null or n.createdAt<:cursorTime or (n.createdAt=:cursorTime and n.id<:cursorId)) "
         + "and (:clearedAt is null or n.createdAt>:clearedAt) "
         + "order by n.createdAt desc, n.id desc")
    List<Notification> findCursorFeed(@Param("recipientId") Long recipientId,
                                      @Param("role") String role,
                                      @Param("category") String category,
                                      @Param("unread") boolean unread,
                                      @Param("lastSeen") LocalDateTime lastSeen,
                                      @Param("cursorTime") LocalDateTime cursorTime,
                                      @Param("cursorId") Long cursorId,
                                      @Param("clearedAt") LocalDateTime clearedAt,
                                      org.springframework.data.domain.Pageable pageable);

    @Query("select count(n) from Notification n where n.recipientId=:recipientId and n.recipientRole=:role "
         + "and n.read=false and (:lastSeen is null or n.createdAt>:lastSeen) "
         + "and (:clearedAt is null or n.createdAt>:clearedAt)")
    long countUnreadFeed(@Param("recipientId") Long recipientId, @Param("role") String role,
                         @Param("lastSeen") LocalDateTime lastSeen, @Param("clearedAt") LocalDateTime clearedAt);

    Optional<Notification> findByIdAndRecipientIdAndRecipientRole(Long id, Long recipientId, String role);

    Optional<Notification> findFirstByRecipientIdAndRecipientRoleAndGroupKeyAndCreatedAtAfterOrderByCreatedAtDesc(
            Long recipientId, String role, String groupKey, LocalDateTime after);

    @Modifying @Transactional
    @Query("update Notification n set n.read=true, n.readAt=:now where n.id=:id")
    int markOneRead(@Param("id") Long id, @Param("now") LocalDateTime now);
}