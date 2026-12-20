package com.ban.vehicle_management.application.notification.notification.port.in;

import com.ban.vehicle_management.application.notification.notification.model.SendNotificationCommand;
import com.ban.vehicle_management.application.notification.notification.model.BroadcastNotificationCommand;
import com.ban.vehicle_management.domain.notification.notification.model.Notification;
import com.ban.vehicle_management.domain.notification.notification.model.NotificationUnreadSummary;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationGroup;

public interface NotificationPortIn {

    Notification sendWebNotification(SendNotificationCommand command);

    List<Notification> sendBroadcastWebNotification(BroadcastNotificationCommand command);

    List<Notification> getMyNotifications(boolean unreadOnly, int limit, Instant beforeCreatedAt);
    List<Notification> getMyNotifications(boolean unreadOnly, int limit, Instant beforeCreatedAt, NotificationGroup group);

    NotificationUnreadSummary countMyUnread();

    Notification markMyNotificationAsRead(UUID notificationId);

    void markAllMyNotificationsAsRead();
}
