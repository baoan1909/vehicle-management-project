package com.ban.vehicle_management.domain.notification.notification.model;

import com.ban.vehicle_management.shared.enumeration.notification.NotificationType;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public record NotificationUnreadSummary(long unreadCount, Map<NotificationType, Long> unreadCountByType) {

    public static NotificationUnreadSummary from(List<NotificationUnreadTypeCount> counts) {
        Map<NotificationType, Long> byType = counts.stream().collect(Collectors.toMap(
                NotificationUnreadTypeCount::notificationType,
                NotificationUnreadTypeCount::unreadCount,
                Long::sum
        ));
        return new NotificationUnreadSummary(byType.values().stream().mapToLong(Long::longValue).sum(),
                Map.copyOf(byType));
    }
}
