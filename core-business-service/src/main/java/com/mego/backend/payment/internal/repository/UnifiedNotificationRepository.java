package com.mego.backend.payment.internal.repository;

import com.mego.backend.payment.internal.domain.NotificationRole;
import com.mego.backend.payment.internal.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UnifiedNotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByRoleAndTargetIdOrderByCreatedAtDesc(NotificationRole role, Long targetId);

    List<Notification> findByRoleAndTargetIdAndReadFalseOrderByCreatedAtDesc(NotificationRole role, Long targetId);

    long countByRoleAndTargetIdAndReadFalse(NotificationRole role, Long targetId);

    @Modifying
    @Query("UPDATE Notification n SET n.read = true WHERE n.role = :role AND n.targetId = :targetId AND n.read = false")
    int markAllRead(@Param("role") NotificationRole role, @Param("targetId") Long targetId);
}
