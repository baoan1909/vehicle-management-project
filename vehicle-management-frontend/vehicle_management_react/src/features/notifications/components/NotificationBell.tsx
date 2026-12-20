import { useEffect, useMemo, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { canAccessAdminRoute, canAccessCustomerRoute, getProfileRoute } from "@/app/routePermissions";
import { useAuth } from "@/core/auth/useAuth";
import { getApplicationTimeZone } from "@/shared/time/applicationTime";
import {
  getMyNotifications,
  type NotificationType,
  type NotificationUserResponse,
} from "@/features/notifications/api/notificationApi";
import { useAccountStateSync } from "@/features/notifications/context/useAccountStateSync";
import {
  getNotificationGroupKey as getGroupKey,
  getGroupUnreadCounts,
  type NotificationGroupKey,
} from "@/features/notifications/utils/notificationGroups";
import { cn } from "@/lib/cn";
import type { CurrentUser } from "@/shared/types/common";

type NotificationBellProps = {
  variant?: "admin" | "customer";
};

const notificationGroups: Array<{
  description: string;
  icon: string;
  key: NotificationGroupKey;
  title: string;
  tone: string;
}> = [
  {
    description: "Hệ thống, vé, thanh toán, bảng giá",
    icon: "fas fa-bullhorn",
    key: "service",
    title: "Hệ thống & dịch vụ",
    tone: "tw-bg-brand-50 tw-text-vm-primary",
  },
  {
    description: "Ticket, ca trực, thiết bị, bãi xe",
    icon: "fas fa-parking",
    key: "operations",
    title: "Vận hành bãi xe",
    tone: "tw-bg-amber-50 tw-text-amber-700",
  },
  {
    description: "Tài khoản, hồ sơ, phê duyệt",
    icon: "fas fa-user-shield",
    key: "account",
    title: "Tài khoản & phê duyệt",
    tone: "tw-bg-emerald-50 tw-text-emerald-700",
  },
];

const typeMeta: Record<NotificationType, { icon: string; tone: string }> = {
  SYSTEM_NOTICE: { icon: "fas fa-bullhorn", tone: "tw-bg-brand-50 tw-text-vm-primary" },
  SUBSCRIPTION_REQUESTED: { icon: "far fa-calendar-plus", tone: "tw-bg-amber-50 tw-text-amber-700" },
  SUBSCRIPTION_APPROVED: { icon: "far fa-calendar-check", tone: "tw-bg-emerald-50 tw-text-emerald-700" },
  SUBSCRIPTION_REJECTED: { icon: "far fa-calendar-times", tone: "tw-bg-red-50 tw-text-red-600" },
  SUBSCRIPTION_EXPIRING_SOON: { icon: "far fa-clock", tone: "tw-bg-amber-50 tw-text-amber-700" },
  SUBSCRIPTION_EXPIRED: { icon: "fas fa-calendar-times", tone: "tw-bg-red-50 tw-text-red-600" },
  SUBSCRIPTION_CANCELLED: { icon: "fas fa-ban", tone: "tw-bg-red-50 tw-text-red-600" },
  SUBSCRIPTION_PAYMENT_COMPLETED: { icon: "fas fa-receipt", tone: "tw-bg-emerald-50 tw-text-emerald-700" },
  INVOICE_CREATED: { icon: "far fa-file-invoice", tone: "tw-bg-brand-50 tw-text-vm-primary" },
  PAYMENT_SUCCEEDED: { icon: "fas fa-check-circle", tone: "tw-bg-emerald-50 tw-text-emerald-700" },
  PAYMENT_FAILED: { icon: "fas fa-exclamation-circle", tone: "tw-bg-red-50 tw-text-red-600" },
  SUPPORT_TICKET_CREATED: { icon: "far fa-life-ring", tone: "tw-bg-brand-50 tw-text-vm-primary" },
  SUPPORT_TICKET_ASSIGNED: { icon: "fas fa-user-check", tone: "tw-bg-brand-50 tw-text-vm-primary" },
  SUPPORT_TICKET_IN_PROGRESS: { icon: "fas fa-spinner", tone: "tw-bg-amber-50 tw-text-amber-700" },
  SUPPORT_TICKET_RESPONDED: { icon: "far fa-comment-dots", tone: "tw-bg-emerald-50 tw-text-emerald-700" },
  SUPPORT_TICKET_REOPENED: { icon: "fas fa-redo", tone: "tw-bg-amber-50 tw-text-amber-700" },
  SUPPORT_TICKET_CLOSED: { icon: "far fa-check-circle", tone: "tw-bg-emerald-50 tw-text-emerald-700" },
  SHIFT_ASSIGNED: { icon: "far fa-calendar-alt", tone: "tw-bg-brand-50 tw-text-vm-primary" },
  SHIFT_CHANGED: { icon: "fas fa-exchange-alt", tone: "tw-bg-amber-50 tw-text-amber-700" },
  SHIFT_CANCELLED: { icon: "far fa-calendar-times", tone: "tw-bg-red-50 tw-text-red-600" },
  DEVICE_OFFLINE: { icon: "fas fa-plug", tone: "tw-bg-red-50 tw-text-red-600" },
  DEVICE_MAINTENANCE: { icon: "fas fa-tools", tone: "tw-bg-amber-50 tw-text-amber-700" },
  LANE_ACTIVATED: { icon: "fas fa-road", tone: "tw-bg-emerald-50 tw-text-emerald-700" },
  LANE_MAINTENANCE: { icon: "fas fa-road", tone: "tw-bg-amber-50 tw-text-amber-700" },
  LANE_CLOSED: { icon: "fas fa-road", tone: "tw-bg-red-50 tw-text-red-600" },
  PARKING_LOT_MAINTENANCE: { icon: "fas fa-parking", tone: "tw-bg-amber-50 tw-text-amber-700" },
  PRICE_PLAN_CHANGED: { icon: "fas fa-file-invoice-dollar", tone: "tw-bg-brand-50 tw-text-vm-primary" },
  PRICE_RULE_CHANGED: { icon: "fas fa-tags", tone: "tw-bg-brand-50 tw-text-vm-primary" },
  TICKET_TYPE_CHANGED: { icon: "fas fa-ticket-alt", tone: "tw-bg-brand-50 tw-text-vm-primary" },
  ACCOUNT_REGISTERED: { icon: "far fa-user", tone: "tw-bg-amber-50 tw-text-amber-700" },
  ACCOUNT_PROVISIONED: { icon: "fas fa-user-plus", tone: "tw-bg-emerald-50 tw-text-emerald-700" },
  ACCOUNT_ACCESS_CHANGED: { icon: "fas fa-user-shield", tone: "tw-bg-brand-50 tw-text-vm-primary" },
  ACCOUNT_STATUS_CHANGED: { icon: "fas fa-user-cog", tone: "tw-bg-brand-50 tw-text-vm-primary" },
  ACCOUNT_PROFILE_SUBMITTED: { icon: "fas fa-id-card", tone: "tw-bg-amber-50 tw-text-amber-700" },
  CUSTOMER_ONBOARDING_APPROVED: { icon: "fas fa-user-check", tone: "tw-bg-emerald-50 tw-text-emerald-700" },
  CUSTOMER_ONBOARDING_REJECTED: { icon: "fas fa-user-times", tone: "tw-bg-red-50 tw-text-red-600" },
  CUSTOMER_ONBOARDING_RESUBMITTED: { icon: "fas fa-user-clock", tone: "tw-bg-amber-50 tw-text-amber-700" },
  INTERNAL_EMPLOYEE_APPROVED: { icon: "fas fa-user-tie", tone: "tw-bg-emerald-50 tw-text-emerald-700" },
  INTERNAL_EMPLOYEE_REJECTED: { icon: "fas fa-user-times", tone: "tw-bg-red-50 tw-text-red-600" },
  INTERNAL_EMPLOYEE_RESUBMITTED: { icon: "fas fa-user-clock", tone: "tw-bg-amber-50 tw-text-amber-700" },
  SYSTEM_ADMIN_APPROVED: { icon: "fas fa-user-shield", tone: "tw-bg-emerald-50 tw-text-emerald-700" },
  SYSTEM_ADMIN_REJECTED: { icon: "fas fa-user-times", tone: "tw-bg-red-50 tw-text-red-600" },
  SYSTEM_ADMIN_RESUBMITTED: { icon: "fas fa-user-clock", tone: "tw-bg-amber-50 tw-text-amber-700" },
  AVATAR_APPROVAL_SUBMITTED: { icon: "far fa-image", tone: "tw-bg-amber-50 tw-text-amber-700" },
  AVATAR_APPROVED: { icon: "fas fa-user-circle", tone: "tw-bg-emerald-50 tw-text-emerald-700" },
  AVATAR_REJECTED: { icon: "fas fa-user-times", tone: "tw-bg-red-50 tw-text-red-600" },
};

function formatDateTime(value: string | null | undefined) {
  if (!value) return "";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;

  return new Intl.DateTimeFormat("vi-VN", {
    day: "2-digit",
    hour: "2-digit",
    hour12: false,
    timeZone: getApplicationTimeZone(),
    minute: "2-digit",
    month: "2-digit",
  }).format(date);
}

function isUnread(notification: NotificationUserResponse) {
  return notification.status !== "READ" && !notification.readAt;
}

function canOpenNotificationTarget(user: CurrentUser | null | undefined, target: string) {
  const routePath = target.split(/[?#]/, 1)[0];
  if (routePath.startsWith("/admin/") || routePath.startsWith("/api/")) {
    return canAccessAdminRoute(user, routePath);
  }
  if (routePath.startsWith("/customer/") || routePath.startsWith("/customerTicket/")) {
    return canAccessCustomerRoute(user, routePath);
  }
  return true;
}

function firstAccessibleTarget(user: CurrentUser | null | undefined, targets: string[]) {
  return targets.find((target) => canOpenNotificationTarget(user, target)) ?? getProfileRoute(user);
}

function normalizeNotificationTarget(notification: NotificationUserResponse, user: CurrentUser | null | undefined) {
  const redirectUrl = notification.redirectUrl?.trim();
  if (redirectUrl) return canOpenNotificationTarget(user, redirectUrl) ? redirectUrl : getProfileRoute(user);

  if (notification.notificationType.startsWith("SUPPORT_TICKET")) {
    return firstAccessibleTarget(user, [
      "/admin/support-tickets",
      "/admin/my-support",
      "/customer/support",
      "/admin/support-center",
    ]);
  }
  if (notification.notificationType.startsWith("SUBSCRIPTION") || notification.notificationType.startsWith("PAYMENT") || notification.notificationType === "INVOICE_CREATED") {
    return firstAccessibleTarget(user, ["/admin/subscription-approvals", "/customer/subscriptions"]);
  }
  if (notification.notificationType.startsWith("SHIFT")) {
    return "/admin/shifts";
  }
  if (notification.notificationType.startsWith("LANE_")) {
    return "/admin/parking-structure";
  }
  if (notification.notificationType.startsWith("DEVICE") || notification.notificationType === "PARKING_LOT_MAINTENANCE") {
    return "/admin/devices";
  }
  if (notification.notificationType.startsWith("PRICE") || notification.notificationType === "TICKET_TYPE_CHANGED") {
    return "/admin/price-plans";
  }
  if (notification.notificationType.includes("ONBOARDING") || notification.notificationType.includes("EMPLOYEE") || notification.notificationType.includes("SYSTEM_ADMIN")) {
    if (notification.relatedTable === "accounts") return firstAccessibleTarget(user, ["/admin/account?tab=onboarding&kind=system-admin"]);
    if (notification.relatedTable === "employees") return firstAccessibleTarget(user, ["/admin/account?tab=onboarding&kind=internal-employee"]);
    if (notification.relatedTable === "customers") return firstAccessibleTarget(user, ["/admin/account?tab=onboarding&kind=customer"]);
    return getProfileRoute(user);
  }
  if (notification.notificationType.startsWith("ACCOUNT")) {
    if (notification.relatedTable === "accounts") return firstAccessibleTarget(user, ["/admin/account?tab=onboarding&kind=system-admin"]);
    if (notification.relatedTable === "employees") return firstAccessibleTarget(user, ["/admin/account?tab=onboarding&kind=internal-employee"]);
    if (notification.relatedTable === "customers") return firstAccessibleTarget(user, ["/admin/account?tab=onboarding&kind=customer"]);
    return getProfileRoute(user);
  }

  return null;
}

export function NotificationBell({ variant = "admin" }: NotificationBellProps) {
  const { user } = useAuth();
  const {
    items,
    loading,
    markAllRead,
    markRead,
    reloadNotifications,
    unreadCount,
    unreadCountByType,
  } = useAccountStateSync();
  const navigate = useNavigate();
  const rootRef = useRef<HTMLDivElement | null>(null);
  const [activeGroup, setActiveGroup] = useState<NotificationGroupKey | null>(null);
  const [open, setOpen] = useState(false);
  const [groupItems, setGroupItems] = useState<NotificationUserResponse[]>([]);
  const [groupLoading, setGroupLoading] = useState(false);
  const [groupError, setGroupError] = useState("");
  const [groupHasMore, setGroupHasMore] = useState(false);
  const groupRequestId = useRef(0);
  const groups = notificationGroups.map((group) => variant === "customer" && group.key === "operations"
    ? { ...group, title: "Hỗ trợ của bạn", description: "Yêu cầu hỗ trợ và phản hồi của bãi xe", icon: "fas fa-headset" }
    : group);
  useEffect(() => {
    groupRequestId.current += 1;
    if (!open || !activeGroup) return undefined;
    let active = true;
    setGroupItems([]);
    setGroupLoading(true);
    setGroupError("");
    void getMyNotifications({ group: activeGroup.toUpperCase() as "SERVICE" | "OPERATIONS" | "ACCOUNT", limit: 20 })
      .then((response) => {
        if (active) { setGroupItems(response.data ?? []); setGroupHasMore((response.data ?? []).length === 20); }
      })
      .catch((error) => { if (active) setGroupError(error instanceof Error ? error.message : "Không thể tải thông báo."); })
      .finally(() => { if (active) setGroupLoading(false); });
    return () => { active = false; };
  }, [open, activeGroup, items]);

  async function loadMoreGroupItems() {
    if (!activeGroup || groupLoading || !groupItems.length) return;
    setGroupLoading(true);
    setGroupError("");
    const beforeCreatedAt = groupItems[groupItems.length - 1].createdAt;
    const requestId = groupRequestId.current;
    try {
      const response = await getMyNotifications({ group: activeGroup.toUpperCase() as "SERVICE" | "OPERATIONS" | "ACCOUNT",
        limit: 20, beforeCreatedAt });
      if (groupRequestId.current !== requestId) return;
      setGroupItems((current) => [...current, ...(response.data ?? []).filter((item) => !current.some((old) => old.notificationId === item.notificationId))]);
      setGroupHasMore((response.data ?? []).length === 20);
    } catch (error) {
      if (groupRequestId.current === requestId) setGroupError(error instanceof Error ? error.message : "Không thể tải thông báo.");
    } finally {
      if (groupRequestId.current === requestId) setGroupLoading(false);
    }
  }

  useEffect(() => {
    function handlePointerDown(event: MouseEvent) {
      const target = event.target as Node;
      if (rootRef.current && !rootRef.current.contains(target)) {
        setOpen(false);
        setActiveGroup(null);
      }
    }

    document.addEventListener("mousedown", handlePointerDown);
    return () => document.removeEventListener("mousedown", handlePointerDown);
  }, []);

  useEffect(() => {
    if (!open) return undefined;
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") closePanel();
    };
    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [open]);

  const groupedItems = useMemo(
    () =>
      notificationGroups.reduce<Record<NotificationGroupKey, NotificationUserResponse[]>>(
        (result, group) => {
          result[group.key] = items.filter((item) => getGroupKey(item.notificationType) === group.key);
          return result;
        },
        { account: [], operations: [], service: [] },
      ),
    [items],
  );
  const activeGroupMeta = groups.find((group) => group.key === activeGroup) ?? groups[0];
  const activeItems = activeGroup ? groupItems : [];
  const groupUnreadCounts = getGroupUnreadCounts(unreadCountByType);
  const badgeValue = unreadCount > 99 ? "99+" : String(unreadCount);

  function closePanel() {
    setOpen(false);
    setActiveGroup(null);
  }

  async function handleItemClick(notification: NotificationUserResponse) {
    const target = normalizeNotificationTarget(notification, user);
    const canNavigate = target && canOpenNotificationTarget(user, target);

    closePanel();
    if (isUnread(notification)) {
      void markRead(notification.notificationId, notification);
    }

    if (canNavigate) {
      if (target.startsWith("http://") || target.startsWith("https://")) {
        window.open(target, "_blank", "noreferrer");
      } else {
        navigate(target);
      }
    }
  }

  async function handleMarkAllRead() {
    if (unreadCount === 0) return;
    await markAllRead();
  }

  const buttonClassName = cn(
    "tw-relative tw-inline-flex tw-items-center tw-justify-center tw-rounded-vm-lg tw-border tw-border-solid tw-border-transparent tw-bg-transparent tw-text-[1.18rem] tw-text-slate-900 tw-transition hover:tw-border-slate-200 hover:tw-bg-slate-100",
    variant === "admin" ? "tw-h-[54px] tw-w-[54px]" : "tw-h-[42px] tw-w-[42px]",
  );

  return (
    <div className="vm-notification-root tw-relative" ref={rootRef}>
      <button
        aria-expanded={open}
        aria-label="Thông báo"
        className={cn(buttonClassName, open && "tw-border-slate-200 tw-bg-white tw-shadow-[0_8px_20px_rgba(15,23,42,0.06)]")}
        type="button"
        onClick={() => {
          setOpen((current) => !current);
          setActiveGroup(null);
          if (!open) void reloadNotifications();
        }}
      >
        <i className="far fa-bell" />
        {unreadCount > 0 ? (
            <span className={cn("tw-absolute tw-inline-flex tw-h-[17px] tw-min-w-[17px] tw-items-center tw-justify-center tw-rounded-full tw-bg-red-500 tw-px-1 tw-text-[0.58rem] tw-font-extrabold tw-leading-none tw-text-white",
              variant === "admin" ? "tw-right-2.5 tw-top-2.5" : "tw-right-0 tw-top-0")}>
              {badgeValue}
            </span>
        ) : null}
      </button>

      {open ? (
        <>
        <button className="vm-header-popover-backdrop" type="button" aria-label="Đóng thông báo" onClick={closePanel} />
        <div
          aria-label="Danh sách thông báo"
          role="dialog"
          className="vm-notification-popover tw-absolute tw-right-0 tw-top-[calc(100%+12px)] tw-z-[1080] tw-w-[360px] tw-max-w-[calc(100vw-1rem)] tw-overflow-hidden tw-rounded-vm-lg tw-border tw-border-solid tw-border-slate-200/95 tw-bg-white tw-shadow-[0_18px_42px_rgba(15,23,42,0.16)]"
        >
          <div
            className="tw-flex tw-w-[200%] tw-transition-transform tw-duration-300 tw-ease-out"
            style={{ transform: activeGroup ? "translateX(-50%)" : "translateX(0)" }}
          >
            <section className="tw-w-1/2 tw-flex-none tw-p-2">
              <div className="tw-flex tw-items-center tw-justify-between tw-gap-3 tw-px-3 tw-py-2">
                <div>
                  <h3 className="tw-m-0 tw-text-[0.9rem] tw-font-black tw-text-vm-slate-900">Thông báo</h3>
                  <p className="tw-m-0 tw-mt-0.5 tw-text-[0.72rem] tw-font-semibold tw-text-vm-slate-500">
                    {unreadCount > 0 ? `${unreadCount.toLocaleString("vi-VN")} chưa đọc` : "Tất cả đã đọc"}
                  </p>
                </div>
                <button
                  className="tw-whitespace-nowrap tw-rounded-vm-sm tw-border-0 tw-bg-brand-50 tw-px-2.5 tw-py-1.5 tw-text-[0.72rem] tw-font-extrabold tw-text-vm-primary hover:tw-bg-brand-100 disabled:tw-cursor-not-allowed disabled:tw-opacity-50"
                  disabled={unreadCount === 0}
                  type="button"
                  onClick={() => void handleMarkAllRead()}
                >
                  Đã đọc tất cả
                </button>
              </div>

              <div className="tw-grid tw-gap-1 tw-px-1 tw-pb-1">
                {groups.map((group) => {
                  const groupItems = groupedItems[group.key];
                  const groupUnread = groupUnreadCounts[group.key];
                  const latest = groupItems[0];

                  return (
                    <button
                      className="tw-grid tw-min-h-[76px] tw-w-full tw-grid-cols-[42px_minmax(0,1fr)_18px] tw-items-center tw-gap-3 tw-rounded-vm-md tw-border-0 tw-bg-white tw-px-2.5 tw-py-2.5 tw-text-left tw-transition hover:tw-bg-brand-50"
                      key={group.key}
                      type="button"
                      onClick={() => setActiveGroup(group.key)}
                    >
                      <span className={cn("tw-inline-flex tw-h-10 tw-w-10 tw-items-center tw-justify-center tw-rounded-vm-md tw-text-[1rem]", group.tone)}>
                        <i className={group.icon} />
                      </span>
                      <span className="tw-min-w-0">
                        <span className="tw-flex tw-items-center tw-gap-2">
                          <strong className="tw-truncate tw-text-[0.84rem] tw-font-black tw-text-vm-slate-900">{group.title}</strong>
                          {groupUnread > 0 ? (
                            <span className="tw-inline-flex tw-h-[18px] tw-min-w-[18px] tw-items-center tw-justify-center tw-rounded-full tw-bg-red-500 tw-px-1 tw-text-[0.62rem] tw-font-black tw-text-white">
                              {groupUnread > 99 ? "99+" : groupUnread}
                            </span>
                          ) : null}
                        </span>
                        <small className="tw-mt-1 tw-line-clamp-1 tw-text-[0.74rem] tw-font-semibold tw-text-vm-slate-500">
                          {latest ? latest.title : group.description}
                        </small>
                      </span>
                      <i className="fas fa-chevron-right tw-text-[0.74rem] tw-text-vm-slate-400" />
                    </button>
                  );
                })}

                {items.length === 0 ? (
                  <div className="tw-grid tw-place-items-center tw-gap-2 tw-px-4 tw-py-7 tw-text-center">
                    <span className="tw-inline-flex tw-h-11 tw-w-11 tw-items-center tw-justify-center tw-rounded-full tw-bg-vm-slate-50 tw-text-vm-slate-400">
                      <i className={loading ? "fas fa-spinner fa-spin" : "far fa-bell"} />
                    </span>
                    <p className="tw-m-0 tw-text-[0.82rem] tw-font-bold tw-text-vm-slate-500">
                      {loading ? "Đang tải thông báo..." : "Chưa có thông báo nào."}
                    </p>
                  </div>
                ) : null}
              </div>
            </section>

            <section className="tw-w-1/2 tw-flex-none tw-p-2">
              <div className="tw-flex tw-items-center tw-gap-3 tw-px-2 tw-py-2">
                <button
                  className="tw-inline-flex tw-h-9 tw-w-9 tw-items-center tw-justify-center tw-rounded-vm-md tw-border-0 tw-bg-vm-slate-25 tw-text-vm-slate-700 hover:tw-bg-vm-slate-100"
                  type="button"
                  aria-label="Quay lại danh mục thông báo"
                  onClick={() => setActiveGroup(null)}
                >
                  <i className="fas fa-chevron-left" />
                </button>
                <div className="tw-min-w-0">
                  <h3 className="tw-m-0 tw-truncate tw-text-[0.9rem] tw-font-black tw-text-vm-slate-900">{activeGroupMeta.title}</h3>
                  <p className="tw-m-0 tw-mt-0.5 tw-text-[0.72rem] tw-font-semibold tw-text-vm-slate-500">
                    {activeItems.length.toLocaleString("vi-VN")} thông báo gần nhất
                  </p>
                </div>
              </div>

              <div className="tw-max-h-[390px] tw-overflow-y-auto tw-px-1 tw-pb-1">
                {activeItems.map((item) => {
                  const meta = typeMeta[item.notificationType] ?? typeMeta.SYSTEM_NOTICE;
                  const itemUnread = isUnread(item);

                  return (
                    <button
                      className={cn(
                        "tw-my-1 tw-grid tw-w-full tw-grid-cols-[40px_minmax(0,1fr)] tw-gap-3 tw-rounded-vm-md tw-border-0 tw-bg-white tw-px-2.5 tw-py-2.5 tw-text-left tw-transition hover:tw-bg-brand-50",
                        itemUnread ? "tw-bg-brand-50/70" : "",
                      )}
                      key={item.notificationId}
                      type="button"
                      onClick={() => void handleItemClick(item)}
                    >
                      <span className={cn("tw-inline-flex tw-h-10 tw-w-10 tw-items-center tw-justify-center tw-rounded-vm-md tw-text-[1rem]", meta.tone)}>
                        <i className={meta.icon} />
                      </span>
                      <span className="tw-min-w-0">
                        <span className="tw-flex tw-items-start tw-justify-between tw-gap-2">
                          <strong className="tw-line-clamp-1 tw-text-[0.84rem] tw-font-black tw-text-vm-slate-900">
                            {item.title}
                          </strong>
                          {itemUnread ? <span className="tw-mt-1 tw-h-2 tw-w-2 tw-flex-none tw-rounded-full tw-bg-vm-primary" /> : null}
                        </span>
                        <small className="tw-mt-1 tw-line-clamp-2 tw-text-[0.75rem] tw-font-semibold tw-leading-5 tw-text-vm-slate-500">
                          {item.message}
                        </small>
                        <span className="tw-mt-1.5 tw-block tw-text-[0.68rem] tw-font-bold tw-text-vm-slate-400">
                          {formatDateTime(item.createdAt ?? item.sentAt)}
                        </span>
                      </span>
                    </button>
                  );
                })}

                {groupError ? <p role="alert" className="tw-px-3 tw-text-sm tw-text-red-600">{groupError}</p> : null}
                {groupLoading ? <p role="status" className="tw-px-3 tw-text-sm tw-text-vm-slate-500">Đang tải thông báo...</p> : null}
                {groupHasMore && activeItems.length > 0 ? <button type="button" disabled={groupLoading}
                  className="tw-w-full tw-rounded-vm-md tw-border-0 tw-bg-brand-50 tw-p-3 tw-text-sm tw-font-semibold tw-text-vm-primary"
                  onClick={() => void loadMoreGroupItems()}>Xem thêm thông báo</button> : null}
                {!groupLoading && !groupError && activeItems.length === 0 ? (
                  <div className="tw-grid tw-place-items-center tw-gap-2 tw-px-4 tw-py-8 tw-text-center">
                    <span className={cn("tw-inline-flex tw-h-11 tw-w-11 tw-items-center tw-justify-center tw-rounded-full", activeGroupMeta.tone)}>
                      <i className={activeGroupMeta.icon} />
                    </span>
                    <p className="tw-m-0 tw-text-[0.82rem] tw-font-bold tw-text-vm-slate-500">
                      Chưa có thông báo trong nhóm này.
                    </p>
                  </div>
                ) : null}
              </div>
            </section>
          </div>
        </div>
        </>
      ) : null}
    </div>
  );
}
