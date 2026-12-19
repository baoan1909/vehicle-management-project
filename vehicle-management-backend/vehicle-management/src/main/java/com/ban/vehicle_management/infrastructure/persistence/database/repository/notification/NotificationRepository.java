package com.ban.vehicle_management.infrastructure.persistence.database.repository.notification;

import com.ban.vehicle_management.infrastructure.persistence.database.entity.notification.NotificationEntity;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationChannel;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationStatus;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationType;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<NotificationEntity, UUID> {

    @Query("""
            select notification from NotificationEntity notification
            where notification.accountId = :accountId
              and notification.channel = :channel
              and notification.notificationType in :visibleTypes
              and notification.createdAt < :beforeCreatedAt
              and notification.status <> :failedStatus
              and (:unreadOnly = false or (notification.readAt is null and notification.status <> :readStatus))
            order by notification.createdAt desc, notification.notificationId desc
            """)
    List<NotificationEntity> findVisibleByAccountId(
            @Param("accountId") UUID accountId,
            @Param("channel") NotificationChannel channel,
            @Param("visibleTypes") Set<NotificationType> visibleTypes,
            @Param("beforeCreatedAt") Instant beforeCreatedAt,
            @Param("unreadOnly") boolean unreadOnly,
            @Param("failedStatus") NotificationStatus failedStatus,
            @Param("readStatus") NotificationStatus readStatus,
            Pageable pageable
    );

    interface UnreadTypeCount {
        NotificationType getNotificationType();
        long getUnreadCount();
    }

    @Query("""
            select notification.notificationType as notificationType, count(notification) as unreadCount
            from NotificationEntity notification
            where notification.accountId = :accountId
              and notification.channel = :channel
              and notification.notificationType in :visibleTypes
              and notification.readAt is null
              and notification.status not in (:failedStatus, :readStatus)
            group by notification.notificationType
            """)
    List<UnreadTypeCount> countVisibleUnreadByAccountId(
            @Param("accountId") UUID accountId,
            @Param("channel") NotificationChannel channel,
            @Param("visibleTypes") Set<NotificationType> visibleTypes,
            @Param("failedStatus") NotificationStatus failedStatus,
            @Param("readStatus") NotificationStatus readStatus
    );

    @Query("""
            select notification.broadcastId
            from NotificationEntity notification
            where notification.accountId = :accountId
              and notification.broadcastId in :broadcastIds
            """)
    List<UUID> findBroadcastIdsByAccountIdAndBroadcastIdIn(
            @Param("accountId") UUID accountId,
            @Param("broadcastIds") List<UUID> broadcastIds
    );

    List<NotificationEntity>
    findByAccountIdAndChannelAndNotificationTypeInAndStatusAndReadAtIsNullAndRealtimeDeliveredAtIsNullAndCreatedAtGreaterThanEqualOrderByCreatedAtAsc(
            UUID accountId,
            NotificationChannel channel,
            Set<NotificationType> visibleTypes,
            NotificationStatus status,
            Instant createdAt
    );

    @Modifying
    @Query("""
            update NotificationEntity notification
            set notification.status = :readStatus,
                notification.readAt = :readAt
            where notification.accountId = :accountId
              and notification.channel = :channel
              and notification.notificationType in :visibleTypes
              and notification.readAt is null
              and notification.status not in (:failedStatus, :readStatus)
            """)
    int markAllReadByAccountId(
            @Param("accountId") UUID accountId,
            @Param("channel") NotificationChannel channel,
            @Param("visibleTypes") Set<NotificationType> visibleTypes,
            @Param("readStatus") NotificationStatus readStatus,
            @Param("failedStatus") NotificationStatus failedStatus,
            @Param("readAt") Instant readAt
    );

    @Modifying
    @Query("""
            update NotificationEntity notification
            set notification.realtimeDeliveredAt = :deliveredAt
            where notification.notificationId = :notificationId
              and notification.realtimeDeliveredAt is null
            """)
    int markRealtimeDeliveredById(
            @Param("notificationId") UUID notificationId,
            @Param("deliveredAt") Instant deliveredAt
    );

    @Modifying
    @Query("""
            update NotificationEntity notification
            set notification.realtimeDeliveredAt = :deliveredAt
            where notification.notificationId in :notificationIds
              and notification.realtimeDeliveredAt is null
            """)
    int markRealtimeDeliveredByIdIn(
            @Param("notificationIds") List<UUID> notificationIds,
            @Param("deliveredAt") Instant deliveredAt
    );
}


