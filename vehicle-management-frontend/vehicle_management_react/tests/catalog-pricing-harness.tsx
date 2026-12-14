import { CardTypeListPage } from "@/features/catalog/pages/CardTypeListPage";
import type { ContextType } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter } from "react-router-dom";
import { AuthContext } from "@/core/auth/AuthProvider";
import { resolvePostLoginPath } from "@/core/auth/landing";
import { getProfileRoute } from "@/app/routePermissions";
import { ToastProvider } from "@/components/ui";
import { VoucherManagementPage } from "@/features/pricing/pages/VoucherManagementPage";
import { PlatformFeeListSection } from "@/features/billing/components/PlatformFeeListSection";
import { PlatformFeeConfigurationProvider } from "@/features/billing/components/PlatformFeeConfigurationContext";
import { PricePlanListPage, PriceRuleListPage } from "@/features/pricing/pages/PricingManagePages";
import { TicketListPage, VehicleListPage } from "@/features/catalog/pages/CatalogListPages";
import { ParkingLotOverviewPage } from "@/features/parking/pages/ParkingLotOverviewPage";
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
    "CARD_TYPE_READ_ALL", "CARD_TYPE_CREATE_ALL", "CARD_TYPE_UPDATE_ALL", "VOUCHER_READ_ALL", "PLATFORM_FEE_READ_ALL", "PARKING_LOT_READ_ALL", "PARKING_SPACE_READ_ALL", "PARKING_TOPOLOGY_CONFIGURE_ALL", "TICKET_TYPE_READ_ALL", "VEHICLE_TYPE_READ_ALL", "VEHICLE_TYPE_UPDATE_ALL",
    ...(actor === "manager" ? ["PARKING_SCOPE_ASSIGNED"] : ["VOUCHER_CREATE_ALL", "VOUCHER_UPDATE_ALL", "PLATFORM_FEE_UPDATE_ALL","PARKING_SCOPE_PARTNER", "PARKING_LOT_UPDATE_ALL", "PRICE_PLAN_CREATE_ALL", "PRICE_PLAN_UPDATE_ALL", "PRICE_PLAN_DELETE_ALL", "TICKET_TYPE_CREATE_ALL", "TICKET_TYPE_UPDATE_ALL", "TICKET_TYPE_DELETE_ALL", "VEHICLE_TYPE_CREATE_ALL", "VEHICLE_TYPE_DELETE_ALL"])],
};
if (query.get("withoutTopology") === "1") user = { ...user, permissionCodes: user.permissionCodes?.filter((code) => code !== "PARKING_TOPOLOGY_CONFIGURE_ALL") };
if (actor === "readonly") user = { ...user, permissionCodes: user.permissionCodes?.filter((code) => code.endsWith("_READ_ALL") || code.startsWith("PARKING_SCOPE_")) };
if (actor === "customer") user = mergeAuthorizationSnapshot(user, {
  accountId: "customer-1", username: "customer", roleCode: "CUSTOM_CLIENT", accountStatus: "ACTIVE", permissionCodes: [],
  accessState: "ONBOARDING_REQUIRED", requiredAction: "COMPLETE_PROFILE", onboardingRequired: true,
  customerStatus: null, customerApprovalStatus: null, customerContext: true, accessRevision: "revision-customer",
});
const auth: NonNullable<ContextType<typeof AuthContext>> = {
  user, accessError: null, accessStatus: "ready", authenticationError: null, authenticationStatus: "authenticated",
  canRetryAccess: false, isAccessLoading: false, isAccessRefreshing: false, isAccessStale: false, isProfileLoading: false,
  beginAuthenticatedSession: () => {}, invalidateAndRefreshAccess: async () => user, refreshAccess: async () => user,
  resolveAccess: () => {}, retryAccess: () => {}, retryAuthentication: async () => {}, setUser: () => {},
};
const page = query.get("page");
const content = page === "card-types" ? <CardTypeListPage /> : page === "vouchers" ? <VoucherManagementPage /> : page === "fees" ? <PlatformFeeConfigurationProvider><PlatformFeeListSection onCreate={() => {}} onOpenDetail={() => {}} onPreview={() => {}} /></PlatformFeeConfigurationProvider> : page === "rules" ? <PriceRuleListPage /> : page === "plans" ? <PricePlanListPage />
  : page === "tickets" ? <TicketListPage /> : page === "overview" ? <ParkingLotOverviewPage />
    : page === "customer" ? <main><p data-testid="landing">{resolvePostLoginPath(user)}</p><p data-testid="profile">{getProfileRoute(user)}</p><p data-testid="business-grants">{user.permissionCodes?.length}</p></main>
      : <VehicleListPage />;
createRoot(document.getElementById("root")!).render(<BrowserRouter><ToastProvider><AuthContext.Provider value={auth}>
  <PlatformMonitoringScopeProvider><UserGuideBackendControllerProvider><UserGuideProvider><main data-admin-main className="tw-min-h-screen">{content}</main></UserGuideProvider></UserGuideBackendControllerProvider></PlatformMonitoringScopeProvider>
</AuthContext.Provider></ToastProvider></BrowserRouter>);
