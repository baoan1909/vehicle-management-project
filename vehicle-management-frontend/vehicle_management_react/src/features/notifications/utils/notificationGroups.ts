import type { NotificationType } from "../api/notificationApi";

export type NotificationGroupKey = "service" | "operations" | "account";

export function getNotificationGroupKey(type: NotificationType): NotificationGroupKey {
  if (type.startsWith("SUPPORT_TICKET") || type.startsWith("SHIFT") || type.startsWith("DEVICE")
      || type.startsWith("LANE_") || type === "PARKING_LOT_MAINTENANCE") return "operations";
  if (type.startsWith("ACCOUNT") || type.includes("ONBOARDING") || type.includes("EMPLOYEE")
      || type.includes("SYSTEM_ADMIN")) return "account";
  return "service";
}

export function getGroupUnreadCounts(counts: Partial<Record<NotificationType, number>>) {
  const groups: Record<NotificationGroupKey, number> = { service: 0, operations: 0, account: 0 };
  for (const [type, count] of Object.entries(counts)) {
    groups[getNotificationGroupKey(type as NotificationType)] += count ?? 0;
  }
  return groups;
}
