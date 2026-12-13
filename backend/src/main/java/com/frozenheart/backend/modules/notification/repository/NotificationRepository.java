package com.frozenheart.backend.modules.notification.repository;

import com.frozenheart.backend.core.entity.notification.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {
    Optional<Notification> findByIdAndReceiver_Id(Long id, Long receiverId);

    @Query("select n from Notification n left join fetch n.actor where n.receiver.id = :receiverId and n.id in :ids")
    List<Notification> findPage(@Param("receiverId") Long receiverId, @Param("ids") List<Long> ids);

  @Modifying
  @Query("""
      UPDATE Notification n
      SET n.readAt = :now
      WHERE n.receiver.id = :receiverId
        AND n.readAt IS NULL
      """)
  void markAllAsRead(
      @Param("receiverId") Long receiverId,
      @Param("now") Instant now);
}
