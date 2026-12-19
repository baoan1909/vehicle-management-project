package com.ban.vehicle_management.shared.enumeration.notification;

public enum NotificationGroup {
    SERVICE, OPERATIONS, ACCOUNT;

    public boolean includes(NotificationType type) {
        String name = type.name();
        if (name.startsWith("SUPPORT_TICKET") || name.startsWith("SHIFT") || name.startsWith("DEVICE")
                || name.startsWith("LANE_") || type == NotificationType.PARKING_LOT_MAINTENANCE) {
            return this == OPERATIONS;
        }
        if (name.startsWith("ACCOUNT") || name.contains("ONBOARDING") || name.contains("EMPLOYEE")
                || name.contains("SYSTEM_ADMIN")) {
            return this == ACCOUNT;
        }
        return this == SERVICE;
    }
}
