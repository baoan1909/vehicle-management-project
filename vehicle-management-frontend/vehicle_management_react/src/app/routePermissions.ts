import { adminNavigation, platformAdminNavigation } from "@/config/navigation";
import { hasAnyPermission } from "@/shared/auth/permissions";
import type { AdminSidebarEntry, CurrentUser } from "@/shared/types/common";

export const adminRoutePermissions = {
  "/admin/dashboard": ["DASHBOARD_READ_ALL"],
  "/api/dashboard/overview": ["DASHBOARD_READ_ALL"],
  "/admin/swipe": ["PARKING_SESSION_CHECK_IN_ALL", "PARKING_SESSION_CHECK_OUT_ALL"],
  "/admin/swipe/swipein": ["PARKING_SESSION_CHECK_IN_ALL"],
  "/admin/swipe/swipeout": ["PARKING_SESSION_CHECK_OUT_ALL"],
  "/admin/swipe/sessions": ["CARD_READ_ALL", "PARKING_SESSION_CHECK_IN_ALL", "PARKING_SESSION_CHECK_OUT_ALL"],
  "/admin/card-types": ["CARD_TYPE_READ_ALL"],
  "/admin/card": ["CARD_READ_ALL"],
  "/admin/card/form": ["CARD_CREATE_ALL", "CARD_UPDATE_ALL"],
  "/admin/lost": ["LOST_CARD_REPORT_READ_ALL"],
  "/admin/lost/form": ["LOST_CARD_REPORT_CREATE_ALL"],
  "/admin/lost/detail": ["LOST_CARD_REPORT_READ_ALL"],
  "/admin/ticket": ["TICKET_TYPE_READ_ALL"],
  "/admin/ticket/form": ["TICKET_TYPE_CREATE_ALL", "TICKET_TYPE_UPDATE_ALL"],
  "/admin/subscription-approvals": [
    "SUBSCRIPTION_READ_ALL",
    "SUBSCRIPTION_APPROVE_ALL",
    "SUBSCRIPTION_REJECT_ALL",
    "SUBSCRIPTION_ASSIGN_CARD_ALL",
  ],
  "/admin/vehicle": ["VEHICLE_TYPE_READ_ALL"],
  "/admin/vehicle/form": ["VEHICLE_TYPE_CREATE_ALL", "VEHICLE_TYPE_UPDATE_ALL"],
  "/admin/parking-lots": ["PARKING_LOT_READ_ALL", "PARKING_LOT_CREATE_ALL", "PARKING_LOT_UPDATE_ALL"],
  "/admin/parking-structure": ["PARKING_SPACE_READ_ALL"],
  "/admin/parking-layouts": ["PARKING_SPACE_READ_ALL", "PARKING_SPACE_CONFIGURE_ALL", "PARKING_LAYOUT_PUBLISH_ALL"],
  "/admin/parking-live": ["PARKING_SPACE_READ_ALL", "PARKING_SESSION_CHECK_IN_ALL", "PARKING_SESSION_CHECK_OUT_ALL"],
  "/admin/devices": ["DEVICE_READ_ALL"],
  "/admin/catalog-revisions": ["PRICE_PLAN_READ_ALL", "PRICE_RULE_READ_ALL", "TICKET_TYPE_READ_ALL", "VEHICLE_TYPE_READ_ALL", "VOUCHER_READ_ALL", "CARD_TYPE_READ_ALL"],
  "/admin/price-plans": ["PRICE_PLAN_READ_ALL"],
  "/admin/price-rules": ["PRICE_RULE_READ_ALL"],
  "/admin/vouchers": ["VOUCHER_READ_ALL"],
  "/admin/invoices": ["INVOICE_READ_ALL"],
  "/admin/platform-fees": ["PLATFORM_FEE_READ_ALL"],
  "/admin/wallets": ["WALLET_READ_ALL"],
  "/admin/partner-wallet": ["WALLET_READ_PARTNER"],
  "/admin/visitorParkingFee": ["PRICE_RULE_READ_ALL"],
  "/admin/parkingFeeOfCustomer": ["PRICE_RULE_READ_ALL"],
  "/admin/employee": ["EMPLOYEE_READ_ALL"],
  "/admin/employee/form": ["EMPLOYEE_CREATE_ALL", "EMPLOYEE_UPDATE_ALL"],
  "/admin/shifts": ["SHIFT_READ_ALL", "SHIFT_ASSIGNMENT_READ_ALL", "SHIFT_ASSIGNMENT_READ_OWN"],
  // Either account administration or Partner-registration review may open this
  // shared workspace; each tab still checks its own permission before rendering.
  "/admin/account": ["ACCOUNT_READ_ALL", "ORGANIZATION_REGISTRATION_REVIEW_ALL"],
  "/admin/deletion-audit": [
    "DELETED_ACCOUNT_READ_ALL",
    "CLOSED_ORGANIZATION_READ_ALL",
    "ACCOUNT_DELETION_AUDIT_READ_ALL",
    "DELETED_IDENTITY_LOOKUP_ALL",
  ],
  "/admin/account/form": ["ACCOUNT_CREATE_ALL", "ACCOUNT_UPDATE_ALL"],
  "/admin/avatar-approvals": ["AVATAR_APPROVAL_READ_ALL"],
  "/admin/onboarding-approvals": ["ACCOUNT_READ_ALL"],
  "/admin/profile": [],
  "/admin/customer": ["CUSTOMER_READ_ALL"],
  "/admin/customer/form": ["CUSTOMER_CREATE_ALL", "CUSTOMER_UPDATE_ALL"],
  "/admin/role": ["ROLE_READ_ALL"],
  "/admin/role/form": ["ROLE_CREATE_ALL", "ROLE_UPDATE_ALL"],
  "/admin/support-categories": ["SUPPORT_TICKET_CATEGORY_READ_ALL"],
  "/admin/support-tickets": ["SUPPORT_TICKET_READ_ALL"],
  "/admin/my-support": ["SUPPORT_TICKET_READ_OWN"],
  "/admin/my-support/chat": ["SUPPORT_WIDGET_ACCESS_OWN", "CHAT_CONVERSATION_READ_OWN"],
  "/admin/parking-reviews": ["PARKING_LOT_REVIEW_READ_ALL"],
  "/admin/support-center": [
    "CHAT_CONVERSATION_READ_OWN",
    "CHAT_CONVERSATION_READ_ALL",
  ],
  "/admin/announcements": ["BROADCAST_NOTIFICATION_READ_ALL"],
  "/admin/user-guides": ["USER_GUIDE_READ_ALL"],
"/admin/ai-models": ["AI_MODEL_READ_ALL"],
  "/admin/ai-knowledge": ["AI_KNOWLEDGE_READ_ALL"],
  "/admin/ai-knowledge-index": ["AI_KNOWLEDGE_READ_ALL"],
} satisfies Record<string, string[]>;

