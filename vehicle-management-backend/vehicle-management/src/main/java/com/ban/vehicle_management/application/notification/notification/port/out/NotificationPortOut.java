package com.ban.vehicle_management.application.notification.notification.port.out;

import com.ban.vehicle_management.domain.notification.notification.model.Notification;
import com.ban.vehicle_management.domain.notification.notification.model.NotificationUnreadTypeCount;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationType;
import com.ban.vehicle_management.shared.enumeration.iam.AccountStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.ban.vehicle_management.shared.enumeration.notification.NotificationGroup;

public interface NotificationPortOut {
    List<Notification> findByAccountId(UUID accountId, boolean unreadOnly, Instant beforeCreatedAt, int limit,
            NotificationGroup group);

    Notification save(Notification notification);

    List<Notification> saveAll(List<Notification> notifications);

    Optional<Notification> findByIdAndAccountId(UUID notificationId, UUID accountId);

    List<Notification> findByAccountId(UUID accountId, boolean unreadOnly, Instant beforeCreatedAt, int limit);

    List<UUID> findExistingBroadcastIdsForAccount(UUID accountId, List<UUID> broadcastIds);

    List<NotificationUnreadTypeCount> countUnreadByAccountId(UUID accountId);

    boolean isTypeVisibleToAccount(UUID accountId, NotificationType notificationType);

    int markAllReadByAccountId(UUID accountId, Instant readAt);

    List<Notification> findPendingRealtimeNotifications(UUID accountId, Instant createdAtFrom);

    int markRealtimeDelivered(UUID notificationId, Instant deliveredAt);

    int markRealtimeDelivered(List<UUID> notificationIds, Instant deliveredAt);

    Optional<AccountStatus> findAccountStatusById(UUID accountId);

    List<UUID> findActiveAccountIdsForBroadcast(
            boolean allActiveAccounts,
            List<String> roleCodes,
            List<UUID> accountIds
    );
}
