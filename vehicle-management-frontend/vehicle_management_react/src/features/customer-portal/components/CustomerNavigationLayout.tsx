import { Link, useLocation } from "react-router-dom";
import type { PropsWithChildren } from "react";

import { canAccessCustomerRoute, canAccessRestrictedCustomerSupportRoute, isCustomerPreOnboarding } from "@/app/routePermissions";
import { useAuth } from "@/core/auth/useAuth";
import { CustomerMobileNav } from "./CustomerMobileNav";

const customerNavItems = [
  { label: "Tổng quan", to: "/customer/dashboard", icon: "fas fa-home" },
  { label: "Hồ sơ", to: "/customer/profile", icon: "far fa-user" },
  { label: "Xe của tôi", to: "/customer/vehicles", icon: "fas fa-motorcycle" },
  { label: "Vé tháng", to: "/customer/subscriptions", icon: "far fa-calendar-check" },
  { label: "Ví của tôi", to: "/customer/wallet", icon: "fas fa-wallet" },
  { label: "Lịch sử gửi xe", to: "/customer/parking-history", icon: "far fa-clock" },
  { label: "Hỗ trợ", to: "/customer/support", icon: "far fa-question-circle" },
];

/** Customer navigation is shown only inside the customer portal. */
export function CustomerNavigationLayout({ children }: PropsWithChildren) {
  const location = useLocation();
  const { user } = useAuth();
  const restricted = isCustomerPreOnboarding(user);
  const visibleNavItems = customerNavItems.filter((item) => canAccessCustomerRoute(user, item.to)
    && (!restricted || item.to === "/customer/profile" || canAccessRestrictedCustomerSupportRoute(user, item.to)));

  return (
    <div className="vm-customer-navigation-layout">
      <div className="vm-customer-body vm-customer-navigation-body">
        <aside className="vm-customer-sidebar vm-customer-navigation-sidebar" aria-label="Chức năng khách hàng">
          <div className="vm-customer-navigation-sticky">
            <nav id="vm-customer-sidebar-links" aria-label="Điều hướng khách hàng">
              {visibleNavItems.map((item) => {
                const active = location.pathname === item.to || location.pathname.startsWith(`${item.to}/`);
                return (
                  <Link aria-current={active ? "page" : undefined} className={`vm-customer-nav-item ${active ? "active" : ""}`} to={item.to} key={item.to}>
                    <i className={item.icon} aria-hidden="true" />
                    <span>{item.label}</span>
                  </Link>
                );
              })}
            </nav>
          </div>
        </aside>
        <div className="vm-customer-navigation-page">{children}</div>
      </div>
      <CustomerMobileNav />
    </div>
  );
}