export const adminFallbackRoute = "/admin/profile";
const unmappedAdminRoutePermission = "__UNMAPPED_ADMIN_ROUTE__";

export const customerFallbackRoute = "/customer/profile";
const unmappedCustomerRoutePermission = "__UNMAPPED_CUSTOMER_ROUTE__";
const restrictedCustomerSupportRoutes = new Set([
  "/customer/support",
  "/customer/support/chat",
]);

type CustomerRoutePermissionGroups = readonly (readonly string[])[];

export const customerRoutePermissionGroups = {
  "/customer/dashboard": [
    ["USER_PROFILE_READ_OWN", "USER_PROFILE_READ_ALL"],
    ["CUSTOMER_VEHICLE_READ_OWN", "CUSTOMER_VEHICLE_READ_ALL"],
    ["SUBSCRIPTION_READ_OWN", "SUBSCRIPTION_READ_ALL"],
  ],
  "/customer/profile": [],
  "/customer/vehicles": [["CUSTOMER_VEHICLE_READ_OWN", "CUSTOMER_VEHICLE_READ_ALL"]],
  "/customer/subscriptions": [["SUBSCRIPTION_READ_OWN", "SUBSCRIPTION_READ_ALL"]],
  "/customer/reservations": [["PAYMENT_CREATE_OWN"]],
  "/customer/reservations/:reservationId": [["PAYMENT_CREATE_OWN"]],
  "/customer/wallet": [["WALLET_READ_OWN"]],
  "/customer/wallet/topup": [["WALLET_TOP_UP_OWN"]],
  "/customer/wallet/topup-result": [["WALLET_READ_OWN"]],
  "/customer/parking-history": [["PARKING_SESSION_READ_OWN", "PARKING_SESSION_READ_ALL"]],
  "/customer/support": [["SUPPORT_TICKET_READ_OWN"]],
  "/customer/support/chat": [["CHAT_CONVERSATION_READ_OWN", "CHAT_CONVERSATION_READ_ALL"]],
  "/customerTicket/customer-infor": [["PARKING_SESSION_READ_OWN", "PARKING_SESSION_READ_ALL"]],
  "/customerTicket/customer-infor-detail": [],
} satisfies Record<string, CustomerRoutePermissionGroups>;

