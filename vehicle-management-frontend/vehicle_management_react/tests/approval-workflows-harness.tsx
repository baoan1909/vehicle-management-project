import { useEffect, useState, type ContextType } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter } from "react-router-dom";
import { AuthContext } from "@/core/auth/AuthProvider";
import { ToastProvider } from "@/components/ui";
import { OnboardingApprovalWorkspace } from "@/features/iam/pages/OnboardingApprovalPage";
import { PartnerRegistrationManagementPage } from "@/features/iam/pages/PartnerRegistrationManagementPage";
import { AvatarApprovalManagementPage } from "@/features/iam/pages/AvatarApprovalManagementPage";
import { SubscriptionApprovalPage } from "@/features/catalog/pages/SubscriptionApprovalPage";
import { SupportTicketManagementPage } from "@/features/support/pages/SupportTicketManagementPage";
import { PlatformMonitoringScopeProvider } from "@/shared/monitoring/PlatformMonitoringScope";
import { UserGuideProvider } from "@/features/user-guide/context/UserGuideContext";
import { UserGuideBackendControllerProvider } from "@/features/user-guide/context/UserGuideBackendContext";
import type { CurrentUser } from "@/shared/types/common";
import "@/app/styles/tailwind.css";
import "@/app/styles/globals.css";

const query = new URLSearchParams(location.search);
function Harness() {
  const [user, setUser] = useState<CurrentUser>({
    id: "actor-1", username: "actor", fullName: "Người kiểm thử", avatarUrl: "", accessState: "ACTIVE",
    role: (query.get("role") ?? "UNKNOWN") as CurrentUser["role"], roleCode: query.get("role") ?? "CUSTOM_APPROVAL_ACTOR",
    permissionCodes: (query.get("permissions") ?? "").split(",").filter(Boolean),
  });
  useEffect(() => {
    const revoke = () => setUser((current) => ({ ...current, permissionCodes: [] }));
    window.addEventListener("test:revoke-permissions", revoke);
    return () => window.removeEventListener("test:revoke-permissions", revoke);
  }, []);
  const auth: NonNullable<ContextType<typeof AuthContext>> = {
    user, accessError: null, accessStatus: "ready", authenticationError: null, authenticationStatus: "authenticated",
    canRetryAccess: false, isAccessLoading: false, isAccessRefreshing: false, isAccessStale: false, isProfileLoading: false,
    beginAuthenticatedSession: () => {}, invalidateAndRefreshAccess: async () => user, refreshAccess: async () => user,
    resolveAccess: () => {}, retryAccess: () => {}, retryAuthentication: async () => {}, setUser: () => {},
  };
  const page = query.get("page");
  const content = page === "partners" ? <PartnerRegistrationManagementPage /> : page === "avatars" ? <AvatarApprovalManagementPage />
    : page === "subscriptions" ? <SubscriptionApprovalPage /> : page === "support" ? <SupportTicketManagementPage /> : <OnboardingApprovalWorkspace />;
  return <BrowserRouter><AuthContext.Provider value={auth}><ToastProvider><PlatformMonitoringScopeProvider>
    <UserGuideBackendControllerProvider><UserGuideProvider><main data-admin-main>{content}</main></UserGuideProvider></UserGuideBackendControllerProvider>
  </PlatformMonitoringScopeProvider></ToastProvider></AuthContext.Provider></BrowserRouter>;
}
createRoot(document.getElementById("root")!).render(<Harness />);
