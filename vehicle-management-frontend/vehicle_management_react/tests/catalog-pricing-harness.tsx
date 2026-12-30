import { ShiftSchedulePage } from "@/features/employees/pages/ShiftSchedulePage";
import { LostCardDetailPage } from "@/features/cards/pages/LostCardWorkflowPages";
import { CardTypeListPage } from "@/features/catalog/pages/CardTypeListPage";
import type { ContextType } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter } from "react-router-dom";
import { AuthContext } from "@/core/auth/AuthProvider";
import { resolvePostLoginPath } from "@/core/auth/landing";
import { canAccessAdminRoute, getProfileRoute, getVisibleAdminNavigation, isCustomerPreOnboarding } from "@/app/routePermissions";
import { ToastProvider } from "@/components/ui";
import { VoucherManagementPage } from "@/features/pricing/pages/VoucherManagementPage";
import { PlatformFeeListSection } from "@/features/billing/components/PlatformFeeListSection";
import { PlatformFeeConfigurationProvider } from "@/features/billing/components/PlatformFeeConfigurationContext";
import { PricePlanListPage, PriceRuleListPage } from "@/features/pricing/pages/PricingManagePages";
import { TicketListPage, VehicleListPage } from "@/features/catalog/pages/CatalogListPages";
import { ParkingLotOverviewPage } from "@/features/parking/pages/ParkingLotOverviewPage";
import { ParkingLotStructurePage } from "@/features/parking/pages/ParkingLotStructurePage";
import { UserGuideManagementPage } from "@/features/user-guide/pages/UserGuideManagementPage";
import { DeviceManagementPage } from "@/features/hardware/pages/DeviceManagementPage";
import { ParkingLotReviewManagementPage } from "@/features/parking-reviews/pages/ParkingLotReviewManagementPage";
import { SupportCategoryWorkflowPage } from "@/features/support/pages/SupportCategoryWorkflowPage";
import { AiModelManagementPage } from "@/features/ai/pages/AiModelManagementPage";
import { SwipeListPage } from "@/features/parking/pages/SwipeListPage";
import { SubscriptionApprovalPage } from "@/features/catalog/pages/SubscriptionApprovalPage";
import { AvatarApprovalManagementPage } from "@/features/iam/pages/AvatarApprovalManagementPage";
import { UserGuideProvider } from "@/features/user-guide/context/UserGuideContext";
import { UserGuideBackendControllerProvider } from "@/features/user-guide/context/UserGuideBackendContext";
import { PlatformMonitoringScopeProvider } from "@/shared/monitoring/PlatformMonitoringScope";
import { mergeAuthorizationSnapshot } from "@/features/iam/utils/accountProfileMapper";
import type { CurrentUser } from "@/shared/types/common";
import "@/app/styles/tailwind.css";
import "@/app/styles/globals.css";