export function getRoutePermissions(path: string) {
  const permissions = adminRoutePermissions[path as keyof typeof adminRoutePermissions];
  if (permissions) return permissions;

  if (path.startsWith("/admin/") || path.startsWith("/api/")) {
    return [unmappedAdminRoutePermission];
  }

  const customerPermissionGroups = customerRoutePermissionGroups[path as keyof typeof customerRoutePermissionGroups];
  if (customerPermissionGroups) {
    return Array.from(new Set(customerPermissionGroups.flat()));
  }

  return isCustomerProtectedRoute(path) ? [unmappedCustomerRoutePermission] : [];
}

export function canAccessAdminRoute(user: CurrentUser | null | undefined, path: string) {
  if (path === "/admin/card-types" && (!hasAnyPermission(user, ["PARKING_SCOPE_PARTNER", "PARKING_SCOPE_ASSIGNED"]) || hasAnyPermission(user, ["PARKING_SCOPE_PLATFORM"]))) return false;
  return hasAnyPermission(user, getRoutePermissions(path));
}

export function isCustomerProtectedRoute(path: string) {
  return path.startsWith("/customer/") || path.startsWith("/customerTicket/");
}

export function getCustomerRoutePermissionGroups(path: string): CustomerRoutePermissionGroups {
  const groups = customerRoutePermissionGroups[path as keyof typeof customerRoutePermissionGroups];
  if (groups) return groups;
  return isCustomerProtectedRoute(path) ? [[unmappedCustomerRoutePermission]] : [];
}

export function canAccessCustomerRoute(user: CurrentUser | null | undefined, path: string) {
  return getCustomerRoutePermissionGroups(path).every((permissionGroup) => hasAnyPermission(user, permissionGroup));
}

/**
 * Pending or rejected customers remain restricted to their profile by default,
 * but may use explicitly granted support capabilities while onboarding is not
 * active. Permission checks stay authoritative; the route allow-list only marks
 * which customer surfaces are safe before approval.
 */
export function canAccessRestrictedCustomerSupportRoute(
  user: CurrentUser | null | undefined,
  path: string,
) {
  return restrictedCustomerSupportRoutes.has(path) && canAccessCustomerRoute(user, path);
}

export function getVisibleAdminNavigation(user: CurrentUser | null | undefined) {
  if (user?.accessState && user.accessState !== "ACTIVE") return [];
  const entries: AdminSidebarEntry[] = [];
  // ORGANIZATION_CREATE_ALL is a platform-governance capability. Partner Admin
  // may read their organization, but cannot create a new partner on the platform.
  const navigation = hasAnyPermission(user, ["ORGANIZATION_CREATE_ALL"])
    ? platformAdminNavigation
    : adminNavigation;

  navigation.forEach((entry) => {
    if (entry.kind === "divider") {
      if (entries.length > 0 && entries.at(-1)?.kind !== "divider") {
        entries.push(entry);
      }
      return;
    }

    if (entry.kind === "section" || entry.kind === "planned") {
      entries.push(entry);
      return;
    }

    if (entry.kind === "group") {
      const items = entry.items.filter((item) => canAccessAdminRoute(user, item.to));
      if (items.length > 0) {
        entries.push({ ...entry, items });
      }
      return;
    }

    if (canAccessAdminRoute(user, entry.to)) {
      entries.push(entry);
    }
  });

  while (entries.at(-1)?.kind === "divider") {
    entries.pop();
  }

  return entries;
}

