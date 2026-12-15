package com.fluxora.repository;

import com.fluxora.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Page<Notification> findByUserIdOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);

    Page<Notification> findByUserIdAndReadAtIsNullOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);

    Page<Notification> findByUserIdAndReadAtIsNotNullOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);

    Optional<Notification> findByIdAndUserId(Long id, Long userId);

    long countByUserIdAndReadAtIsNull(Long userId);

    boolean existsByReminderIdAndUserId(Long reminderId, Long userId);

    @Modifying
    @Query("""
            UPDATE Notification notification
            SET notification.readAt = :readAt
            WHERE notification.user.id = :userId
                AND notification.readAt IS NULL
            """)
    int markAllAsRead(
            @Param("userId") Long userId,
            @Param("readAt")Instant readAt
        );

    @Modifying
    @Query("""
            DELETE FROM Notification notification
            WHERE notification.id = :notificationId
                AND notification.user.id = :userId
            """)
    int deleteByIdAndUserId(
            @Param("notificationId") Long notificationId,
            @Param("userId") Long userId
    );

    @Modifying
    @Query("""
            DELETE FROM Notification notification
            WHERE notification.user.id = :userId
            """)
    int deleteAllByUserId(@Param("userId") Long userId);
}