const query = new URLSearchParams(location.search);
const actor = query.get("actor") ?? "partner";
let user: CurrentUser = {
  id: "actor-1", username: "reviewer", fullName: "Người kiểm thử", role: "UNKNOWN", roleCode: "CUSTOM_ROLE", avatarUrl: "",
  accessState: "ACTIVE", permissionCodes: ["PRICE_PLAN_READ_ALL", "PRICE_RULE_READ_ALL", "PRICE_RULE_CREATE_ALL", "PRICE_RULE_UPDATE_ALL", "PRICE_RULE_DELETE_ALL",
    "CARD_TYPE_READ_ALL", "CARD_TYPE_CREATE_ALL", "CARD_TYPE_UPDATE_ALL", "VOUCHER_READ_ALL", "PLATFORM_FEE_READ_ALL", "PARKING_LOT_READ_ALL", "PARKING_SPACE_READ_ALL", "PARKING_TOPOLOGY_CONFIGURE_ALL", "PARKING_SPACE_CONFIGURE_ALL", "TICKET_TYPE_READ_ALL", "VEHICLE_TYPE_READ_ALL", "VEHICLE_TYPE_UPDATE_ALL",
    ...(actor === "manager" ? ["PARKING_SCOPE_ASSIGNED"] : ["VOUCHER_CREATE_ALL", "VOUCHER_UPDATE_ALL", "PLATFORM_FEE_UPDATE_ALL","PARKING_SCOPE_PARTNER", "PARKING_LOT_UPDATE_ALL", "PRICE_PLAN_CREATE_ALL", "PRICE_PLAN_UPDATE_ALL", "PRICE_PLAN_DELETE_ALL", "TICKET_TYPE_CREATE_ALL", "TICKET_TYPE_UPDATE_ALL", "TICKET_TYPE_DELETE_ALL", "VEHICLE_TYPE_CREATE_ALL", "VEHICLE_TYPE_DELETE_ALL"])],
};
user.permissionCodes?.push("CARD_TYPE_DELETE_ALL", "DEVICE_READ_ALL", "USER_GUIDE_READ_ALL", "USER_GUIDE_CREATE_ALL", "USER_GUIDE_UPDATE_ALL", "USER_GUIDE_PUBLISH_ALL", "PARKING_LOT_REVIEW_READ_ALL", "SUPPORT_TICKET_CATEGORY_READ_ALL", "AI_MODEL_READ_ALL", "SUBSCRIPTION_READ_ALL", "AVATAR_APPROVAL_READ_ALL", "PARKING_SESSION_CHECK_IN_ALL", "PARKING_SESSION_CHECK_OUT_ALL");
if (actor === "platform") user.permissionCodes?.push("PARKING_SCOPE_PLATFORM", "ORGANIZATION_CREATE_ALL");
if (actor === "staff-customer") user = { ...user, employeeStatus: "ACTIVE", customerContext: true, customerStatus: "ACTIVE", customerApprovalStatus: "PENDING", accessState: "ONBOARDING_REQUIRED", requiredAction: "COMPLETE_PROFILE", permissionCodes: [] };
if (query.get("withoutTopology") === "1") user = { ...user, permissionCodes: user.permissionCodes?.filter((code) => code !== "PARKING_TOPOLOGY_CONFIGURE_ALL") };
if (actor === "readonly") user = { ...user, permissionCodes: user.permissionCodes?.filter((code) => code.endsWith("_READ_ALL") || code.startsWith("PARKING_SCOPE_")) };
if (actor === "customer") user = mergeAuthorizationSnapshot(user, {
  accountId: "customer-1", username: "customer", roleCode: "CUSTOM_CLIENT", accountStatus: "ACTIVE", permissionCodes: [],
  accessState: "ONBOARDING_REQUIRED", requiredAction: "COMPLETE_PROFILE", onboardingRequired: true,
  customerStatus: null, customerApprovalStatus: null, customerContext: true, accessRevision: "revision-customer",
});
if (actor === "shift-manager") user = { ...user, permissionCodes: ["PARKING_SCOPE_ASSIGNED", "PARKING_LOT_READ_ALL", "EMPLOYEE_READ_ALL", "SHIFT_READ_ALL", "SHIFT_CREATE_ALL", "SHIFT_UPDATE_ALL", "SHIFT_DELETE_ALL", "SHIFT_ASSIGNMENT_READ_ALL", "SHIFT_ASSIGNMENT_CREATE_ALL", "SHIFT_ASSIGNMENT_DELETE_ALL"] };
if (actor === "shift-employee") user = { ...user, permissionCodes: ["PARKING_SCOPE_ASSIGNED", "SHIFT_ASSIGNMENT_READ_OWN", "SHIFT_OPEN_OWN"] };
const auth: NonNullable<ContextType<typeof AuthContext>> = {
  user, accessError: null, accessStatus: "ready", authenticationError: null, authenticationStatus: "authenticated",
  canRetryAccess: false, isAccessLoading: false, isAccessRefreshing: false, isAccessStale: false, isProfileLoading: false,
  beginAuthenticatedSession: () => {}, invalidateAndRefreshAccess: async () => user, refreshAccess: async () => user,
  resolveAccess: () => {}, retryAccess: () => {}, retryAuthentication: async () => {}, setUser: () => {},
};
const page = query.get("page");
const content = page === "probe" ? <main><output data-testid="profile">{getProfileRoute(user)}</output><output data-testid="landing">{resolvePostLoginPath(user)}</output><output data-testid="customer-notice">{String(isCustomerPreOnboarding(user))}</output><output data-testid="card-route">{String(canAccessAdminRoute(user, "/admin/card-types"))}</output><output data-testid="menu">{JSON.stringify(getVisibleAdminNavigation(user))}</output></main>
  : page === "shifts" ? <ShiftSchedulePage /> : page === "lost-card-detail" ? <LostCardDetailPage /> : page === "guides" ? <UserGuideManagementPage /> : page === "devices" ? <DeviceManagementPage /> : page === "reviews" ? <ParkingLotReviewManagementPage /> : page === "support-categories" ? <SupportCategoryWorkflowPage /> : page === "ai" ? <AiModelManagementPage /> : page === "swipe" ? <SwipeListPage /> : page === "subscriptions" ? <SubscriptionApprovalPage /> : page === "avatars" ? <AvatarApprovalManagementPage />
  : page === "card-types" ? <CardTypeListPage /> : page === "vouchers" ? <VoucherManagementPage /> : page === "fees" ? <PlatformFeeConfigurationProvider><PlatformFeeListSection onCreate={() => {}} onOpenDetail={() => {}} onPreview={() => {}} /></PlatformFeeConfigurationProvider> : page === "rules" ? <PriceRuleListPage /> : page === "plans" ? <PricePlanListPage />
  : page === "tickets" ? <TicketListPage /> : page === "overview" ? <ParkingLotOverviewPage /> : page === "structure" ? <ParkingLotStructurePage />
    : page === "customer" ? <main><p data-testid="landing">{resolvePostLoginPath(user)}</p><p data-testid="profile">{getProfileRoute(user)}</p><p data-testid="business-grants">{user.permissionCodes?.length}</p></main>
      : <VehicleListPage />;
createRoot(document.getElementById("root")!).render(<BrowserRouter><ToastProvider><AuthContext.Provider value={auth}>
  <PlatformMonitoringScopeProvider><UserGuideBackendControllerProvider><UserGuideProvider><main data-admin-main className="tw-min-h-screen">{content}</main></UserGuideProvider></UserGuideBackendControllerProvider></PlatformMonitoringScopeProvider>
</AuthContext.Provider></ToastProvider></BrowserRouter>);
