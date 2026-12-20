package com.ban.vehicle_management.entrypoint.dto.notification.notification.request;

import java.time.Instant;
import com.ban.vehicle_management.shared.enumeration.notification.NotificationGroup;

public record NotificationFilterRequest(
        Boolean unreadOnly,
        Integer limit,
        Instant beforeCreatedAt,
        NotificationGroup group
) {
}
