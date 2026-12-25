import { useNavigate } from "react-router-dom";

import { canAccessCustomerRoute } from "@/app/routePermissions";
import { Button, Card } from "@/components/ui";
import { isAccessLoadingStatus, isResolvedAccessStatus } from "@/core/auth/accessState";
import { useAuth } from "@/core/auth/useAuth";
import { HelpSectionHeading, PublicHelpPage } from "@/features/customer-portal/components/PublicHelpPage";
import { openSupportWidget } from "@/features/support/supportWidgetEvents";
import { hasAnyPermission } from "@/shared/auth/permissions";
import { publicContactItems } from "./PortalShared";

const quickSupport = [
  ["fas fa-id-card", "Hỗ trợ mất thẻ", "Hướng dẫn khai báo và xử lý khi mất thẻ gửi xe."],
  ["far fa-calendar-alt", "Tư vấn vé tháng", "Tư vấn gói vé phù hợp và cách đăng ký nhanh chóng."],
  ["far fa-comment-dots", "Góp ý dịch vụ", "Chia sẻ ý kiến để CoParking phục vụ bạn tốt hơn."],
];

export function ContactPage() {
  const navigate = useNavigate();
  const { accessStatus, authenticationStatus, user } = useAuth();
  const isGuest = authenticationStatus === "unauthenticated" && !user;
  const supportLoading = authenticationStatus === "initializing"
    || authenticationStatus === "renewing"
    || Boolean(user && isAccessLoadingStatus(accessStatus));
  const hasResolvedAccount = Boolean(user && isResolvedAccessStatus(accessStatus));
  const canOpenCustomerSupport = hasResolvedAccount && canAccessCustomerRoute(user, "/customer/support");
  const canOpenSupportWidget = isGuest
    || (hasResolvedAccount && hasAnyPermission(user, ["SUPPORT_WIDGET_ACCESS_OWN"]));
  const canOpenSupport = canOpenCustomerSupport || canOpenSupportWidget;
  const address = publicContactItems.find((item) => item.title === "Địa chỉ")?.value ?? "";
  const mapUrl = `https://www.google.com/maps?q=${encodeURIComponent(address)}`;
  const supportSteps = canOpenCustomerSupport
    ? ["Mở trang Hỗ trợ của bạn", "Chọn “Tạo yêu cầu mới” và mô tả vấn đề", "Gửi yêu cầu và theo dõi tình trạng xử lý"]
    : ["Mở khung hỗ trợ ngay trên trang", "Chọn “Tạo phiếu hỗ trợ”", "Điền thông tin liên hệ, nội dung và gửi yêu cầu"];

  function handleOpenSupport() {
    if (canOpenCustomerSupport) {
      navigate("/customer/support");
    } else if (canOpenSupportWidget) {
      openSupportWidget();
    }
  }

  return (
    <PublicHelpPage title="Liên hệ với CoParking" description="Chọn kênh liên hệ phù hợp để được tư vấn và hỗ trợ trong quá trình sử dụng dịch vụ." eyebrow="Luôn sẵn sàng hỗ trợ" icon="far fa-comments">
      <div className="tw-grid tw-items-start tw-gap-6 lg:tw-grid-cols-2">
        <Card className="tw-p-5 sm:tw-p-7">
          <article>
            <HelpSectionHeading title="Thông tin liên hệ" description="Kết nối với đội ngũ CoParking qua các kênh dưới đây." icon="far fa-address-book" />
            <dl className="tw-m-0 tw-grid tw-gap-5">
              {publicContactItems.map((item) => {
                const href = item.title === "Hotline" ? `tel:${item.value}` : item.title === "Email" ? `mailto:${item.value}` : null;
                return (
                  <div className="tw-flex tw-items-start tw-gap-4" key={item.title}>
                    <span aria-hidden="true" className="tw-grid tw-h-11 tw-w-11 tw-flex-none tw-place-items-center tw-rounded-vm-lg tw-bg-brand-50 tw-text-lg tw-text-vm-primary"><i className={item.icon} /></span>
                    <div className="tw-min-w-0">
                      <dt className="tw-text-sm tw-font-semibold tw-uppercase tw-tracking-wide tw-text-vm-slate-500">{item.title}</dt>
                      <dd className="tw-m-0 tw-mt-1 tw-break-words tw-text-[1.0625rem] tw-font-semibold tw-leading-7 tw-text-vm-slate-900 sm:tw-text-lg">
                        {href ? <a className="tw-text-vm-primary hover:tw-text-vm-primary-hover" href={href}>{item.value}</a> : item.value}
                      </dd>
                      {item.note ? <p className="tw-m-0 tw-mt-1 tw-text-[0.9375rem] tw-leading-6 tw-text-vm-slate-500 sm:tw-text-base">{item.note}</p> : null}
                    </div>
                  </div>
                );
              })}
            </dl>
          </article>
        </Card>

        <Card className="tw-border-brand-100 tw-p-5 sm:tw-p-7">
          <article>
            <HelpSectionHeading title="Gửi yêu cầu hỗ trợ" description={user
              ? "Tạo yêu cầu và theo dõi tình trạng xử lý qua kênh hỗ trợ của bạn."
              : "Bạn có thể gửi yêu cầu hỗ trợ mà không cần đăng nhập."} icon="fas fa-headset" />
            {isGuest || canOpenCustomerSupport ? <ol className="tw-m-0 tw-mb-6 tw-grid tw-list-none tw-gap-4 tw-p-0">
              {supportSteps.map((step, index) => <li key={step} className="tw-flex tw-items-start tw-gap-3 tw-text-base tw-leading-7 sm:tw-text-[1.0625rem]">
                <span className="tw-grid tw-h-7 tw-w-7 tw-flex-none tw-place-items-center tw-rounded-full tw-bg-brand-50 tw-text-sm tw-font-bold tw-text-vm-primary">{index + 1}</span><span>{step}</span>
              </li>)}
            </ol> : null}
            <Button className="tw-w-full !tw-text-base sm:!tw-text-lg" size="lg" disabled={!canOpenSupport} loading={supportLoading} onClick={handleOpenSupport}>
              Gửi yêu cầu hỗ trợ<i className="fas fa-arrow-right tw-text-xs" aria-hidden="true" />
            </Button>
            {!canOpenSupport && !supportLoading ? <p role="status" className="tw-m-0 tw-mt-4 tw-text-base tw-leading-7 tw-text-vm-slate-500">Hiện chưa thể mở hỗ trợ trực tuyến cho phiên đăng nhập này. Bạn có thể gọi hotline hoặc gửi email theo thông tin bên cạnh.</p> : null}
            <div className="tw-mt-5 tw-flex tw-items-start tw-gap-3 tw-rounded-vm-md tw-bg-vm-slate-25 tw-p-4 tw-text-base tw-leading-7 tw-text-vm-slate-500">
              <i className="fas fa-info-circle tw-mt-1 tw-flex-none tw-text-vm-primary" aria-hidden="true" /><p className="tw-m-0">Nếu đang ở bãi và gặp lỗi vào/ra, hãy báo nhân viên tại bãi để được hỗ trợ trực tiếp.</p>
            </div>
          </article>
        </Card>
      </div>

      <section aria-labelledby="quick-support-title">
        <h2 id="quick-support-title" className="tw-m-0 tw-mb-4 tw-text-[1.375rem] tw-font-bold tw-text-vm-slate-900 sm:tw-text-2xl">Kênh hỗ trợ nhanh</h2>
        <div className="tw-grid tw-gap-4 md:tw-grid-cols-3">
          {quickSupport.map(([icon, title, text]) => (
            <Card key={title} className="tw-p-5">
              <article className="tw-flex tw-h-full tw-flex-col tw-items-start">
                <span aria-hidden="true" className="tw-mb-4 tw-grid tw-h-10 tw-w-10 tw-place-items-center tw-rounded-vm-md tw-bg-brand-50 tw-text-lg tw-text-vm-primary"><i className={icon} /></span>
                <h3 className="tw-m-0 tw-text-lg tw-font-bold tw-text-vm-slate-900">{title}</h3>
                <p className="tw-m-0 tw-mb-4 tw-mt-2 tw-text-base tw-leading-7 tw-text-vm-slate-500 sm:tw-text-[1.0625rem]">{text}</p>
                <a className="tw-mt-auto tw-inline-flex tw-min-h-[44px] tw-items-center tw-gap-2 tw-text-base tw-font-semibold tw-text-vm-primary hover:tw-text-vm-primary-hover" href="mailto:support@coparking.vn">Liên hệ qua email<i className="fas fa-arrow-right tw-text-xs" aria-hidden="true" /></a>
              </article>
            </Card>
          ))}
        </div>
      </section>

      <Card className="tw-overflow-hidden">
        <section aria-label="Vị trí trụ sở CoParking">
          <div className="tw-flex tw-flex-wrap tw-items-center tw-justify-between tw-gap-4 tw-p-5 sm:tw-px-7">
            <div className="tw-min-w-0"><h2 className="tw-m-0 tw-text-[1.375rem] tw-font-bold tw-text-vm-slate-900 sm:tw-text-2xl">Trụ sở CoParking</h2><p className="tw-m-0 tw-mt-2 tw-text-base tw-leading-7 tw-text-vm-slate-500">{address}</p></div>
            <a className="tw-inline-flex tw-min-h-[44px] tw-flex-none tw-items-center tw-gap-2 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-px-4 tw-text-base tw-font-semibold tw-text-vm-primary hover:tw-border-brand-200 hover:tw-no-underline" href={mapUrl} target="_blank" rel="noopener noreferrer">Mở Google Maps<i className="fas fa-external-link-alt tw-text-xs" aria-hidden="true" /></a>
          </div>
          <iframe className="tw-block tw-h-60 tw-w-full tw-border-0 sm:tw-h-72" title="Bản đồ trụ sở CoParking" src={`${mapUrl}&output=embed`} loading="lazy" referrerPolicy="no-referrer-when-downgrade" />
        </section>
      </Card>
    </PublicHelpPage>
  );
}
