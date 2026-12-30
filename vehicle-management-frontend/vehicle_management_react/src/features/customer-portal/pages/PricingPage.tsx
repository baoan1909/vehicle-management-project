import { SelectMenu } from "@/shared/components/ui/SelectMenu";
import { useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";

import { useAuth } from "@/core/auth/useAuth";
import { useToast } from "@/components/ui";
import { ClientPage } from "@/shared/components/layout/ClientPage";
import { Modal } from "@/shared/components/ui/Modal";
import { getApplicationTimeZone, todayApplicationIsoDate } from "@/shared/time/applicationTime";
import {
  getPublicPricePlans,
  getPublicPriceRules,
  getPublicPricingTicketTypes,
  getPublicPricingVehicleTypes,
  type PricePlanApiResponse,
  type PriceRuleApiResponse,
  type TicketTypeApiResponse,
  type VehicleTypeApiResponse,
} from "@/features/pricing/api/pricingApi";
import {
  getPublicParkingLotDirectory,
  recordGeolocationOutcome,
  type PublicParkingLotDirectoryItem,
} from "@/features/parking/api/publicParkingApi";
import {
  getCustomerPortalVoucherBanners,
  type CustomerPortalVoucherBanner,
} from "@/features/customer-portal/api/customerPortalApi";
import {
  getMyFavoriteParkingLotIds,
  setMyFavoriteParkingLot,
} from "@/features/customer-portal/api/favoriteParkingLotApi";
import {
  clearFavoriteParkingLotIds,
  favoriteParkingLotStorageKey,
  readFavoriteParkingLotIds,
  writeFavoriteParkingLotIds,
} from "@/features/customer-portal/storage/favoriteParkingLots";
import { ParkingLotReviewsSection } from "@/features/parking-reviews";
import { UserGuideHelpButton } from "@/features/user-guide/components/UserGuideHelpButton";
import { useUserGuideActivation } from "@/features/user-guide/hooks/useUserGuideActivation";
import { createParkingLotCustomerConversation } from "@/features/support/api/chatApi";
import { hasAnyPermission } from "@/shared/auth/permissions";

import { PublicFooter } from "./PortalShared";

type PricingAudience = "VISITOR" | "CUSTOMER";
type PricingShineState = { direction: "enter" | "leave"; id: number; traveling: boolean };
type BrowserCoordinates = { latitude: number; longitude: number };

const trustItems = [
  { icon: "fas fa-shield-alt", title: "An toàn 24/7", description: "Hệ thống giám sát hiện đại" },
  { icon: "far fa-clipboard", title: "Quản lý minh bạch", description: "Lịch sử rõ ràng, dễ tra cứu" },
  { icon: "fas fa-headset", title: "Hỗ trợ nhanh", description: "Đội ngũ tận tâm, kịp thời" },
  { icon: "far fa-credit-card", title: "Thanh toán tiện lợi", description: "Nhiều phương thức thanh toán" },
];

type DisplayRule = PriceRuleApiResponse & {
  plan?: PricePlanApiResponse;
  ticketType?: TicketTypeApiResponse;
  vehicleType?: VehicleTypeApiResponse;
};

function distanceMeters(from: BrowserCoordinates, lot: PublicParkingLotDirectoryItem) {
  if (lot.latitude === null || lot.longitude === null) return null;
  const toRadians = (value: number) => value * Math.PI / 180;
  const earthRadiusMeters = 6_371_000;
  const latitudeDelta = toRadians(lot.latitude - from.latitude);
  const longitudeDelta = toRadians(lot.longitude - from.longitude);
  const latitude1 = toRadians(from.latitude);
  const latitude2 = toRadians(lot.latitude);
  const haversine = Math.sin(latitudeDelta / 2) ** 2
    + Math.cos(latitude1) * Math.cos(latitude2) * Math.sin(longitudeDelta / 2) ** 2;
  return Math.round(earthRadiusMeters * 2 * Math.atan2(Math.sqrt(haversine), Math.sqrt(1 - haversine)));
}

function formatDistance(value: number | null) {
  if (value === null) return "Chưa xác định";
  if (value < 1000) return `${value} m`;
  return `${(value / 1000).toFixed(value < 10_000 ? 1 : 0)} km`;
}

function parkingLotStatusMeta(status: PublicParkingLotDirectoryItem["status"]) {
  if (status === "ACTIVE") return { label: "Đang hoạt động", className: "tw-bg-emerald-100 tw-text-emerald-700" };
  if (status === "MAINTENANCE") return { label: "Đang bảo trì", className: "tw-bg-amber-100 tw-text-amber-700" };
  return { label: "Đang thiết lập", className: "tw-bg-blue-100 tw-text-blue-700" };
}

function normalizeSearchText(value: string) {
  return value
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase();
}

function vehicleIconClass(code?: string | null, name?: string | null) {
  const text = normalizeSearchText(`${code ?? ""} ${name ?? ""}`);
  if (text.includes("motor") || text.includes("moto") || text.includes("xe may")) return "fas fa-motorcycle";
  if (text.includes("bicycle") || text.includes("xe dap")) return "fas fa-bicycle";
  if (text.includes("truck") || text.includes("tai")) return "fas fa-truck";
  if (text.includes("car") || text.includes("oto") || text.includes("o to")) return "fas fa-car";
  return "fas fa-bus";
}

function vehicleDisplayOrder(vehicleType: VehicleTypeApiResponse) {
  const text = normalizeSearchText(`${vehicleType.code} ${vehicleType.name}`);
  if (text.includes("bicycle") || text.includes("xe dap")) return 0;
  if (text.includes("motor") || text.includes("moto") || text.includes("xe may")) return 1;
  if (text.includes("car") || text.includes("oto") || text.includes("o to")) return 2;
  if (text.includes("truck") || text.includes("tai")) return 3;
  return 4;
}

function formatCurrency(value: number | null) {
  if (value === null || Number.isNaN(value)) return "Chưa cấu hình";

  return new Intl.NumberFormat("vi-VN", {
    currency: "VND",
    maximumFractionDigits: 0,
    style: "currency",
  }).format(value);
}

function formatPriceRange(lot: PublicParkingLotDirectoryItem) {
  if (lot.minimumPrice === null || lot.maximumPrice === null) return "Chưa công bố giá";
  if (lot.minimumPrice === lot.maximumPrice) return formatCurrency(lot.minimumPrice);
  return `${formatCurrency(lot.minimumPrice)} - ${formatCurrency(lot.maximumPrice)}`;
}

function formatServedCount(value: number) {
  return new Intl.NumberFormat("vi-VN").format(value);
}

function formatDate(value: string | null) {
  if (!value) return "Không giới hạn";
  return new Intl.DateTimeFormat("vi-VN", { day: "2-digit", month: "2-digit", year: "numeric", timeZone: getApplicationTimeZone() }).format(new Date(value));
}

function durationLabel(durationDays?: number | null) {
  if (!durationDays) return null;
  if (durationDays === 365) return "/ năm";
  if (durationDays === 90) return "/ quý";
  if (durationDays === 30) return "/ tháng";
  if (durationDays % 30 === 0) return `/ ${durationDays / 30} tháng`;
  return `/ ${durationDays} ngày`;
}

function subscriptionUnitLabel(ticketType?: TicketTypeApiResponse) {
  const code = ticketType?.code?.trim().toUpperCase();

  if (code === "MONTHLY") return "/ tháng";
  if (code === "QUARTERLY") return "/ quý";
  if (code === "YEARLY") return "/ năm";
  if (code === "FREE") return durationLabel(ticketType?.durationDays) ?? "/ 6 tháng";
  return durationLabel(ticketType?.durationDays);
}

function unitLabel(audience: PricingAudience, unit: string | null, ticketType?: TicketTypeApiResponse) {
  if (audience === "CUSTOMER") {
    const subscriptionLabel = subscriptionUnitLabel(ticketType);
    if (subscriptionLabel) return subscriptionLabel;
  }

  const normalized = unit?.trim().toUpperCase();
  if (normalized === "MONTH") return "/ tháng";
  if (normalized === "QUARTER") return "/ quý";
  if (normalized === "YEAR") return "/ năm";
  if (normalized === "DAY") return "/ ngày";
  if (normalized === "HOUR") return "/ giờ";
  if (normalized === "TURN" || normalized === "SESSION") return "/ lượt";
  if (ticketType?.durationDays) return durationLabel(ticketType.durationDays) ?? "";
  return unit ? `/ ${unit.toLowerCase()}` : "";
}

function timeRange(rule: PriceRuleApiResponse) {
  if (rule.timeFrom && rule.timeTo) return `${rule.timeFrom} — ${rule.timeTo}`;
  if (rule.timeFrom) return `Từ ${rule.timeFrom}`;
  if (rule.timeTo) return `Đến ${rule.timeTo}`;
  return "Cả ngày";
}

function vehicleIcon(vehicleType?: VehicleTypeApiResponse) {
  return vehicleIconClass(vehicleType?.code, vehicleType?.name);
}

function VisitorPeriodIcon({ rule }: { rule: DisplayRule }) {
  const night = Boolean(rule.timeFrom && rule.timeFrom >= "18:00");

  return (
    <span className="tw-relative tw-grid tw-h-14 tw-w-14 tw-flex-none tw-place-items-center tw-rounded-full tw-bg-[linear-gradient(145deg,#f8faff,#edf4ff)] tw-text-vm-primary tw-shadow-[inset_0_0_0_1px_rgba(37,99,235,0.035)]" aria-hidden="true">
      {night ? (
        <svg className="tw-h-8 tw-w-8" fill="none" viewBox="0 0 32 32" xmlns="http://www.w3.org/2000/svg">
          <path d="M21.9 23.9A10 10 0 0 1 9.1 10.8 10.4 10.4 0 1 0 21.9 23.9Z" stroke="currentColor" strokeLinecap="round" strokeLinejoin="round" strokeWidth="1.8" />
          <path d="m22.5 7 .6 1.5 1.5.6-1.5.6-.6 1.5-.6-1.5-1.5-.6 1.5-.6.6-1.5Zm4.2 6.1.35.85.85.35-.85.35-.35.85-.35-.85-.85-.35.85-.35.35-.85Z" fill="currentColor" />
        </svg>
      ) : (
        <svg className="tw-h-8 tw-w-8" fill="none" viewBox="0 0 32 32" xmlns="http://www.w3.org/2000/svg">
          <circle cx="16" cy="16" r="5.25" stroke="currentColor" strokeWidth="1.8" />
          <path d="M16 3.5v3.25M16 25.25v3.25M3.5 16h3.25M25.25 16h3.25M7.15 7.15l2.3 2.3M22.55 22.55l2.3 2.3M24.85 7.15l-2.3 2.3M9.45 22.55l-2.3 2.3" stroke="currentColor" strokeLinecap="round" strokeWidth="1.8" />
        </svg>
      )}
    </span>
  );
}

function buildRules(
  audience: PricingAudience,
  plans: PricePlanApiResponse[],
  rules: PriceRuleApiResponse[],
  vehicleTypes: VehicleTypeApiResponse[],
  ticketTypes: TicketTypeApiResponse[],
) {
  const allowedPlans = plans.filter((plan) => plan.appliesTo === audience || plan.appliesTo === "ALL");
  const allowedPlanIds = new Set(allowedPlans.map((plan) => plan.pricePlanId));
  const planById = new Map(allowedPlans.map((plan) => [plan.pricePlanId, plan]));
  const vehicleById = new Map(vehicleTypes.map((vehicleType) => [vehicleType.vehicleTypeId, vehicleType]));
  const ticketById = new Map(ticketTypes.map((ticketType) => [ticketType.ticketTypeId, ticketType]));

  return rules
    .filter((rule) => Boolean(rule.pricePlanId && allowedPlanIds.has(rule.pricePlanId)))
    .map((rule) => ({
      ...rule,
      plan: rule.pricePlanId ? planById.get(rule.pricePlanId) : undefined,
      ticketType: rule.ticketTypeId ? ticketById.get(rule.ticketTypeId) : undefined,
      vehicleType: rule.vehicleTypeId ? vehicleById.get(rule.vehicleTypeId) : undefined,
    }))
    .sort((left, right) => (left.priority ?? 999) - (right.priority ?? 999) || left.ruleName.localeCompare(right.ruleName));
}

function PriceCard({ audience, featured = false, registrationDisabled = false, registrationParkingLotId, rule }: { audience: PricingAudience; featured?: boolean; registrationDisabled?: boolean; registrationParkingLotId?: string; rule: DisplayRule }) {
  const vehicleName = rule.vehicleType?.name ?? "Tất cả loại xe";
  const ticketName = rule.ticketType?.name ?? (audience === "VISITOR" ? "Khách vãng lai" : "Vé đăng ký");
  const subscription = audience === "CUSTOMER";
  const visitorDisplayName = rule.timeFrom
    ? rule.timeFrom >= "18:00" ? "Gửi xe ban đêm" : "Gửi xe ban ngày"
    : rule.ruleName || ticketName;
  const [cardActive, setCardActive] = useState(false);
  const [registerButtonActive, setRegisterButtonActive] = useState(false);
  const [cardShine, setCardShine] = useState<PricingShineState | null>(null);
  const shineIdRef = useRef(0);
  const shineTimeoutRef = useRef<number | null>(null);

  useEffect(() => () => {
    if (shineTimeoutRef.current) window.clearTimeout(shineTimeoutRef.current);
  }, []);

  function playCardShine(direction: PricingShineState["direction"]) {
    if (!subscription) return;
    if (shineTimeoutRef.current) window.clearTimeout(shineTimeoutRef.current);

    const id = shineIdRef.current + 1;
    shineIdRef.current = id;
    setCardShine({ direction, id, traveling: false });
    window.requestAnimationFrame(() => {
      window.requestAnimationFrame(() => setCardShine({ direction, id, traveling: true }));
    });
    shineTimeoutRef.current = window.setTimeout(() => {
      setCardShine((current) => (current?.id === id ? null : current));
    }, 1680);
  }

  function activateCard() {
    setCardActive(true);
    playCardShine("enter");
  }

  function deactivateCard() {
    setCardActive(false);
    playCardShine("leave");
  }

  if (subscription) {
    return (
      <div className="tw-relative" onBlur={deactivateCard} onFocus={activateCard} onPointerEnter={activateCard} onPointerLeave={deactivateCard} style={{ zIndex: cardActive ? 30 : undefined }}>
      <article className="tw-relative tw-isolate tw-min-h-[248px] tw-transform-gpu tw-overflow-hidden tw-rounded-[9px] tw-border-2 tw-border-solid tw-border-[#176cff] tw-bg-[radial-gradient(circle_at_0%_0%,rgba(106,172,255,0.25),transparent_31%),radial-gradient(circle_at_96%_7%,rgba(29,99,235,0.16),transparent_34%),linear-gradient(145deg,#08264d_0%,#04162f_66%,#03142c_100%)] tw-p-4 tw-text-white tw-shadow-[0_0_0_1px_rgba(54,129,255,0.2),0_18px_36px_rgba(5,27,64,0.28),inset_1px_1px_0_rgba(205,230,255,0.2)] tw-outline-none tw-transition-all tw-duration-300 tw-ease-out tw-will-change-transform focus-visible:tw-ring-2 focus-visible:tw-ring-brand-200 max-[420px]:tw-p-3.5" style={{ boxShadow: cardActive ? "0 20px 40px rgba(5,27,64,0.32), 0 0 0 1px rgba(54,129,255,0.28)" : undefined, transform: cardActive ? "translate3d(0, -11px, 0)" : "translate3d(0, 0, 0)" }} tabIndex={0}>
        <span aria-hidden="true" className="tw-pointer-events-none tw-absolute tw-inset-[1px] tw-rounded-[6px] tw-border tw-border-solid tw-border-white/[0.055]" />
        <span aria-hidden="true" className="tw-pointer-events-none tw-absolute -tw-left-[2px] -tw-top-[2px] tw-h-5 tw-w-5 tw-rounded-tl-[9px] tw-border-0 tw-border-l-2 tw-border-t-2 tw-border-solid tw-border-[#c6e3ff]" />
        <span
          key={cardShine?.id ?? "pricing-shine-idle"}
          aria-hidden="true"
          className="tw-pointer-events-none tw-absolute -tw-left-[34%] -tw-top-[128%] tw-z-[60] tw-h-[260%] tw-w-[28%] tw-opacity-0"
          data-pricing-shine="true"
          style={{
            background: "linear-gradient(90deg, transparent 0%, rgba(255,255,255,0.035) 28%, rgba(255,255,255,0.34) 50%, rgba(255,255,255,0.035) 72%, transparent 100%)",
            opacity: cardShine?.traveling ? 0.76 : 0,
            transform: cardShine?.direction === "leave"
              ? cardShine.traveling ? "translate3d(-110%, -8%, 0) rotate(32deg)" : "translate3d(590%, 8%, 0) rotate(32deg)"
              : cardShine?.traveling ? "translate3d(590%, 8%, 0) rotate(32deg)" : "translate3d(-110%, -8%, 0) rotate(32deg)",
            transition: cardShine?.traveling
              ? "transform 1.45s cubic-bezier(0.4, 0, 0.2, 1), opacity 160ms ease-out"
              : "transform 0ms linear, opacity 180ms ease-in",
          }}
        />
        {featured ? (
          <span className="tw-absolute tw-right-4 tw-top-4 tw-z-10 tw-inline-flex tw-items-center tw-gap-1.5 tw-rounded-vm-sm tw-border tw-border-solid tw-border-[#f0c977] tw-bg-[linear-gradient(135deg,#c28b37,#e3b45f)] tw-px-3 tw-py-1.5 tw-text-[0.68rem] tw-font-black tw-text-white tw-shadow-[0_8px_18px_rgba(184,135,60,0.28)]">
            <i className="far fa-star" /> Lựa chọn phổ biến
          </span>
        ) : null}
        <p className="tw-relative tw-m-0 tw-text-[0.65rem] tw-font-black tw-uppercase tw-tracking-[0.14em] tw-text-brand-200">Gói gửi xe theo chu kỳ</p>
        <h3 className="tw-relative tw-m-0 tw-mt-2 tw-pr-36 tw-text-[1rem] tw-font-black tw-text-white max-[480px]:tw-pr-0">{rule.ruleName || ticketName}</h3>
        <div className="tw-relative tw-mt-3 tw-flex tw-flex-wrap tw-items-baseline tw-gap-2">
          <strong className="tw-text-[clamp(1.9rem,9vw,2.45rem)] tw-font-black tw-leading-none tw-tracking-[-0.035em] tw-text-[#72a7ff]">{formatCurrency(rule.basePrice)}</strong>
          <span className="tw-text-[0.9rem] tw-font-bold tw-text-slate-300">{unitLabel(audience, rule.unit, rule.ticketType)}</span>
        </div>
        <div className="tw-relative tw-mt-3 tw-grid tw-grid-cols-3 tw-gap-3 tw-border-0 tw-border-t tw-border-solid tw-border-white/20 tw-pt-3 max-[480px]:tw-grid-cols-1">
          <span className="tw-flex tw-items-center tw-gap-2 tw-text-[0.7rem] tw-font-semibold tw-leading-4 tw-text-slate-100"><i className="fas fa-infinity tw-grid tw-h-9 tw-w-9 tw-flex-none tw-place-items-center tw-rounded-full tw-border tw-border-solid tw-border-white/25 tw-bg-white/[0.035] tw-text-brand-200" /> Ra vào không giới hạn</span>
          <span className="tw-flex tw-items-center tw-gap-2 tw-text-[0.7rem] tw-font-semibold tw-leading-4 tw-text-slate-100"><i className="far fa-id-card tw-grid tw-h-9 tw-w-9 tw-flex-none tw-place-items-center tw-rounded-full tw-border tw-border-solid tw-border-white/25 tw-bg-white/[0.035] tw-text-brand-200" /> Quản lý vé trực tuyến</span>
          <span className="tw-flex tw-items-center tw-gap-2 tw-text-[0.7rem] tw-font-semibold tw-leading-4 tw-text-slate-100"><i className="fas fa-headset tw-grid tw-h-9 tw-w-9 tw-flex-none tw-place-items-center tw-rounded-full tw-border tw-border-solid tw-border-white/25 tw-bg-white/[0.035] tw-text-brand-200" /> Hỗ trợ ưu tiên</span>
        </div>
        <Link
          data-user-guide-anchor="CUSTOMER.PRICING.REGISTER_ACTION"
          aria-disabled={registrationDisabled}
          className={`tw-relative tw-isolate tw-mt-3 tw-inline-flex tw-min-h-10 tw-w-full tw-items-center tw-justify-center tw-overflow-hidden tw-rounded-vm-md tw-px-4 tw-text-[0.86rem] tw-font-black tw-text-white tw-outline-none hover:tw-text-white hover:tw-no-underline focus-visible:tw-ring-2 focus-visible:tw-ring-white/80 ${registrationDisabled ? "tw-cursor-not-allowed tw-bg-slate-500 tw-opacity-75" : "tw-bg-[linear-gradient(90deg,#1557dd,#1875ff)] tw-shadow-[0_10px_22px_rgba(21,87,221,0.24)]"}`}
          onBlur={() => setRegisterButtonActive(false)}
          onFocus={() => setRegisterButtonActive(true)}
          onPointerEnter={() => setRegisterButtonActive(true)}
          onPointerLeave={() => setRegisterButtonActive(false)}
          onClick={(event) => { if (registrationDisabled) event.preventDefault(); }}
          tabIndex={registrationDisabled ? -1 : undefined}
          to={registrationDisabled ? "#pricing-rates" : `/customer/subscriptions?register=true${registrationParkingLotId ? `&parkingLotId=${encodeURIComponent(registrationParkingLotId)}` : ""}`}
        >
          <span className="tw-relative tw-z-10 tw-inline-flex tw-items-center tw-justify-center tw-gap-4">{registrationDisabled ? "Bãi chưa nhận đăng ký" : "Đăng ký vé"} <i className={registrationDisabled ? "fas fa-lock" : "fas fa-arrow-right"} /></span>
          <span
            aria-hidden="true"
            className="tw-absolute tw-inset-0 tw-z-20 tw-inline-flex tw-items-center tw-justify-center tw-gap-4 tw-bg-white tw-text-black motion-reduce:tw-transition-none"
            style={{
              clipPath: registerButtonActive ? "inset(0 0 0 0)" : "inset(0 0 0 100%)",
              transition: "clip-path 500ms ease-in-out",
            }}
          >
            {registrationDisabled ? "Bãi chưa nhận đăng ký" : "Đăng ký vé"} <i className={registrationDisabled ? "fas fa-lock" : "fas fa-arrow-right"} />
          </span>
        </Link>
      </article>
      </div>
    );
  }

  return (
    <div className="tw-relative" onBlur={deactivateCard} onFocus={activateCard} onPointerEnter={activateCard} onPointerLeave={deactivateCard} style={{ zIndex: cardActive ? 30 : undefined }}>
    <article className="tw-relative tw-flex tw-min-h-[206px] tw-transform-gpu tw-flex-col tw-overflow-hidden tw-rounded-[10px] tw-border tw-border-solid tw-border-[#dce6f5] tw-bg-white tw-p-5 tw-shadow-[0_14px_34px_rgba(42,75,122,0.09)] tw-outline-none tw-transition-all tw-duration-300 tw-ease-out tw-will-change-transform focus-visible:tw-ring-2 focus-visible:tw-ring-brand-200" style={{ borderColor: cardActive ? "#bfdbfe" : undefined, boxShadow: cardActive ? "0 18px 38px rgba(37,99,235,0.14)" : undefined, transform: cardActive ? "translate3d(0, -11px, 0)" : "translate3d(0, 0, 0)" }} tabIndex={0}>
      <div className="tw-flex tw-items-start tw-gap-4">
        <VisitorPeriodIcon rule={rule} />
        <div className="tw-min-w-0">
          <h3 className="tw-m-0 tw-text-[0.96rem] tw-font-black tw-leading-5 tw-text-vm-slate-900">{visitorDisplayName}</h3>
          <div className="tw-mt-3 tw-flex tw-items-baseline tw-gap-2">
            <strong className="tw-text-[1.9rem] tw-font-black tw-leading-none tw-tracking-[-0.025em] tw-text-vm-primary">{formatCurrency(rule.basePrice)}</strong>
            <span className="tw-text-[0.8rem] tw-font-bold tw-text-vm-slate-500">{unitLabel(audience, rule.unit, rule.ticketType)}</span>
          </div>
          <span className="tw-mt-3 tw-inline-flex tw-items-center tw-gap-2 tw-text-[0.74rem] tw-font-semibold tw-text-vm-slate-500"><i className="far fa-clock tw-text-brand-500" /> {timeRange(rule)}</span>
        </div>
      </div>

      <div className="tw-mt-auto tw-grid tw-grid-cols-[auto_minmax(0,1fr)] tw-items-center tw-gap-3 tw-border-0 tw-border-t tw-border-solid tw-border-vm-slate-100 tw-pt-3">
        <span className="tw-inline-flex tw-items-center tw-gap-2 tw-border-0 tw-border-r tw-border-solid tw-border-vm-slate-100 tw-pr-3 tw-text-[0.7rem] tw-font-semibold tw-text-vm-slate-700"><i className={`${vehicleIcon(rule.vehicleType)} tw-w-4 tw-text-brand-500`} /> {vehicleName}</span>
        {rule.lostCardFee ? <span className="tw-inline-flex tw-min-w-0 tw-items-center tw-gap-2 tw-text-[0.68rem] tw-font-semibold tw-text-vm-slate-700"><i className="far fa-credit-card tw-w-4 tw-flex-none tw-text-brand-500" /> <span className="tw-truncate">Phí mất thẻ {formatCurrency(rule.lostCardFee)}</span></span> : <span className="tw-text-[0.68rem] tw-font-semibold tw-text-vm-slate-500">Giá đã gồm phí dịch vụ</span>}
      </div>
    </article>
    </div>
  );
}

function ParkingLotCard({
  distance,
  favorite,
  favoritePending,
  lot,
  onToggleFavorite,
  voucher,
}: {
  distance: number | null;
  favorite: boolean;
  favoritePending: boolean;
  lot: PublicParkingLotDirectoryItem;
  onToggleFavorite: (parkingLotId: string) => void;
  voucher?: CustomerPortalVoucherBanner;
}) {
  const status = parkingLotStatusMeta(lot.status);
  return (
    <article className="tw-relative">
      <Link
        data-user-guide-anchor="CUSTOMER.PRICING.LOT_DETAIL_ACTION"
        className="tw-group tw-relative tw-flex tw-min-h-[340px] tw-w-full tw-flex-col tw-overflow-hidden tw-rounded-[14px] tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-p-0 tw-text-left tw-shadow-[0_14px_34px_rgba(31,66,116,0.09)] tw-transition hover:-tw-translate-y-1 hover:tw-text-inherit hover:tw-no-underline hover:tw-shadow-[0_20px_42px_rgba(31,66,116,0.15)] focus-visible:tw-outline-none focus-visible:tw-ring-2 focus-visible:tw-ring-vm-primary min-[480px]:tw-min-h-[360px]"
        to={`/pricing/${lot.parkingLotId}`}
      >
      <span className="tw-relative tw-flex tw-h-[116px] tw-w-full tw-items-end tw-overflow-hidden tw-bg-[#071b39] tw-p-3 min-[480px]:tw-h-[132px] min-[480px]:tw-p-4">
        <img alt="" aria-hidden="true" className="tw-absolute tw-inset-0 tw-h-full tw-w-full tw-object-cover tw-opacity-60 tw-transition tw-duration-300 group-hover:tw-scale-105" src="/assets/customer/pricing-hero-smart-parking.png" />
        <span aria-hidden="true" className="tw-absolute tw-inset-0 tw-bg-[linear-gradient(180deg,rgba(3,20,44,0.08),rgba(3,20,44,0.85))]" />
        <span aria-hidden="true" className="tw-absolute -tw-right-5 -tw-top-7 tw-h-28 tw-w-28 tw-rounded-full tw-border-[22px] tw-border-solid tw-border-white/10" />
        <span className="tw-relative tw-grid tw-h-11 tw-w-11 tw-place-items-center tw-rounded-[10px] tw-bg-white tw-text-xl tw-font-black tw-text-vm-primary tw-shadow-lg">P</span>
        <span className={`tw-relative tw-ml-auto tw-rounded-full tw-px-3 tw-py-1 tw-text-[0.68rem] tw-font-black ${status.className}`}>{status.label}</span>
      </span>
      <span className="tw-flex tw-min-h-0 tw-flex-1 tw-w-full tw-flex-col tw-p-3.5 min-[480px]:tw-p-4">
        <span className="tw-flex tw-items-start tw-justify-between tw-gap-3 max-[360px]:tw-flex-col">
          <span className="tw-min-w-0">
            <strong className="tw-block tw-truncate tw-text-[0.98rem] tw-font-black tw-text-vm-slate-900">{lot.name}</strong>
            <small className="tw-mt-1 tw-block tw-text-[0.66rem] tw-font-black tw-uppercase tw-tracking-[0.08em] tw-text-vm-primary">{lot.code}</small>
          </span>
          <span className="tw-flex-none tw-rounded-full tw-bg-brand-50 tw-px-2.5 tw-py-1 tw-text-[0.7rem] tw-font-black tw-text-vm-primary max-[360px]:tw-self-start"><i className="fas fa-location-arrow tw-mr-1" />{formatDistance(distance)}</span>
        </span>
        <span className="tw-mt-3 tw-line-clamp-2 tw-min-h-10 tw-text-[0.76rem] tw-font-semibold tw-leading-5 tw-text-vm-slate-500"><i className="fas fa-map-marker-alt tw-mr-2 tw-text-vm-primary" />{lot.addressDisplay || "Chưa cập nhật địa chỉ"}</span>
        <span className="tw-mt-3 tw-flex tw-items-center tw-justify-between tw-gap-3 tw-border-0 tw-border-t tw-border-solid tw-border-vm-slate-100 tw-pt-3">
          <span className="tw-text-[0.73rem] tw-font-bold tw-text-vm-slate-600">Chỗ trống hiện tại</span>
          <strong className={lot.status === "ACTIVE" ? "tw-text-[0.92rem] tw-font-black tw-text-emerald-600" : "tw-text-[0.78rem] tw-font-black tw-text-vm-slate-400"}>
            {lot.status === "ACTIVE" ? `${lot.visitorAvailable}/${lot.totalCapacity}` : "Chưa phục vụ"}
          </strong>
        </span>
        <span className="tw-mt-3 tw-block tw-text-[1.02rem] tw-font-black tw-text-[#e11d48]">{formatPriceRange(lot)}</span>
        <span className="tw-mt-2 tw-flex tw-items-center tw-justify-between tw-gap-2 tw-text-[0.72rem] tw-font-bold tw-text-vm-slate-500">
          <span><i className="fas fa-star tw-mr-1.5 tw-text-amber-400" />{lot.averageRating?.toFixed(1) ?? "—"} · {lot.reviewCount} đánh giá</span>
          <i className="fas fa-chevron-right tw-text-vm-primary tw-transition group-hover:tw-translate-x-1" />
        </span>
        <span className="tw-mt-1 tw-text-[0.7rem] tw-font-bold tw-text-vm-slate-500"><i className="fas fa-users tw-mr-1.5 tw-text-vm-primary" />Đã phục vụ {formatServedCount(lot.completedSessionCount)} lượt</span>
        {voucher ? (
          <span className="tw-mt-3 tw-truncate tw-rounded-md tw-bg-rose-50 tw-px-2.5 tw-py-2 tw-text-[0.7rem] tw-font-black tw-text-rose-600">
            <i className="fas fa-ticket-alt tw-mr-1.5" />{voucher.bannerTitle || voucher.code}
          </span>
        ) : null}
        <span className="tw-mt-3 tw-flex tw-flex-wrap tw-gap-1.5">
          {lot.vehicleTypes.length ? lot.vehicleTypes.map((vehicleType) => (
            <span className="tw-rounded-full tw-bg-vm-slate-50 tw-px-2.5 tw-py-1 tw-text-[0.66rem] tw-font-bold tw-text-vm-slate-600" key={vehicleType.vehicleTypeId}>
              <i className={`${vehicleIconClass(vehicleType.code, vehicleType.name)} tw-mr-1.5 tw-text-vm-primary`} />{vehicleType.name} · {vehicleType.acceptingNew === false
                ? vehicleType.serviceStatus === "REVIEW_REQUIRED" ? "Đang đối soát" : "Ngừng nhận mới"
                : vehicleType.visitorAvailable > 0 ? `Còn ${vehicleType.visitorAvailable}/${vehicleType.totalCapacity}` : "Hết chỗ"}
            </span>
          )) : <span className="tw-text-[0.68rem] tw-font-semibold tw-text-vm-slate-400">Chưa công bố loại phương tiện</span>}
        </span>
      </span>
      </Link>
      <button
        aria-label={favorite ? `Bỏ ${lot.name} khỏi danh sách yêu thích` : `Thêm ${lot.name} vào danh sách yêu thích`}
        aria-pressed={favorite}
        className={`tw-absolute tw-right-4 tw-top-4 tw-z-20 tw-grid tw-h-10 tw-w-10 tw-place-items-center tw-rounded-full tw-border tw-border-solid tw-shadow-[0_8px_20px_rgba(3,20,44,0.2)] tw-backdrop-blur-md tw-transition hover:tw-scale-105 focus-visible:tw-outline-none focus-visible:tw-ring-2 focus-visible:tw-ring-white disabled:tw-cursor-wait disabled:tw-opacity-70 ${favorite ? "tw-border-rose-200 tw-bg-rose-50 tw-text-rose-600" : "tw-border-white/60 tw-bg-slate-950/35 tw-text-white hover:tw-bg-white hover:tw-text-rose-500"}`}
        disabled={favoritePending}
        onClick={() => onToggleFavorite(lot.parkingLotId)}
        title={favorite ? "Bỏ khỏi bãi xe yêu thích" : "Thêm vào bãi xe yêu thích"}
        type="button"
      >
        <i className={favoritePending ? "fas fa-spinner fa-spin" : favorite ? "fas fa-heart" : "far fa-heart"} />
      </button>
    </article>
  );
}

function EmptyPricing({ label }: { label: string }) {
  return (
    <article className="tw-rounded-vm-lg tw-border tw-border-dashed tw-border-vm-slate-200 tw-bg-white tw-p-6 tw-text-center tw-shadow-vm-card">
      <i className="fas fa-tags tw-text-[1.6rem] tw-text-vm-primary" />
      <h3 className="tw-m-3 tw-text-[1.05rem] tw-font-black tw-text-vm-slate-900">{label}</h3>
      <p className="tw-m-0 tw-text-[0.88rem] tw-font-semibold tw-text-vm-slate-500">Chưa có quy tắc giá phù hợp trong bảng giá hiện hành.</p>
    </article>
  );
}

function PricingSectionHeading({ action, icon, title }: { action?: ReactNode; icon: string; subtitle?: string; title: string }) {
  return (
    <div className="tw-mb-4 tw-flex tw-min-h-10 tw-flex-wrap tw-items-center tw-justify-between tw-gap-3">
      <div className="tw-flex tw-items-center tw-gap-3">
        <span className="tw-grid tw-h-9 tw-w-9 tw-place-items-center tw-rounded-full tw-border tw-border-solid tw-border-brand-100 tw-bg-white tw-text-[1.05rem] tw-text-vm-primary tw-shadow-[0_6px_16px_rgba(37,99,235,0.08)]"><i className={icon} /></span>
        <h2 className="tw-m-0 tw-text-[1.12rem] tw-font-black tw-text-vm-slate-900">{title}</h2>
      </div>
      {action}
    </div>
  );
}

function VehicleFilterTabs({ options, selected, onChange }: { options: VehicleTypeApiResponse[]; selected: string; onChange: (value: string) => void }) {
  return (
    <div className="tw-relative tw-z-10 tw-mx-auto tw-flex tw-w-full tw-max-w-[720px] tw-overflow-x-auto tw-rounded-[10px] tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-p-2 tw-shadow-[0_15px_35px_rgba(31,66,116,0.15)] [scrollbar-width:none] [&::-webkit-scrollbar]:tw-hidden">
      <span className="tw-flex tw-flex-none tw-items-center tw-whitespace-nowrap tw-px-5 tw-text-[0.85rem] tw-font-bold tw-text-vm-slate-700 max-[640px]:tw-hidden">Chọn phương tiện</span>
      {options.map((option) => {
        const active = selected === option.vehicleTypeId;
        return (
          <button
            aria-selected={active}
            className={active ? "tw-flex tw-min-h-[52px] tw-min-w-[132px] tw-flex-none tw-items-center tw-justify-center tw-gap-3 tw-whitespace-nowrap tw-rounded-vm-md tw-border-0 tw-bg-[linear-gradient(135deg,#1557dd,#1875ff)] tw-px-3 tw-text-[0.9rem] tw-font-black tw-text-white tw-shadow-[0_10px_22px_rgba(37,99,235,0.28)] min-[641px]:tw-min-w-0 min-[641px]:tw-flex-1" : "tw-flex tw-min-h-[52px] tw-min-w-[132px] tw-flex-none tw-items-center tw-justify-center tw-gap-3 tw-whitespace-nowrap tw-rounded-vm-md tw-border-0 tw-border-l tw-border-solid tw-border-vm-slate-100 tw-bg-transparent tw-px-3 tw-text-[0.9rem] tw-font-black tw-text-vm-slate-700 tw-transition hover:tw-bg-brand-50 hover:tw-text-vm-primary min-[641px]:tw-min-w-0 min-[641px]:tw-flex-1"}
            key={option.vehicleTypeId}
            onClick={() => onChange(option.vehicleTypeId)}
            role="tab"
            type="button"
          >
            <i className={`${vehicleIconClass(option.code, option.name)} tw-w-6 tw-text-center tw-text-[1.25rem]`} /> {option.name}
          </button>
        );
      })}
    </div>
  );
}

export function PricingPage() {
  const { user } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();
  const { parkingLotId } = useParams<{ parkingLotId?: string }>();
  const detailMode = Boolean(parkingLotId);
  const [parkingLots, setParkingLots] = useState<PublicParkingLotDirectoryItem[]>([]);
  const selectedParkingLotId = parkingLotId ?? "";
  const [parkingLotKeyword, setParkingLotKeyword] = useState("");
  const favoriteOwnerId = user?.id ?? "anonymous";
  const [favoriteParkingLotIds, setFavoriteParkingLotIds] = useState<Set<string>>(new Set());
  const [pendingFavoriteParkingLotIds, setPendingFavoriteParkingLotIds] = useState<Set<string>>(new Set());
  const [favoriteOnly, setFavoriteOnly] = useState(false);
  const [vouchers, setVouchers] = useState<CustomerPortalVoucherBanner[]>([]);
  const [browserCoordinates, setBrowserCoordinates] = useState<BrowserCoordinates | null>(null);
  const [locationMessage, setLocationMessage] = useState("Đang xác định vị trí để sắp xếp bãi gần bạn...");
  const [directoryLoading, setDirectoryLoading] = useState(false);
  const [plans, setPlans] = useState<PricePlanApiResponse[]>([]);
  const [rules, setRules] = useState<PriceRuleApiResponse[]>([]);
  const [vehicleTypes, setVehicleTypes] = useState<VehicleTypeApiResponse[]>([]);
  const [ticketTypes, setTicketTypes] = useState<TicketTypeApiResponse[]>([]);
  const [selectedVehicleTypeId, setSelectedVehicleTypeId] = useState("");
  const [selectedTicketTypeId, setSelectedTicketTypeId] = useState("");
  const [showAllCustomerRules, setShowAllCustomerRules] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [openingPartnerChat, setOpeningPartnerChat] = useState(false);
  const canOpenPartnerChat = hasAnyPermission(user, ["CHAT_CONVERSATION_CREATE_OWN"])
    && hasAnyPermission(user, ["CHAT_CONVERSATION_READ_OWN"]);
  const pricingDiscoveryGuideEnabled = !detailMode
    && user?.role === "CUSTOMER"
    && !directoryLoading;
  const pricingDetailGuideEnabled = detailMode
    && user?.role === "CUSTOMER"
    && !directoryLoading
    && !loading
    && Boolean(selectedParkingLotId);

  useUserGuideActivation("CUSTOMER_PRICING_DISCOVERY", pricingDiscoveryGuideEnabled);
  useUserGuideActivation("CUSTOMER_PRICING_DETAIL", pricingDetailGuideEnabled);

  async function handleOpenPartnerChat() {
    if (!selectedParkingLotId || openingPartnerChat || !canOpenPartnerChat) return;
    setOpeningPartnerChat(true);
    try {
      const response = await createParkingLotCustomerConversation(selectedParkingLotId);
      navigate(`/customer/support/chat?conversationId=${encodeURIComponent(response.data.conversationId)}`);
    } catch (requestError) {
      toast.error(requestError instanceof Error ? requestError.message : "Không thể mở hội thoại với đối tác.");
    } finally {
      setOpeningPartnerChat(false);
    }
  }

  useEffect(() => {
    let ignore = false;

    async function loadDirectory() {
      setDirectoryLoading(true);
      setError("");
      try {
        const [response, voucherBanners] = await Promise.all([
          getPublicParkingLotDirectory(),
          getCustomerPortalVoucherBanners().catch(() => []),
        ]);
        if (ignore) return;
        const lots = (response.data ?? []).filter((lot) => lot.status === "ACTIVE");
        setParkingLots(lots);
        setVouchers(voucherBanners);
      } catch (requestError) {
        if (ignore) return;
        setError(requestError instanceof Error ? requestError.message : "Không thể tải danh sách bãi xe.");
      } finally {
        if (!ignore) setDirectoryLoading(false);
      }
    }

    void loadDirectory();
    return () => { ignore = true; };
  }, []);

  useEffect(() => {
    if (!detailMode || !selectedParkingLotId) return;
    let ignore = false;
    getCustomerPortalVoucherBanners(selectedParkingLotId)
      .then((items) => { if (!ignore) setVouchers(items); })
      .catch(() => { if (!ignore) setVouchers([]); });
    return () => { ignore = true; };
  }, [detailMode, selectedParkingLotId]);

  const canPersistFavorites = user?.customerStatus === "ACTIVE"
    && user?.customerApprovalStatus === "APPROVED";

  useEffect(() => {
    let ignore = false;
    const key = favoriteParkingLotStorageKey(favoriteOwnerId);
    const refreshFavorites = () => setFavoriteParkingLotIds(readFavoriteParkingLotIds(favoriteOwnerId));
    const handleStorage = (event: StorageEvent) => {
      if (event.key === key) refreshFavorites();
    };

    if (canPersistFavorites && user) {
      const authenticatedCustomerId = user.id;
      async function loadPersistentFavorites() {
        const localFavorites = new Set([
          ...readFavoriteParkingLotIds("anonymous"),
          ...readFavoriteParkingLotIds(authenticatedCustomerId),
        ]);
        try {
          const serverFavorites = await getMyFavoriteParkingLotIds();
          const importedFavorites = new Set<string>();
          const pendingImports = new Set<string>();
          if (localFavorites.size) {
            const importResults = await Promise.allSettled([...localFavorites].map((parkingLotIdToImport) => (
              setMyFavoriteParkingLot(parkingLotIdToImport, true)
            )));
            [...localFavorites].forEach((parkingLotIdToImport, index) => {
              if (importResults[index]?.status === "fulfilled") {
                importedFavorites.add(parkingLotIdToImport);
              } else {
                pendingImports.add(parkingLotIdToImport);
              }
            });
          }
          if (ignore) return;
          setFavoriteParkingLotIds(new Set([...serverFavorites, ...importedFavorites, ...pendingImports]));
          clearFavoriteParkingLotIds("anonymous");
          clearFavoriteParkingLotIds(authenticatedCustomerId);
          if (pendingImports.size) {
            writeFavoriteParkingLotIds(authenticatedCustomerId, pendingImports);
            toast.warning(
              "Một số bãi yêu thích cũ sẽ được đồng bộ lại trong lần truy cập sau.",
              "Đồng bộ yêu thích chưa hoàn tất",
            );
          }
        } catch {
          if (ignore) return;
          setFavoriteParkingLotIds(localFavorites);
          toast.warning(
            "Danh sách yêu thích đang dùng dữ liệu tạm trên thiết bị này.",
            "Chưa đồng bộ được bãi yêu thích",
          );
        }
      }

      void loadPersistentFavorites();
      return () => { ignore = true; };
    }

    refreshFavorites();
    window.addEventListener("storage", handleStorage);
    return () => {
      ignore = true;
      window.removeEventListener("storage", handleStorage);
    };
  }, [canPersistFavorites, favoriteOwnerId, toast, user]);

  useEffect(() => {
    if (!navigator.geolocation) {
      setLocationMessage("Trình duyệt không hỗ trợ GPS; bãi đang hoạt động được ưu tiên trước.");
      void recordGeolocationOutcome("UNSUPPORTED").catch(() => undefined);
      return;
    }
    if (!window.isSecureContext && window.location.hostname !== "localhost") {
      setLocationMessage("GPS cần HTTPS; bãi đang hoạt động được ưu tiên trước.");
      void recordGeolocationOutcome("INSECURE_CONTEXT").catch(() => undefined);
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (position) => {
        setBrowserCoordinates({ latitude: position.coords.latitude, longitude: position.coords.longitude });
        setLocationMessage("Đã sắp xếp theo khoảng cách từ vị trí hiện tại của bạn.");
        void recordGeolocationOutcome("GRANTED").catch(() => undefined);
      },
      (geolocationError) => {
        const outcome = geolocationError.code === geolocationError.PERMISSION_DENIED
          ? "DENIED"
          : geolocationError.code === geolocationError.TIMEOUT ? "TIMEOUT" : "UNAVAILABLE";
        setLocationMessage("Chưa có quyền GPS; bạn vẫn có thể xem và chọn bãi theo danh sách.");
        void recordGeolocationOutcome(outcome).catch(() => undefined);
      },
      { enableHighAccuracy: false, maximumAge: 300_000, timeout: 8_000 },
    );
  }, []);

  useEffect(() => {
    let ignore = false;
    if (!detailMode || !selectedParkingLotId) {
      setPlans([]);
      setRules([]);
      setVehicleTypes([]);
      setTicketTypes([]);
      return undefined;
    }

    async function loadPricing() {
      setLoading(true);
      setError("");
      try {
        const [planResponse, ruleResponse, vehicleTypeResponse, ticketTypeResponse] = await Promise.all([
          getPublicPricePlans({ effectiveDate: todayApplicationIsoDate(), isActive: true, parkingLotId: selectedParkingLotId }),
          getPublicPriceRules({ isActive: true, parkingLotId: selectedParkingLotId }),
          getPublicPricingVehicleTypes(selectedParkingLotId),
          getPublicPricingTicketTypes(selectedParkingLotId),
        ]);
        if (ignore) return;
        setPlans(planResponse.data ?? []);
        setRules(ruleResponse.data ?? []);
        setVehicleTypes(vehicleTypeResponse.data ?? []);
        setTicketTypes(ticketTypeResponse.data ?? []);
      } catch (requestError) {
        if (ignore) return;
        setPlans([]);
        setRules([]);
        setVehicleTypes([]);
        setTicketTypes([]);
        setError(requestError instanceof Error ? requestError.message : "Không thể tải bảng giá của bãi xe.");
      } finally {
        if (!ignore) setLoading(false);
      }
    }

    void loadPricing();
    return () => { ignore = true; };
  }, [detailMode, selectedParkingLotId]);

  const selectedParkingLot = parkingLots.find((lot) => lot.parkingLotId === selectedParkingLotId);

  useEffect(() => {
    if (!selectedParkingLot || !["#parking-reviews", "#write-review"].includes(window.location.hash)) return;
    const frameId = window.requestAnimationFrame(() => {
      document.getElementById("parking-reviews")?.scrollIntoView({ behavior: "smooth", block: "start" });
    });
    return () => window.cancelAnimationFrame(frameId);
  }, [selectedParkingLot]);
  const sortedParkingLots = useMemo(() => {
    const keyword = normalizeSearchText(parkingLotKeyword.trim());
    return parkingLots
      .filter((lot) => lot.status === "ACTIVE")
      .filter((lot) => !favoriteOnly || favoriteParkingLotIds.has(lot.parkingLotId))
      .filter((lot) => !keyword || normalizeSearchText(`${lot.name} ${lot.code} ${lot.addressDisplay ?? ""}`).includes(keyword))
      .map((lot) => ({ lot, distance: browserCoordinates ? distanceMeters(browserCoordinates, lot) : null }))
      .sort((left, right) => {
        if (left.distance !== null && right.distance !== null) return left.distance - right.distance;
        if (left.distance !== null) return -1;
        if (right.distance !== null) return 1;
        return left.lot.name.localeCompare(right.lot.name, "vi");
      });
  }, [browserCoordinates, favoriteOnly, favoriteParkingLotIds, parkingLotKeyword, parkingLots]);

  const availableVehicleTypes = useMemo(
    () => [...vehicleTypes].sort((left, right) => (
      vehicleDisplayOrder(left) - vehicleDisplayOrder(right)
      || left.name.localeCompare(right.name, "vi")
    )),
    [vehicleTypes],
  );

  useEffect(() => {
    if (!availableVehicleTypes.length) {
      setSelectedVehicleTypeId("");
      return;
    }
    const defaultVehicleType = availableVehicleTypes.find((option) => {
      const text = normalizeSearchText(`${option.code} ${option.name}`);
      return text.includes("motor") || text.includes("moto") || text.includes("xe may");
    }) ?? availableVehicleTypes[0];
    if (!availableVehicleTypes.some((option) => option.vehicleTypeId === selectedVehicleTypeId)) {
      setSelectedVehicleTypeId(defaultVehicleType.vehicleTypeId);
    }
  }, [availableVehicleTypes, selectedVehicleTypeId]);

  const visitorRules = useMemo(() => buildRules("VISITOR", plans, rules, vehicleTypes, ticketTypes), [plans, rules, ticketTypes, vehicleTypes]);
  const customerRules = useMemo(() => buildRules("CUSTOMER", plans, rules, vehicleTypes, ticketTypes), [plans, rules, ticketTypes, vehicleTypes]);
  const filteredVisitorRules = useMemo(
    () => {
      const matchingRules = visitorRules.filter((rule) => rule.vehicleTypeId === selectedVehicleTypeId);
      const dayRules = matchingRules.filter((rule) => !rule.timeFrom || rule.timeFrom < "18:00");
      const nightRules = matchingRules.filter((rule) => Boolean(rule.timeFrom && rule.timeFrom >= "18:00"));
      const orderedRules = [];

      if (dayRules[0]) orderedRules.push(dayRules[0]);
      if (nightRules[0]) orderedRules.push(nightRules[0]);
      orderedRules.push(...dayRules.slice(1), ...nightRules.slice(1));
      return orderedRules;
    },
    [selectedVehicleTypeId, visitorRules],
  );
  const vehicleCustomerRules = useMemo(
    () => customerRules
      .filter((rule) => rule.vehicleTypeId === selectedVehicleTypeId)
      .sort((left, right) => (
        (left.ticketType?.durationDays ?? Number.MAX_SAFE_INTEGER) - (right.ticketType?.durationDays ?? Number.MAX_SAFE_INTEGER)
        || (left.basePrice ?? Number.MAX_SAFE_INTEGER) - (right.basePrice ?? Number.MAX_SAFE_INTEGER)
      )),
    [customerRules, selectedVehicleTypeId],
  );
  const availableCustomerTicketTypes = useMemo(() => {
    const uniqueTicketTypes = new Map<string, TicketTypeApiResponse>();
    vehicleCustomerRules.forEach((rule) => {
      if (rule.ticketType) uniqueTicketTypes.set(rule.ticketType.ticketTypeId, rule.ticketType);
    });
    return [...uniqueTicketTypes.values()].sort((left, right) => (
      (left.durationDays ?? Number.MAX_SAFE_INTEGER) - (right.durationDays ?? Number.MAX_SAFE_INTEGER)
      || left.name.localeCompare(right.name, "vi")
    ));
  }, [vehicleCustomerRules]);
  const filteredCustomerRules = useMemo(
    () => vehicleCustomerRules.filter((rule) => !selectedTicketTypeId || rule.ticketTypeId === selectedTicketTypeId),
    [selectedTicketTypeId, vehicleCustomerRules],
  );

  useEffect(() => {
    if (!availableCustomerTicketTypes.length) {
      setSelectedTicketTypeId("");
      return;
    }
    const monthlyTicketType = availableCustomerTicketTypes.find((ticketType) => {
      const text = normalizeSearchText(`${ticketType.code} ${ticketType.name}`);
      return ticketType.durationDays === 30 || text.includes("monthly") || text.includes("ve thang");
    }) ?? availableCustomerTicketTypes[0];
    if (!availableCustomerTicketTypes.some((ticketType) => ticketType.ticketTypeId === selectedTicketTypeId)) {
      setSelectedTicketTypeId(monthlyTicketType.ticketTypeId);
    }
  }, [availableCustomerTicketTypes, selectedTicketTypeId]);
  const planStartLabel = plans.length ? `Áp dụng từ ${formatDate(plans[0]?.effectiveFrom ?? null)}` : "Theo bảng giá đang hiệu lực";
  const selectedVehicleLabel = availableVehicleTypes.find((type) => type.vehicleTypeId === selectedVehicleTypeId)?.name ?? "Loại xe";

  function handleVehicleFilterChange(value: string) {
    setSelectedVehicleTypeId(value);
    setShowAllCustomerRules(false);
  }

  async function toggleFavoriteParkingLot(parkingLotIdToToggle: string) {
    if (pendingFavoriteParkingLotIds.has(parkingLotIdToToggle)) return;

    const wasFavorite = favoriteParkingLotIds.has(parkingLotIdToToggle);
    const nextFavorite = !wasFavorite;
    setFavoriteParkingLotIds((currentIds) => {
      const nextIds = new Set(currentIds);
      if (nextFavorite) nextIds.add(parkingLotIdToToggle);
      else nextIds.delete(parkingLotIdToToggle);
      return nextIds;
    });

    if (!canPersistFavorites) {
      const nextIds = new Set(favoriteParkingLotIds);
      if (nextFavorite) nextIds.add(parkingLotIdToToggle);
      else nextIds.delete(parkingLotIdToToggle);
      writeFavoriteParkingLotIds(favoriteOwnerId, nextIds);
      if (!user) {
        toast.info(
          "Bãi yêu thích đang được lưu trên thiết bị. Đăng nhập để đồng bộ giữa các thiết bị.",
          "Đã cập nhật yêu thích",
        );
      }
      return;
    }

    setPendingFavoriteParkingLotIds((currentIds) => new Set(currentIds).add(parkingLotIdToToggle));
    try {
      await setMyFavoriteParkingLot(parkingLotIdToToggle, nextFavorite);
    } catch (requestError) {
      setFavoriteParkingLotIds((currentIds) => {
        const restoredIds = new Set(currentIds);
        if (wasFavorite) restoredIds.add(parkingLotIdToToggle);
        else restoredIds.delete(parkingLotIdToToggle);
        return restoredIds;
      });
      toast.error(
        requestError instanceof Error ? requestError.message : "Không thể cập nhật bãi xe yêu thích.",
        "Cập nhật yêu thích thất bại",
      );
    } finally {
      setPendingFavoriteParkingLotIds((currentIds) => {
        const nextIds = new Set(currentIds);
        nextIds.delete(parkingLotIdToToggle);
        return nextIds;
      });
    }
  }

  return (
    <ClientPage>
      <div className="tw-overflow-x-hidden tw-bg-[#f7faff] tw-pb-8 min-[768px]:tw-pb-10">
        <main className="tw-mx-auto tw-w-full tw-max-w-[1600px] tw-px-3 tw-pt-3 min-[480px]:tw-px-4 min-[480px]:tw-pt-5 min-[992px]:tw-px-9 min-[992px]:tw-pt-8">
          <section className="tw-relative tw-min-h-[330px] tw-overflow-hidden tw-rounded-[10px] tw-bg-[#061a36] tw-shadow-[0_24px_60px_rgba(5,27,64,0.2)] min-[768px]:tw-min-h-[382px]">
            <img className="tw-absolute tw-bottom-0 tw-right-0 tw-top-0 tw-h-full tw-w-[72%] tw-object-cover tw-object-[50%_38%] max-[767px]:tw-w-full max-[767px]:tw-opacity-55" src="/assets/customer/pricing-hero-smart-parking.png" alt="Bãi xe thông minh CoParking về đêm" decoding="async" fetchPriority="high" />
            <div className="tw-absolute tw-inset-0 tw-bg-[linear-gradient(90deg,rgba(5,22,47,0.99)_0%,rgba(5,22,47,0.94)_29%,rgba(5,22,47,0.6)_42%,rgba(5,22,47,0.08)_64%,rgba(5,22,47,0.05)_100%)]" />
            <div className="tw-relative tw-z-10 tw-flex tw-min-h-[330px] tw-max-w-[720px] tw-flex-col tw-justify-center tw-p-5 min-[480px]:tw-p-7 min-[768px]:tw-min-h-[382px] min-[768px]:tw-justify-start min-[768px]:tw-px-[70px] min-[768px]:tw-pt-[51px]">
              <h1 className="tw-m-0 tw-max-w-[600px] tw-font-[Cambria] !tw-text-[4.1rem] tw-font-bold tw-leading-[1.02] tw-text-white max-[1200px]:!tw-text-[3.65rem] max-[768px]:!tw-text-[3rem] max-[480px]:!tw-text-[2.1rem]">Bảng giá gửi xe <span className="tw-block tw-text-[#176fff]">minh bạch</span></h1>
              <p className="tw-m-0 tw-mt-4 tw-max-w-[480px] tw-text-[1.05rem] tw-font-semibold tw-leading-7 tw-text-brand-100">Chọn gói phù hợp. Quản lý hành trình an tâm.</p>
              <UserGuideHelpButton
                className="tw-mt-4 !tw-text-white hover:!tw-text-blue-100"
                enabled={detailMode ? pricingDetailGuideEnabled : pricingDiscoveryGuideEnabled}
                guideCode={detailMode ? "CUSTOMER_PRICING_DETAIL" : "CUSTOMER_PRICING_DISCOVERY"}
              />
              <div className="tw-mt-6 tw-flex tw-flex-wrap tw-items-center tw-gap-4 min-[768px]:tw-mt-7 min-[768px]:tw-gap-7 max-[420px]:tw-w-full">
                <a className="tw-inline-flex tw-min-h-[50px] tw-min-w-[198px] tw-items-center tw-justify-center tw-gap-5 tw-rounded-vm-md tw-bg-[linear-gradient(135deg,#1557dd,#1875ff)] tw-px-5 tw-text-[0.9rem] tw-font-black tw-text-white tw-shadow-[0_10px_22px_rgba(21,87,221,0.28)] tw-transition hover:tw-bg-vm-primary-hover hover:tw-text-white hover:tw-no-underline max-[420px]:tw-w-full" href="#pricing-rates">Xem bảng giá <i className="fas fa-arrow-right" /></a>
                {selectedParkingLot ? <a className="tw-inline-flex tw-min-h-[46px] tw-items-center tw-justify-center tw-gap-4 tw-border-0 tw-border-b-2 tw-border-solid tw-border-[#c89b55] tw-px-0 tw-text-[0.9rem] tw-font-black tw-text-white hover:tw-text-brand-100 hover:tw-no-underline max-[420px]:tw-w-full" href="#parking-reviews" onClick={(event) => { event.preventDefault(); window.history.replaceState(null, "", "#parking-reviews"); const section = document.getElementById("parking-reviews"); section?.scrollIntoView({ behavior: "smooth", block: "start" }); section?.focus({ preventScroll: true }); }}>Xem đánh giá <i className="fas fa-chevron-down tw-text-[0.72rem] tw-text-[#d5ae6a]" /></a> : null}
              </div>
            </div>
            <aside className="tw-absolute tw-right-8 tw-top-[68px] tw-z-10 tw-hidden tw-min-h-[72px] tw-w-[232px] tw-grid-cols-[38px_1fr] tw-items-center tw-gap-3 tw-rounded-[9px] tw-border tw-border-solid tw-border-white/35 tw-bg-[linear-gradient(120deg,rgba(10,31,59,0.9),rgba(8,25,49,0.82))] tw-px-4 tw-py-2.5 tw-text-white tw-shadow-[0_14px_30px_rgba(0,0,0,0.25),inset_0_1px_0_rgba(255,255,255,0.12)] tw-backdrop-blur-[18px] min-[900px]:tw-grid">
              <span className="tw-grid tw-h-9 tw-w-9 tw-place-items-center tw-text-[1.45rem] tw-text-white"><i className="far fa-calendar-alt" /></span>
              <span className="tw-min-w-0"><strong className="tw-block tw-text-[0.78rem] tw-font-black">Bảng giá hiện hành</strong><small className="tw-mt-1 tw-block tw-whitespace-nowrap tw-text-[0.71rem] tw-font-semibold tw-text-slate-200">{loading ? "Đang tải dữ liệu..." : planStartLabel}</small></span>
            </aside>
          </section>

          {!detailMode ? <section data-user-guide-anchor="CUSTOMER.PRICING.LOT_LIST" className="tw-mx-auto tw-max-w-[1480px] tw-py-7 min-[768px]:tw-py-10" id="pricing-rates">
            <div className="tw-mb-6 tw-flex tw-flex-wrap tw-items-end tw-justify-between tw-gap-4 max-[639px]:tw-items-stretch">
              <div>
                <p className="tw-m-0 tw-text-[0.72rem] tw-font-black tw-uppercase tw-tracking-[0.15em] tw-text-vm-primary">Chọn bãi xe</p>
                <h2 className="tw-m-0 tw-mt-2 tw-font-[Cambria] tw-text-[clamp(1.8rem,2.8vw,2.5rem)] tw-font-bold tw-text-vm-slate-900">Bảng giá theo từng bãi</h2>
                <p data-user-guide-anchor="CUSTOMER.PRICING.LOCATION_SORT" className="tw-m-0 tw-mt-2 tw-text-[0.82rem] tw-font-semibold tw-text-vm-slate-500"><i className="fas fa-location-arrow tw-mr-2 tw-text-vm-primary" />{locationMessage}</p>
              </div>
              <div className="tw-flex tw-w-full tw-flex-wrap tw-items-center tw-justify-end tw-gap-3 max-[639px]:tw-flex-col max-[639px]:tw-items-stretch min-[900px]:tw-w-auto">
                <button
                  data-user-guide-anchor="CUSTOMER.PRICING.FAVORITE_FILTER"
                  aria-pressed={favoriteOnly}
                  className={favoriteOnly ? "tw-flex tw-h-12 tw-items-center tw-justify-center tw-gap-2 tw-rounded-[10px] tw-border tw-border-solid tw-border-rose-200 tw-bg-rose-50 tw-px-4 tw-text-[0.8rem] tw-font-black tw-text-rose-600 tw-shadow-[0_8px_22px_rgba(225,29,72,0.08)]" : "tw-flex tw-h-12 tw-items-center tw-justify-center tw-gap-2 tw-rounded-[10px] tw-border tw-border-solid tw-border-vm-slate-200 tw-bg-white tw-px-4 tw-text-[0.8rem] tw-font-black tw-text-vm-slate-600 tw-shadow-[0_8px_22px_rgba(31,66,116,0.07)] hover:tw-border-rose-200 hover:tw-text-rose-600"}
                  onClick={() => setFavoriteOnly((currentValue) => !currentValue)}
                  type="button"
                >
                  <i className={favoriteOnly ? "fas fa-heart" : "far fa-heart"} />
                  Bãi yêu thích
                  <span className="tw-rounded-full tw-bg-white tw-px-2 tw-py-0.5 tw-text-[0.68rem] tw-shadow-sm">{parkingLots.filter((lot) => favoriteParkingLotIds.has(lot.parkingLotId)).length}</span>
                </button>
                <label data-user-guide-anchor="CUSTOMER.PRICING.LOT_SEARCH" className="tw-flex tw-h-12 tw-w-full tw-max-w-[390px] tw-items-center tw-gap-3 tw-rounded-[10px] tw-border tw-border-solid tw-border-vm-slate-200 tw-bg-white tw-px-4 tw-shadow-[0_8px_22px_rgba(31,66,116,0.07)] max-[639px]:tw-max-w-none">
                  <i className="fas fa-search tw-text-vm-primary" />
                  <input className="tw-min-w-0 tw-flex-1 tw-border-0 tw-bg-transparent tw-text-[0.84rem] tw-font-semibold tw-text-vm-slate-800 tw-outline-none" onChange={(event) => setParkingLotKeyword(event.target.value)} placeholder="Tìm tên, mã hoặc địa chỉ bãi..." type="search" value={parkingLotKeyword} />
                </label>
              </div>
            </div>
            {directoryLoading ? (
              <div className="tw-grid tw-gap-5 min-[640px]:tw-grid-cols-2 min-[1100px]:tw-grid-cols-4">
                {[0, 1, 2, 3].map((item) => <div className="tw-h-[340px] tw-animate-pulse tw-rounded-[14px] tw-bg-vm-slate-100" key={item} />)}
              </div>
            ) : error ? (
              <div className="tw-rounded-[14px] tw-border tw-border-solid tw-border-red-200 tw-bg-red-50 tw-p-8 tw-text-center">
                <i className="fas fa-exclamation-circle tw-mb-3 tw-block tw-text-2xl tw-text-red-500" />
                <strong className="tw-block tw-text-red-700">Không thể tải danh sách bãi xe</strong>
                <span className="tw-mt-2 tw-block tw-text-sm tw-font-semibold tw-text-red-600">{error}</span>
                <span className="tw-mt-2 tw-block tw-text-xs tw-font-semibold tw-text-red-500">Hãy kiểm tra backend đang chạy tại cổng cấu hình rồi tải lại trang.</span>
              </div>
            ) : sortedParkingLots.length ? (
              <div data-user-guide-anchor="CUSTOMER.PRICING.LOT_LIST" className="tw-grid tw-gap-5 min-[640px]:tw-grid-cols-2 min-[1100px]:tw-grid-cols-4">
                {sortedParkingLots.map(({ distance, lot }) => (
                  <ParkingLotCard distance={distance} favorite={favoriteParkingLotIds.has(lot.parkingLotId)} favoritePending={pendingFavoriteParkingLotIds.has(lot.parkingLotId)} key={lot.parkingLotId} lot={lot} onToggleFavorite={toggleFavoriteParkingLot} voucher={vouchers[0]} />
                ))}
              </div>
            ) : (
              <div className="tw-rounded-[14px] tw-border tw-border-dashed tw-border-vm-slate-200 tw-bg-white tw-p-10 tw-text-center tw-font-bold tw-text-vm-slate-500">{favoriteOnly ? "Bạn chưa có bãi xe yêu thích phù hợp với bộ lọc." : "Không tìm thấy bãi xe phù hợp."}</div>
            )}
          </section> : null}

          {detailMode ? <section className="tw-mx-auto tw-max-w-[1320px] tw-pb-6 tw-pt-7 min-[768px]:tw-pt-10" id="pricing-rates">
            {error ? <p className="tw-mb-5 tw-rounded-vm-md tw-bg-red-50 tw-p-3 tw-font-bold tw-text-red-600">{error}</p> : null}

            <div data-user-guide-anchor="CUSTOMER.PRICING.VEHICLE_TYPE" className="tw-mb-6 min-[768px]:tw-mb-8">
              {availableVehicleTypes.length ? <VehicleFilterTabs options={availableVehicleTypes} selected={selectedVehicleTypeId} onChange={handleVehicleFilterChange} /> : <p className="tw-m-0 tw-rounded-vm-md tw-bg-vm-slate-50 tw-p-4 tw-text-center tw-font-bold tw-text-vm-slate-500">Bãi chưa công bố loại phương tiện phục vụ.</p>}
            </div>

            <div className="tw-grid tw-items-start tw-gap-5 min-[768px]:tw-gap-7 min-[1180px]:tw-grid-cols-[300px_minmax(0,1fr)_424px]">
              <aside data-user-guide-anchor="CUSTOMER.PRICING.LOT_SUMMARY" className="tw-overflow-hidden tw-rounded-[14px] tw-border tw-border-solid tw-border-brand-100 tw-bg-[linear-gradient(145deg,#ffffff,#f5f9ff)] tw-p-4 tw-shadow-[0_12px_30px_rgba(31,66,116,0.08)] min-[480px]:tw-p-5">
                <button className="tw-mb-5 tw-border-0 tw-bg-transparent tw-p-0 tw-text-[0.75rem] tw-font-black tw-text-vm-primary" onClick={() => navigate("/pricing")} type="button"><i className="fas fa-arrow-left tw-mr-2" />Tất cả bãi xe</button>
                {selectedParkingLot ? (
                  <>
                    <p className="tw-m-0 tw-text-[0.68rem] tw-font-black tw-uppercase tw-tracking-[0.14em] tw-text-vm-primary">Chi tiết bảng giá</p>
                    <h2 className="tw-m-0 tw-mt-3 tw-text-[1.3rem] tw-font-black tw-leading-7 tw-text-vm-slate-900">{selectedParkingLot.name}</h2>
                    <p className="tw-m-0 tw-mt-1 tw-text-[0.72rem] tw-font-black tw-uppercase tw-tracking-[0.08em] tw-text-vm-primary">{selectedParkingLot.code}</p>
                    <span className={`tw-mt-4 tw-inline-flex tw-rounded-full tw-px-3 tw-py-1.5 tw-text-[0.68rem] tw-font-black ${parkingLotStatusMeta(selectedParkingLot.status).className}`}>{parkingLotStatusMeta(selectedParkingLot.status).label}</span>
                    <p className="tw-m-0 tw-mt-5 tw-text-[0.78rem] tw-font-semibold tw-leading-6 tw-text-vm-slate-500"><i className="fas fa-map-marker-alt tw-mr-2 tw-text-vm-primary" />{selectedParkingLot.addressDisplay || "Chưa cập nhật địa chỉ"}</p>
                    {canOpenPartnerChat ? (
                      <button
                        type="button"
                        className="tw-mt-4 tw-flex tw-w-full tw-items-center tw-justify-center tw-gap-2 tw-rounded-[10px] tw-border-0 tw-bg-vm-primary tw-px-4 tw-py-3 tw-text-[0.78rem] tw-font-black tw-text-white tw-shadow-[0_8px_18px_rgba(37,99,235,0.2)] hover:tw-bg-vm-primary-hover disabled:tw-cursor-wait disabled:tw-opacity-60"
                        disabled={openingPartnerChat}
                        onClick={() => void handleOpenPartnerChat()}
                      >
                        <i className={openingPartnerChat ? "fas fa-spinner fa-spin" : "far fa-comment-dots"} />
                        Trao đổi với đối tác
                      </button>
                    ) : null}
                    <div className="tw-mt-5 tw-border-0 tw-border-t tw-border-solid tw-border-brand-100 tw-pt-5">
                      <span className="tw-block tw-text-[0.68rem] tw-font-black tw-uppercase tw-tracking-[0.08em] tw-text-vm-slate-500">Khoảng giá hiện hành</span>
                      <strong className="tw-mt-2 tw-block tw-text-[1.1rem] tw-font-black tw-leading-6 tw-text-rose-600">{formatPriceRange(selectedParkingLot)}</strong>
                    </div>
                    <div className="tw-mt-4 tw-grid tw-gap-3 tw-rounded-[10px] tw-bg-white tw-p-4 tw-shadow-[inset_0_0_0_1px_rgba(191,219,254,0.65)]">
                      <span className="tw-flex tw-items-center tw-justify-between tw-gap-3 tw-text-[0.75rem] tw-font-bold tw-text-vm-slate-500"><span><i className="fas fa-users tw-mr-2 tw-text-vm-primary" />Đã phục vụ</span><strong className="tw-text-vm-slate-900">{formatServedCount(selectedParkingLot.completedSessionCount)} lượt</strong></span>
                      <span className="tw-flex tw-items-center tw-justify-between tw-gap-3 tw-text-[0.75rem] tw-font-bold tw-text-vm-slate-500"><span><i className="far fa-calendar-alt tw-mr-2 tw-text-vm-primary" />Hiệu lực</span><strong className="tw-text-right tw-text-vm-slate-900">{planStartLabel}</strong></span>
                    </div>
                  </>
                ) : <div className="tw-h-64 tw-animate-pulse tw-rounded-[10px] tw-bg-vm-slate-100" />}
              </aside>

              <section data-user-guide-anchor="CUSTOMER.PRICING.VISITOR_RATES">
                <PricingSectionHeading icon="far fa-user" subtitle="Theo lượt" title="Khách vãng lai" />
                <div className="tw-grid tw-gap-4 min-[640px]:tw-grid-cols-2">
                  {filteredVisitorRules.length ? filteredVisitorRules.map((rule) => <PriceCard audience="VISITOR" key={rule.priceRuleId} rule={rule} />) : <EmptyPricing label={`Khách vãng lai - ${selectedVehicleLabel}`} />}
                </div>
              </section>

              <section data-user-guide-anchor="CUSTOMER.PRICING.SUBSCRIPTION_RATES">
                <div data-user-guide-anchor="CUSTOMER.PRICING.TICKET_TYPE" className="tw-mb-4 tw-flex tw-items-end tw-justify-between tw-gap-3 max-[520px]:tw-flex-col max-[520px]:tw-items-stretch">
                  <div>
                    <PricingSectionHeading icon="far fa-id-card" subtitle="Vé theo chu kỳ" title="Khách đăng ký" />
                    {vehicleCustomerRules.length ? <button className="tw-border-0 tw-bg-transparent tw-p-0 tw-text-[0.75rem] tw-font-black tw-text-vm-primary hover:tw-underline" onClick={() => setShowAllCustomerRules(true)} type="button">Xem tất cả <i className="fas fa-arrow-right tw-ml-1" /></button> : null}
                  </div>
                  {availableCustomerTicketTypes.length ? (
                    <label data-user-guide-anchor="CUSTOMER.PRICING.TICKET_TYPE" className="tw-flex tw-min-w-[150px] tw-flex-col tw-gap-1 max-[520px]:tw-w-full">
                      <span className="tw-text-[0.65rem] tw-font-black tw-uppercase tw-tracking-[0.07em] tw-text-vm-slate-500">Loại vé</span>
                      <SelectMenu ariaLabel="Loại vé"
                  triggerClassName={"tw-h-10 tw-rounded-vm-md tw-border tw-border-solid tw-border-brand-100 tw-bg-white tw-px-3 tw-text-[0.76rem] tw-font-bold tw-text-vm-slate-800 tw-outline-none focus:tw-border-vm-primary"}
                  onChange={(selectedValue) => setSelectedTicketTypeId(selectedValue)}
                  value={selectedTicketTypeId}
                  options={[...availableCustomerTicketTypes.map((ticketType) => ({ label: ticketType.name, value: ticketType.ticketTypeId }))]} portal clearValue="" />
                    </label>
                  ) : null}
                </div>
                <div data-user-guide-anchor="CUSTOMER.PRICING.VOUCHERS" className="tw-grid tw-gap-4">
                  {filteredCustomerRules.length ? <PriceCard audience="CUSTOMER" key={filteredCustomerRules[0].priceRuleId} registrationDisabled={selectedParkingLot?.status !== "ACTIVE"} registrationParkingLotId={selectedParkingLot?.parkingLotId} rule={filteredCustomerRules[0]} /> : <EmptyPricing label={`Khách đăng ký - ${selectedVehicleLabel}`} />}
                </div>
              </section>
            </div>
          </section> : null}

          <Modal
            description={`Các gói vé đăng ký dành cho ${selectedVehicleLabel}.`}
            onClose={() => setShowAllCustomerRules(false)}
            open={showAllCustomerRules}
            title="Tất cả vé đăng ký"
            width="xl"
          >
            <div className="tw-mb-6">
              <VehicleFilterTabs options={availableVehicleTypes} selected={selectedVehicleTypeId} onChange={setSelectedVehicleTypeId} />
            </div>
            {vehicleCustomerRules.length ? (
              <div className="tw-grid tw-items-start tw-gap-5 min-[700px]:tw-grid-cols-2">
                {vehicleCustomerRules.map((rule) => <PriceCard audience="CUSTOMER" key={rule.priceRuleId} registrationDisabled={selectedParkingLot?.status !== "ACTIVE"} registrationParkingLotId={selectedParkingLot?.parkingLotId} rule={rule} />)}
              </div>
            ) : <EmptyPricing label={`Khách đăng ký - ${selectedVehicleLabel}`} />}
          </Modal>

          {detailMode && selectedParkingLot ? <ParkingLotReviewsSection parkingLotId={selectedParkingLot.parkingLotId} parkingLotName={selectedParkingLot.name} /> : null}

          <section className="tw-mx-auto tw-grid tw-max-w-[1240px] tw-overflow-hidden tw-rounded-[10px] tw-border tw-border-solid tw-border-brand-100 tw-bg-white tw-shadow-[0_12px_28px_rgba(31,66,116,0.08)] min-[640px]:tw-grid-cols-2 min-[1024px]:tw-grid-cols-4">
            {trustItems.map((item) => (
              <article className="tw-flex tw-min-h-[86px] tw-items-center tw-justify-start tw-gap-4 tw-border-0 tw-border-b tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-px-5 tw-py-4 last:tw-border-b-0 min-[640px]:tw-justify-center min-[640px]:tw-border-r min-[1024px]:tw-border-b-0 min-[1024px]:last:tw-border-r-0" key={item.title}>
                <span className="tw-grid tw-h-11 tw-w-11 tw-flex-none tw-place-items-center tw-rounded-vm-md tw-border tw-border-solid tw-border-brand-100 tw-bg-brand-50/60"><i className={`${item.icon} tw-text-[1.35rem] tw-text-vm-primary`} /></span>
                <span className="tw-min-w-0"><strong className="tw-block tw-text-[0.82rem] tw-font-black tw-text-vm-slate-900">{item.title}</strong><small className="tw-mt-1 tw-block tw-text-[0.72rem] tw-font-semibold tw-leading-4 tw-text-vm-slate-500">{item.description}</small></span>
              </article>
            ))}
          </section>

          <section className="tw-relative tw-mx-auto tw-mt-5 tw-max-w-[1390px] tw-transform-gpu tw-overflow-hidden tw-rounded-[10px] tw-bg-[linear-gradient(105deg,#071b39,#04162f)] tw-shadow-[0_18px_36px_rgba(5,27,64,0.16)] tw-transition-all tw-duration-300 tw-ease-out hover:-tw-translate-y-1 hover:tw-shadow-[0_24px_46px_rgba(5,27,64,0.24)] motion-reduce:tw-transform-none motion-reduce:tw-transition-none">
            <span aria-hidden="true" className="tw-absolute -tw-bottom-20 -tw-left-6 tw-h-32 tw-w-72 tw-rounded-[50%] tw-border tw-border-solid tw-border-[#b8873c]/55" />
            <span aria-hidden="true" className="tw-absolute -tw-bottom-14 -tw-right-12 tw-h-28 tw-w-64 tw-rounded-[50%] tw-border tw-border-solid tw-border-[#b8873c]/45" />
            <div className="tw-relative tw-z-10 tw-mx-auto tw-flex tw-min-h-[108px] tw-w-full tw-max-w-[1180px] tw-flex-wrap tw-items-center tw-justify-between tw-gap-5 tw-px-4 tw-py-5 min-[640px]:tw-gap-6 min-[640px]:tw-px-6 max-[639px]:tw-flex-col max-[639px]:tw-items-stretch">
              <div className="tw-flex tw-items-center tw-gap-4 min-[640px]:tw-gap-6"><span className="tw-grid tw-h-14 tw-w-14 tw-flex-none tw-place-items-center tw-rounded-full tw-border tw-border-solid tw-border-brand-300/55 tw-bg-brand-500/10 tw-text-[1.5rem] tw-text-brand-100 min-[640px]:tw-h-16 min-[640px]:tw-w-16 min-[640px]:tw-text-[1.75rem]"><i className="fas fa-headset" /></span><div><h2 className="tw-m-0 tw-font-[Cambria] tw-text-[1.4rem] tw-font-bold tw-text-white min-[640px]:tw-text-[1.75rem]">Cần tư vấn chọn gói?</h2><p className="tw-m-0 tw-mt-1 tw-text-[0.82rem] tw-font-semibold tw-text-brand-100 min-[640px]:tw-text-[0.92rem]">Đội ngũ CoParking luôn sẵn sàng hỗ trợ bạn.</p></div></div>
              <Link className="tw-inline-flex tw-min-h-[50px] tw-min-w-[205px] tw-items-center tw-justify-center tw-gap-5 tw-rounded-vm-md tw-border tw-border-solid tw-border-[#d5ae6a] tw-px-6 tw-text-[0.88rem] tw-font-black tw-text-white tw-transition hover:tw-bg-[#b8873c] hover:tw-text-white hover:tw-no-underline max-[639px]:tw-w-full" to="/contact">Liên hệ hỗ trợ <i className="fas fa-arrow-right tw-text-[#d5ae6a]" /></Link>
            </div>
          </section>
        </main>
      </div>
      <PublicFooter />
    </ClientPage>
  );
}