export function getFirstPermissionedAdminPath(user: CurrentUser | null | undefined) {
  for (const entry of getVisibleAdminNavigation(user)) {
    if (entry.kind === "link") {
      if (entry.to !== adminFallbackRoute) return entry.to;
      continue;
    }

    if (entry.kind === "group") {
      const firstItem = entry.items.find((item) => item.to !== adminFallbackRoute);
      if (firstItem) return firstItem.to;
    }
  }

  // Navigation is curated, so fall back to the route permission map for custom
  // roles whose permissions are not represented in the current menu variant.
  for (const path of Object.keys(adminRoutePermissions)) {
    if (path === adminFallbackRoute || path.startsWith("/api/")) continue;
    if (canAccessAdminRoute(user, path)) return path;
  }

  return null;
}

export function getFirstPermissionedCustomerPath(user: CurrentUser | null | undefined) {
  for (const [path, permissionGroups] of Object.entries(customerRoutePermissionGroups)) {
    if (path === customerFallbackRoute || permissionGroups.length === 0) continue;
    if (permissionGroups.every((permissionGroup) => hasAnyPermission(user, permissionGroup))) {
      return path;
    }
  }

  return null;
}

function hasCustomerProfileContext(user: CurrentUser | null | undefined) {
  // Platform operators keep the admin portal even when their grants or profile
  // also cover customer capabilities. This is a scope decision, not a role check.
  if (user?.employeeStatus || hasAnyPermission(user, ["PARKING_SCOPE_PLATFORM", "PARKING_SCOPE_PARTNER", "PARKING_SCOPE_ASSIGNED"])) return false;
  if (typeof user?.customerContext === "boolean") return user.customerContext;
  return Boolean(
    user
    && (
      user.customerApprovalStatus
      || user.customerStatus
      || user.customerContext
    )
  );
}

export function isCustomerPreOnboarding(user: CurrentUser | null | undefined) {
  return hasCustomerProfileContext(user) && Boolean(user?.accessState && [
    "ONBOARDING_REQUIRED", "PENDING_APPROVAL", "CUSTOMER_APPROVAL_REQUIRED", "ACCOUNT_PENDING",
  ].includes(user.accessState));
}

/**
 * The authoritative customer projection classifies the safe profile surface.
 * Portal access is decided by effective permissions, never by a role label.
 */
export function getProfileRoute(user: CurrentUser | null | undefined) {
  // Custom roles must not decide the portal. The authoritative current-access
  // customer projection identifies the safe profile surface even when a
  // support permission is also mapped to an internal support screen.
  if (hasCustomerProfileContext(user)) return customerFallbackRoute;
  if (user && !getFirstPermissionedAdminPath(user) && getFirstPermissionedCustomerPath(user)) {
    return customerFallbackRoute;
  }
  return adminFallbackRoute;
}

/**
 * Chooses a landing route using effective permissions and the authoritative
 * customer projection as a tie-breaker between already-authorized portals.
 */
export function getAccessibleLandingPath(user: CurrentUser | null | undefined) {
  const adminPath = getFirstPermissionedAdminPath(user);
  const customerPath = getFirstPermissionedCustomerPath(user);

  if (adminPath && customerPath) {
    return hasCustomerProfileContext(user) ? customerPath : adminPath;
  }
  if (adminPath) return adminPath;
  if (customerPath) return customerPath;
  return getProfileRoute(user);
}

export function getFirstAccessibleAdminPath(user: CurrentUser | null | undefined) {
  return getFirstPermissionedAdminPath(user) ?? adminFallbackRoute;
}
