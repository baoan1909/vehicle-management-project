package com.ban.vehicle_management.domain.notification.notification.model;

import com.ban.vehicle_management.shared.enumeration.notification.NotificationType;

public record NotificationUnreadTypeCount(NotificationType notificationType, long unreadCount) {
}
