package com.ban.vehicle_management.entrypoint.dto.notification.notification.response;

import lombok.AllArgsConstructor;
import lombok.Getter;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationType;
import java.util.Map;

@Getter
@AllArgsConstructor
public class NotificationUnreadCountResponse {

    private long unreadCount;

    private Map<NotificationType, Long> unreadCountByType;
}
