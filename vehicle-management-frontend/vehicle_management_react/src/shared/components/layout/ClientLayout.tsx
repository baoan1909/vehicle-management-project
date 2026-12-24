import { useCallback, useState, type CSSProperties, type PropsWithChildren } from "react";
import { Link, useLocation } from "react-router-dom";
import { useAuth } from "@/core/auth/useAuth";
import { getProfileRoute, isCustomerPreOnboarding } from "@/app/routePermissions";
import { AdminAnnouncementTicker } from "@/features/notifications/components/AdminAnnouncementTicker";
import { UserGuideBackendHost } from "@/features/user-guide/components/UserGuideBackendHost";
import { deriveGuideContext, shouldAutoStartGuide } from "@/features/user-guide/utils/guideContext";
import { cn } from "@/lib/cn";
import { ClientNavbar } from "./ClientNavbar";
import { ClientSupportWidget } from "@/features/support/components/ClientSupportWidget";
import { CustomerNavigationLayout } from "@/features/customer-portal/components/CustomerNavigationLayout";

export function ClientLayout({ children }: PropsWithChildren) {
  const location = useLocation();
  const { user } = useAuth();
  const showCustomerNavigation = Boolean(user && getProfileRoute(user) === "/customer/profile");
  const [sidebarState, setSidebarState] = useState<{ userId?: string; collapsed: boolean }>({ collapsed: false });
  const sidebarCollapsed = sidebarState.userId === user?.id && sidebarState.collapsed;
  const collapseCustomerSidebar = useCallback(() => {
    setSidebarState({ userId: user?.id, collapsed: true });
  }, [user?.id]);
  const onboardingNotice = isCustomerPreOnboarding(user) ? <aside role="status" className="tw-mx-auto tw-mb-4 tw-mt-5 tw-flex tw-max-w-7xl tw-flex-wrap tw-items-center tw-justify-between tw-gap-3 tw-rounded-vm-md tw-border tw-border-solid tw-border-amber-200 tw-bg-amber-50 tw-p-4 tw-text-sm tw-font-medium tw-leading-6 tw-text-amber-900">
    <span>Bạn vẫn có thể tìm bãi, xem bảng giá, hướng dẫn và liên hệ hỗ trợ. {user?.requiredAction === "WAIT_FOR_APPROVAL" ? "Hồ sơ đang chờ phê duyệt." : "Hoàn tất hồ sơ để đăng ký và sử dụng dịch vụ cá nhân."}</span>
    <Link className="tw-font-bold tw-text-vm-primary" to={getProfileRoute(user)}>{user?.requiredAction === "WAIT_FOR_APPROVAL" ? "Xem hồ sơ" : "Hoàn tất hồ sơ"}</Link>
  </aside> : null;
  const isCustomerPortal = location.pathname.startsWith("/customer");
  const guideContext = deriveGuideContext(location.pathname);
  const [announcementTickerVisible, setAnnouncementTickerVisible] = useState(false);

  const handleTickerVisibleChange = useCallback((visible: boolean) => {
    setAnnouncementTickerVisible(visible);
  }, []);

  const pageContent = <>{onboardingNotice}{children}</>;
  const content = showCustomerNavigation ? (
    <CustomerNavigationLayout
      collapsed={sidebarCollapsed}
      onToggle={() => setSidebarState({ userId: user?.id, collapsed: !sidebarCollapsed })}
    >
      {pageContent}
    </CustomerNavigationLayout>
  ) : pageContent;

  return (
    <div className="wrapper vm-client-shell" style={{ "--vm-customer-navigation-top": announcementTickerVisible ? "111px" : "72px" } as CSSProperties}>
      <ClientNavbar onPublicNavigate={showCustomerNavigation ? collapseCustomerSidebar : undefined} />
      <AdminAnnouncementTicker
        onVisibleChange={handleTickerVisibleChange}
        topClassName="tw-top-[72px]"
      />
      {guideContext.featureCode ? (
        <UserGuideBackendHost
          key={location.pathname}
          contextKey={guideContext.contextKey}
          featureCode={guideContext.featureCode}
          autoStartFirst={shouldAutoStartGuide(location.pathname)}
        >
          <div
            className={cn(
              "content-wrapper tw-transition-[padding] tw-duration-300",
              announcementTickerVisible && (isCustomerPortal ? "!tw-pt-[39px]" : "!tw-pt-10"),
            )}
          >
            {content}
          </div>
        </UserGuideBackendHost>
      ) : (
        <div
        className={cn(
          "content-wrapper tw-transition-[padding] tw-duration-300",
          announcementTickerVisible && (isCustomerPortal ? "!tw-pt-[39px]" : "!tw-pt-10"),
        )}
      >
        {content}
        </div>
      )}
      <ClientSupportWidget />
    </div>
  );
}
