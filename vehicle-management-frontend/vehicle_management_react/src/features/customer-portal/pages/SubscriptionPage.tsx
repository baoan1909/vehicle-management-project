import { useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { useSubscriptionRegistrationHold } from "../hooks/useSubscriptionRegistrationHold";
import { SubscriptionRegistrationSpacePicker } from "../components/SubscriptionRegistrationSpacePicker";
import { RegistrationHoldCountdown } from "../components/RegistrationHoldCountdown";
import { useConfirmDialog } from "@/hooks/useConfirmDialog";
import { useNavigate, useSearchParams } from "react-router-dom";
import { getApplicationTimeZone, todayApplicationIsoDate } from "@/shared/time/applicationTime";

import {
  createVnpayInvoicePayment,
  type InvoiceSummaryResponse,
  VNPAY_MINIMUM_AMOUNT,
} from "@/features/billing/api/invoicePaymentsApi";
import { getMyWallet, payInvoiceByWallet } from "@/features/billing/api/walletApi";
import {
  createMySubscription,
  getCustomerPortalLookups,
  getCustomerPortalParkingLots,
  getCustomerPortalProfile,
  getCustomerPortalVoucherBanners,
  getMyCustomerVehicles,
  getMySubscriptionCardDepositInvoice,
  getMySubscriptionInvoice,
  getMySubscriptionInvoices,
  getMySubscriptions,
  quoteMySubscriptionVoucher,
  quoteMySubscriptionRenewal,
  renewMySubscription,
  requestMySubscriptionPhysicalCard,
  type CustomerPortalPriceRule,
  type CustomerPortalParkingLot,
  type CustomerPortalProfile,
  type CustomerPortalSubscription,
  type CustomerPortalTicketType,
  type CustomerPortalVehicle,
  type CustomerPortalSubscriptionVoucherQuote,
  type CustomerPortalSubscriptionRenewalQuote,
  type CustomerPortalVoucherBanner,
  type CustomerPortalVehicleType,
} from "@/features/customer-portal/api/customerPortalApi";

import { PortalTicketArtwork } from "../components/PortalTicketArtwork";
import { SubscriptionTicketFrame } from "../components/SubscriptionTicketFrame";
import { SubscriptionParkingLocation } from "../components/SubscriptionParkingLocation";
import { VoucherPromotionBanner } from "../components/VoucherPromotionBanner";
import { SubscriptionSpaceSelectionModal } from "../components/SubscriptionSpaceSelectionModal";
import { CreateVehicleDialog } from "../components/CreateVehicleDialog";
import { parsePortalDate } from "../utils/portalDate";
import { getSubscriptionPeriod } from "../utils/subscriptionPeriod";
import { CustomerPortalLayout, PortalPagination } from "./PortalShared";
import { Button, DatePicker, Modal, SelectMenu, useToast } from "@/components/ui";
import { useAuth } from "@/core/auth/useAuth";
import { hasAnyPermission } from "@/shared/auth/permissions";
import { createParkingLotCustomerConversation, shareChatSubscriptionOrder } from "@/features/support/api/chatApi";
import { UserGuideHelpButton } from "@/features/user-guide/components/UserGuideHelpButton";
import { useUserGuide } from "@/features/user-guide/context/UserGuideContext";
import { useUserGuideActivation } from "@/features/user-guide/hooks/useUserGuideActivation";
import {
  blockMySubscriptionAccess,
  issueMySubscriptionQr,
  refreshMySubscriptionQr,
  type SubscriptionQrCredential,
  unblockMySubscriptionAccess,
} from "@/features/subscriptions/api/subscriptionQrApi";

function defaultRegistrationTicketType(types: CustomerPortalTicketType[]) {
  return types.find((type) => type.code?.toUpperCase() === "MONTHLY")?.ticketTypeId
    ?? types.find((type) => type.name?.toLocaleLowerCase("vi-VN").includes("tháng"))?.ticketTypeId
    ?? types[0]?.ticketTypeId ?? "";
}

type SubscriptionForm = {
  parkingSpaceId?: string;
  parkingLotId: string;
  customerVehicleId: string;
  requestedEffectiveFrom: string;
  ticketTypeId: string;
  voucherCode: string;
  periodQuantity: number;
  physicalCardRequested: boolean;
};

type CustomerPaymentChoice = "WALLET" | "VNPAY" | "AT_COUNTER";
type CustomerPaymentContext = "SUBSCRIPTION" | "RENEWAL" | "PHYSICAL_CARD";

function nextDate(value?: string | null) {
  const date = toDateOnly(value);
  if (!date) return null;
  date.setDate(date.getDate() + 1);
  return toDateInputValue(date);
}

function canRenewSubscription(subscription?: CustomerPortalSubscription | null) {
  return Boolean(
    subscription?.status === "ACTIVE"
    && subscription.effectiveTo
    && subscription.effectiveTo >= todayApplicationIsoDate(),
  );
}

function formatCurrency(value?: number | string | null) {
  const numberValue = Number(value ?? 0);
  return `${new Intl.NumberFormat("vi-VN").format(Number.isFinite(numberValue) ? numberValue : 0)} đ`;
}

function formatDate(value?: string | null) {
  if (!value) return "--";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "--";
  return new Intl.DateTimeFormat("vi-VN", { day: "2-digit", month: "2-digit", year: "numeric", timeZone: getApplicationTimeZone() }).format(date);
}

function formatDateRange(from?: string | null, to?: string | null) {
  return `${formatDate(from)} - ${to ? formatDate(to) : "Chưa xác định"}`;
}

function statusLabel(status?: string | null) {
  if (status === "ACCESS_BLOCKED") return "Tạm khóa";
  if (status === "ACTIVE") return "Đang hoạt động";
  if (status === "PENDING") return "Chờ duyệt";
  if (status === "PENDING_PAYMENT") return "Chờ thanh toán";
  if (status === "PENDING_SPACE") return "Chờ chọn vị trí";
  if (status === "EXPIRED") return "Hết hạn";
  if (status === "CANCELLED") return "Đã hủy";
  if (status === "REJECTED") return "Từ chối";
  if (status === "TERMINATED") return "Đã chấm dứt";
  return "Chưa xác định trạng thái";
}

function physicalCardStatusLabel(subscription?: CustomerPortalSubscription | null) {
  if (!subscription || subscription.physicalCardStatus === "NOT_REQUESTED" || !subscription.physicalCardStatus) return "Chưa yêu cầu thẻ";
  if (subscription.physicalCardStatus === "PAYMENT_PENDING") return "Chờ thanh toán cọc thẻ";
  if (subscription.physicalCardStatus === "RESERVED") return "Đã giữ thẻ · chờ gán";
  if (subscription.physicalCardStatus === "WAITING_INVENTORY") return "Đã thanh toán · chờ có thẻ";
  if (subscription.physicalCardStatus === "ASSIGNED") return "Đã gán thẻ vật lý";
  return "Chưa yêu cầu thẻ";
}

function toDateOnly(value?: string | null) {
  if (!value) return null;
  const date = parsePortalDate(value);
  if (!date) return null;
  date.setHours(0, 0, 0, 0);
  return date;
}

function toDateInputValue(date: Date | null) {
  if (!date) return null;
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

function getDisplayEffectiveFrom(subscription?: CustomerPortalSubscription) {
  if (!subscription) return null;
  const candidates = [
    subscription.effectiveFrom,
    subscription.requestedEffectiveFrom,
    subscription.approvedAt,
    subscription.cardReceiptDate,
  ]
    .map(toDateOnly)
    .filter((date): date is Date => Boolean(date));

  if (candidates.length === 0) return null;
  return new Date(Math.max(...candidates.map((date) => date.getTime())));
}

function compactCode(value?: string | null) {
  if (!value) return "--";
  return value.length > 18 ? `${value.slice(0, 8)}…${value.slice(-4)}` : value;
}

function vehicleLabel(vehicle?: CustomerPortalVehicle, vehicleTypeById?: Map<string, CustomerPortalVehicleType>) {
  if (!vehicle) return "--";
  const typeName = vehicle.vehicleTypeId ? vehicleTypeById?.get(vehicle.vehicleTypeId)?.name : "";
  return [vehicle.licensePlate, vehicle.brand, typeName].filter(Boolean).join(" - ");
}

function findMatchingPriceRule(
  vehicle?: CustomerPortalVehicle,
  ticketTypeId?: string,
  priceRules: CustomerPortalPriceRule[] = [],
  partnerVehicleTypes: CustomerPortalVehicleType[] = [],
) {
  if (!vehicle?.vehicleTypeId || !ticketTypeId) return undefined;
  const partnerVehicleTypeIds = new Set(partnerVehicleTypes
    .filter((type) => type.canonicalVehicleTypeId === vehicle.vehicleTypeId)
    .map((type) => type.vehicleTypeId));
  return priceRules.find((rule) => (
    rule.isActive !== false
    && partnerVehicleTypeIds.has(rule.vehicleTypeId ?? "")
    && rule.ticketTypeId === ticketTypeId
  ));
}

function subscriptionStatusClass(status?: string | null) {
  if (status === "ACCESS_BLOCKED") return "tw-bg-[#fff5e4] tw-text-[#b45309] tw-ring-[#ffd59b]";
  if (status === "ACTIVE") return "tw-bg-[#eaf9f0] tw-text-[#078553] tw-ring-[#b9ebcc]";
  if (status === "PENDING" || status === "PENDING_PAYMENT" || status === "PENDING_SPACE") return "tw-bg-[#fff5e4] tw-text-[#d66b00] tw-ring-[#ffd59b]";
  if (status === "CANCELLED" || status === "REJECTED") return "tw-bg-[#fff0f0] tw-text-[#d83434] tw-ring-[#ffcaca]";
  return "tw-bg-[#f0f3f7] tw-text-[#687893] tw-ring-[#dce3ec]";
}

function SubscriptionStatusPill({ status, onTicket = false, accessBlocked = false }: { status?: string | null; onTicket?: boolean; accessBlocked?: boolean }) {
  const displayStatus = accessBlocked ? "ACCESS_BLOCKED" : status;
  const ticketTone = displayStatus === "ACTIVE" ? "tw-text-[#cee8db]"
    : displayStatus === "ACCESS_BLOCKED" || displayStatus?.startsWith("PENDING") ? "tw-text-[#f6d58c]"
    : displayStatus === "CANCELLED" || displayStatus === "REJECTED" ? "tw-text-[#ffc3c3]" : "tw-text-[#c4ccda]";
  const colorClass = onTicket
    ? `tw-border tw-border-solid tw-border-white/25 tw-bg-white/[.025] ${ticketTone}`
    : subscriptionStatusClass(displayStatus);
  return <span className={`tw-inline-flex tw-items-center tw-gap-1.5 tw-whitespace-nowrap tw-rounded-full tw-px-2.5 tw-py-1.5 tw-text-[0.72rem] tw-font-normal ${colorClass}`}><span aria-hidden="true" className="tw-h-[7px] tw-w-[7px] tw-shrink-0 tw-rounded-full tw-bg-current" />{statusLabel(displayStatus)}</span>;
}

type SubscriptionIconName = "ticket" | "calendar" | "clock" | "wallet" | "vehicle";

function SubscriptionIcon({ name, className = "" }: { name: SubscriptionIconName; className?: string }) {
  return <svg aria-hidden="true" className={`tw-h-6 tw-w-6 tw-shrink-0 ${className}`} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
    {name === "ticket" ? <g transform="rotate(-18 12 12)"><path d="M3 5h18v4a3 3 0 0 0 0 6v4H3v-4a3 3 0 0 0 0-6Z" /><path d="M16 5v2m0 3v1m0 3v1m0 3v1" /></g> : null}
    {name === "calendar" ? <><rect x="3" y="5" width="18" height="17" rx="2" /><path d="M7 2v6m10-6v6M3 11h18" /></> : null}
    {name === "clock" ? <><circle cx="12" cy="12" r="9" /><path d="M12 6v6l4 3" /></> : null}
    {name === "wallet" ? <><path d="M4 6l13-3 1 4M3 7h16a2 2 0 0 1 2 2v11H4a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2" /><path d="M21 12h-6v5h6m-3-2.5h.01" /></> : null}
    {name === "vehicle" ? <><path d="M4 11l2-6h12l2 6M5 18v3m14-3v3M3 11h18v7H3Zm0 3h4m10 0h4M8 18h8" /></> : null}
  </svg>;
}

function SubscriptionStat({ icon, label, value, monetary = false }: { icon: SubscriptionIconName; label: string; value: ReactNode; monetary?: boolean }) {
  return <article className="tw-flex tw-min-h-[142px] tw-min-w-0 tw-items-center tw-gap-3 tw-rounded-[14px] tw-border tw-border-solid tw-border-[#e0e4ec] tw-bg-white tw-px-4 tw-shadow-[0_2px_5px_rgba(18,48,88,0.065)] max-[1200px]:tw-gap-2 max-[1200px]:tw-px-3">
    <span className="tw-grid tw-h-14 tw-w-14 tw-shrink-0 tw-place-items-center tw-rounded-full tw-bg-[linear-gradient(125deg,#f6fafc,#eaf2ff)] tw-text-[#1263bd] max-[1200px]:tw-h-12 max-[1200px]:tw-w-12"><SubscriptionIcon name={icon} className="!tw-h-8 !tw-w-8" /></span>
    <span className="tw-min-w-0"><strong className={`tw-block tw-whitespace-nowrap tw-font-semibold tw-leading-none tw-text-[#081332] ${monetary ? "tw-text-[clamp(1rem,1.65vw,1.65rem)]" : "tw-text-[2.3rem]"}`}>{value}</strong><small className="tw-mt-3 tw-block tw-text-[0.8rem] tw-font-normal tw-text-[#424c60]">{label}</small></span>
  </article>;
}

function SubscriptionProgress({ percent }: { percent: number }) {
  return <svg role="img" aria-label={`${percent}% thời hạn còn lại`} className="tw-block tw-h-[9px] tw-w-full tw-overflow-hidden tw-rounded-full" viewBox="0 0 100 9" preserveAspectRatio="none"><rect width="100" height="9" fill="#334660" /><rect width={percent} height="9" fill="#f5c866" /><path d={`M0 2H${percent}`} stroke="#ffe8a8" strokeWidth="1.5" /></svg>;
}

export function SubscriptionPage() {
  const { confirm, confirmationDialog } = useConfirmDialog();
  const toast = useToast();
  const navigate = useNavigate();
  const { user } = useAuth();
  const { activeGuide, currentStep } = useUserGuide();
  const canRegisterSubscription = hasAnyPermission(user, ["SUBSCRIPTION_CREATE_OWN", "SUBSCRIPTION_CREATE_ALL"]);
  const canCreateVehicle = hasAnyPermission(user, ["CUSTOMER_VEHICLE_CREATE_OWN", "CUSTOMER_VEHICLE_CREATE_ALL"]);
  const canPaySubscription = hasAnyPermission(user, ["WALLET_PAY_INVOICE_OWN", "INVOICE_PAY_OWN", "SUBSCRIPTION_PAY_OWN", "WALLET_TOP_UP_OWN"]);
  const canMessageParkingLot = hasAnyPermission(user, ["CHAT_CONVERSATION_CREATE_OWN"])
    && hasAnyPermission(user, ["CHAT_CONVERSATION_READ_OWN"])
    && hasAnyPermission(user, ["CHAT_MESSAGE_SEND_OWN"])
    && hasAnyPermission(user, ["SUBSCRIPTION_READ_OWN"]);
  const [searchParams, setSearchParams] = useSearchParams();
  const voucherCodeFromUrl = searchParams.get("voucherCode")?.trim().toUpperCase() ?? "";
  const parkingLotIdFromUrl = searchParams.get("parkingLotId")?.trim() ?? "";
  const handledVnpayReturnRef = useRef(false);
  const voucherQuoteRequestRef = useRef(0);
  const lotLookupRequestRef = useRef(0);
  const [profile, setProfile] = useState<CustomerPortalProfile | null>(null);
  const [vehicles, setVehicles] = useState<CustomerPortalVehicle[]>([]);
  const [subscriptions, setSubscriptions] = useState<CustomerPortalSubscription[]>([]);
  const [invoiceBySubscriptionId, setInvoiceBySubscriptionId] = useState<Record<string, InvoiceSummaryResponse>>({});
  const [voucherBanners, setVoucherBanners] = useState<CustomerPortalVoucherBanner[]>([]);
  const [priceRules, setPriceRules] = useState<CustomerPortalPriceRule[]>([]);
  const [ticketTypes, setTicketTypes] = useState<CustomerPortalTicketType[]>([]);
  const [vehicleTypes, setVehicleTypes] = useState<CustomerPortalVehicleType[]>([]);
  const [partnerVehicleTypes, setPartnerVehicleTypes] = useState<CustomerPortalVehicleType[]>([]);
  const [parkingLots, setParkingLots] = useState<CustomerPortalParkingLot[]>([]);
  const [lotLookupsLoading, setLotLookupsLoading] = useState(false);
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [keyword, setKeyword] = useState(() => searchParams.get("subscriptionId") ?? "");
  const [selectedSubscriptionId, setSelectedSubscriptionId] = useState(() => searchParams.get("subscriptionId") ?? "");
  const [currentPage, setCurrentPage] = useState(1);
  const [pageSize, setPageSize] = useState(10);
  const [form, setForm] = useState<SubscriptionForm>({
    parkingLotId: "",
    customerVehicleId: "",
    requestedEffectiveFrom: todayApplicationIsoDate(),
    ticketTypeId: "",
    voucherCode: voucherCodeFromUrl,
    periodQuantity: 1,
    physicalCardRequested: false,
  });
  const [loading, setLoading] = useState(false);
  const [loadError, setLoadError] = useState("");
  const [saving, setSaving] = useState(false);
  const [subscriptionFormError, setSubscriptionFormError] = useState("");
  const [voucherQuote, setVoucherQuote] = useState<CustomerPortalSubscriptionVoucherQuote | null>(null);
  const [voucherQuoteError, setVoucherQuoteError] = useState("");
  const [voucherQuoteLoading, setVoucherQuoteLoading] = useState(false);
  const [registrationModalOpen, setRegistrationModalOpen] = useState(false);
  const [registrationSpacePickerOpen, setRegistrationSpacePickerOpen] = useState(false);
  const [vehicleModalOpen, setVehicleModalOpen] = useState(false);
  const [paymentModalOpen, setPaymentModalOpen] = useState(false);
  const [paymentChoice, setPaymentChoice] = useState<CustomerPaymentChoice>("VNPAY");
  const [paymentContext, setPaymentContext] = useState<CustomerPaymentContext>("SUBSCRIPTION");
  const [paymentInvoice, setPaymentInvoice] = useState<InvoiceSummaryResponse | null>(null);
  const [paymentLoading, setPaymentLoading] = useState(false);
  const [paymentError, setPaymentError] = useState("");
  const [physicalCardRequestingId, setPhysicalCardRequestingId] = useState("");
  const [renewalSubscription, setRenewalSubscription] = useState<CustomerPortalSubscription | null>(null);
  const [renewalPeriodQuantity, setRenewalPeriodQuantity] = useState(1);
  const [renewalTicketTypeId, setRenewalTicketTypeId] = useState("");
  const [renewalTicketTypes, setRenewalTicketTypes] = useState<CustomerPortalTicketType[]>([]);
  const [renewalVoucherCode, setRenewalVoucherCode] = useState("");
  const [renewalPhysicalCardRequested, setRenewalPhysicalCardRequested] = useState(false);
  const [renewalQuote, setRenewalQuote] = useState<CustomerPortalSubscriptionRenewalQuote | null>(null);
  const [renewalQuoteLoading, setRenewalQuoteLoading] = useState(false);
  const [renewalLoading, setRenewalLoading] = useState(false);
  const [renewalError, setRenewalError] = useState("");
  const [spaceSelectionSubscriptionId, setSpaceSelectionSubscriptionId] = useState("");
  const [walletBalance, setWalletBalance] = useState<number | null>(null);
  const [qrModalOpen, setQrModalOpen] = useState(false);
  const [qrCredential, setQrCredential] = useState<SubscriptionQrCredential | null>(null);
  const [qrLoading, setQrLoading] = useState(false);
  const [qrActionLoading, setQrActionLoading] = useState(false);
  const [qrError, setQrError] = useState("");
  const [chatOpeningSubscriptionId, setChatOpeningSubscriptionId] = useState("");

  const messageParkingLot = async (subscription: CustomerPortalSubscription) => {
    if (!canMessageParkingLot || !subscription.parkingLotId || chatOpeningSubscriptionId) return;
    setChatOpeningSubscriptionId(subscription.subscriptionId);
    try {
      const conversation = await createParkingLotCustomerConversation(subscription.parkingLotId);
      await shareChatSubscriptionOrder(conversation.data.conversationId, subscription.subscriptionId);
      navigate(`/customer/support/chat?conversationId=${encodeURIComponent(conversation.data.conversationId)}`);
    } catch (error) {
      toast.error(error instanceof Error ? error.message : "Không thể mở hội thoại với bãi xe.");
    } finally {
      setChatOpeningSubscriptionId("");
    }
  };

  const openRegistrationModal = () => {
    setForm((current) => ({ ...current, ticketTypeId: defaultRegistrationTicketType(ticketTypes), periodQuantity: 1 }));
    const nextSearchParams = new URLSearchParams(searchParams);
    nextSearchParams.set("register", "true");
    setSearchParams(nextSearchParams);
  };

  const closeRegistrationModal = () => {
    setVehicleModalOpen(false);
    const nextSearchParams = new URLSearchParams(searchParams);
    nextSearchParams.delete("register");
    setSearchParams(nextSearchParams, { replace: true });
    setRegistrationModalOpen(false);
  };

  const openQrModal = async (subscription: CustomerPortalSubscription) => {
    setSelectedSubscriptionId(subscription.subscriptionId);
    setQrModalOpen(true);
    setQrCredential(null);
    setQrError("");
    setQrLoading(true);
    try {
      setQrCredential(await issueMySubscriptionQr(subscription.subscriptionId));
    } catch (requestError) {
      setQrError(requestError instanceof Error ? requestError.message : "Không thể tạo mã QR vé đăng ký.");
    } finally {
      setQrLoading(false);
    }
  };

  const refreshQrCredential = async () => {
    if (!qrCredential) return;
    if (!await confirm({ title: "Làm mới mã QR", message: "Làm mới QR sẽ khiến mã QR cũ mất hiệu lực. Bạn có muốn tiếp tục?" })) return;
    setQrActionLoading(true);
    setQrError("");
    try {
      setQrCredential(await refreshMySubscriptionQr(qrCredential.subscriptionId));
      toast.success("Mã QR cũ đã mất hiệu lực và mã mới đã được cấp.", "Đã làm mới QR");
    } catch (requestError) {
      setQrError(requestError instanceof Error ? requestError.message : "Không thể làm mới mã QR.");
    } finally {
      setQrActionLoading(false);
    }
  };

  const toggleSubscriptionAccess = async (subscription: CustomerPortalSubscription) => {
    const nextBlocked = subscription.accessBlocked !== true;
    const confirmation = nextBlocked
      ? "Khóa vé sẽ tạm ngừng cả QR và thẻ vật lý. Bạn có muốn tiếp tục?"
      : "Kích hoạt lại vé để QR và thẻ vật lý có thể tiếp tục sử dụng?";
    if (!await confirm({ title: "Xác nhận thao tác với vé", message: confirmation })) return;
    setQrActionLoading(true);
    setQrError("");
    try {
      const updated = nextBlocked
        ? await blockMySubscriptionAccess(subscription.subscriptionId)
        : await unblockMySubscriptionAccess(subscription.subscriptionId);
      setQrCredential((current) => current?.subscriptionId === updated.subscriptionId ? updated : current);
      setSubscriptions((current) => current.map((subscription) => (
        subscription.subscriptionId === updated.subscriptionId
          ? { ...subscription, accessBlocked: updated.accessBlocked }
          : subscription
      )));
      if (updated.accessBlocked) {
        toast.success("QR và thẻ vật lý đã tạm ngừng sử dụng.", "Đã khóa vé");
      } else {
        toast.success("QR và thẻ vật lý có thể tiếp tục sử dụng.", "Đã kích hoạt lại vé");
      }
    } catch (requestError) {
      toast.error(
        requestError instanceof Error ? requestError.message : "Không thể cập nhật trạng thái sử dụng vé.",
        "Không thể cập nhật vé",
      );
    } finally {
      setQrActionLoading(false);
    }
  };

  const requestRenewalQuote = async (
    subscription: CustomerPortalSubscription,
    ticketTypeId = renewalTicketTypeId,
    periodQuantity = renewalPeriodQuantity,
    voucherCode = renewalVoucherCode,
    physicalCardRequested = renewalPhysicalCardRequested,
  ) => {
    if (!ticketTypeId) return null;
    setRenewalQuoteLoading(true);
    setRenewalError("");
    try {
      const quote = await quoteMySubscriptionRenewal(subscription.subscriptionId, {
        ticketTypeId,
        periodQuantity,
        voucherCode: voucherCode.trim() || undefined,
        physicalCardRequested,
      });
      setRenewalQuote(quote);
      return quote;
    } catch (requestError) {
      setRenewalQuote(null);
      setRenewalError(requestError instanceof Error ? requestError.message : "Không thể tính chi phí gia hạn vé.");
      return null;
    } finally {
      setRenewalQuoteLoading(false);
    }
  };

  const openRenewalModal = async (subscription: CustomerPortalSubscription) => {
    setRenewalSubscription(subscription);
    setRenewalPeriodQuantity(1);
    setRenewalTicketTypeId(subscription.ticketTypeId);
    setRenewalTicketTypes([]);
    setRenewalVoucherCode("");
    setRenewalPhysicalCardRequested(false);
    setRenewalQuote(null);
    setRenewalError("");
    try {
      const lookups = await getCustomerPortalLookups(subscription.parkingLotId ?? undefined);
      const availableTicketTypes = lookups.ticketTypes.filter((ticketType) => ticketType.status === "ACTIVE");
      const initialTicketTypeId = availableTicketTypes.some((ticketType) => ticketType.ticketTypeId === subscription.ticketTypeId)
        ? subscription.ticketTypeId
        : availableTicketTypes[0]?.ticketTypeId ?? "";
      setRenewalTicketTypes(availableTicketTypes);
      setRenewalTicketTypeId(initialTicketTypeId);
      if (initialTicketTypeId) {
        await requestRenewalQuote(subscription, initialTicketTypeId, 1, "", false);
      }
    } catch (requestError) {
      setRenewalError(requestError instanceof Error ? requestError.message : "Không thể tải loại vé gia hạn.");
    }
  };

  const submitRenewal = async () => {
    if (!renewalSubscription || !renewalTicketTypeId || renewalLoading) return;
    setRenewalLoading(true);
    setRenewalError("");
    const storageKey = `subscription-renewal-idempotency:${renewalSubscription.subscriptionId}`;
    const idempotencyKey = sessionStorage.getItem(storageKey) ?? crypto.randomUUID();
    sessionStorage.setItem(storageKey, idempotencyKey);
    try {
      const renewal = await renewMySubscription(
        renewalSubscription.subscriptionId,
        {
          ticketTypeId: renewalTicketTypeId,
          periodQuantity: renewalPeriodQuantity,
          voucherCode: renewalVoucherCode.trim() || undefined,
          physicalCardRequested: renewalPhysicalCardRequested,
        },
        idempotencyKey,
      );
      sessionStorage.removeItem(storageKey);
      setRenewalSubscription(null);
      setSelectedSubscriptionId(renewal.renewal.subscriptionId);
      if (renewal.invoice.status === "UNPAID") {
        await openPaymentInvoice(renewal.invoice as InvoiceSummaryResponse, "RENEWAL");
      } else {
        toast.success(
          `Vé đã được gia hạn đến ${formatDate(renewal.renewal.effectiveTo)}.`,
          "Gia hạn thành công",
        );
      }
      await loadData();
    } catch (requestError) {
      setRenewalError(requestError instanceof Error ? requestError.message : "Không thể gửi yêu cầu gia hạn vé.");
    } finally {
      setRenewalLoading(false);
    }
  };

  const vehicleById = useMemo(() => new Map(vehicles.map((vehicle) => [vehicle.customerVehicleId, vehicle])), [vehicles]);
  const ticketTypeById = useMemo(() => new Map(ticketTypes.map((ticketType) => [ticketType.ticketTypeId, ticketType])), [ticketTypes]);
  const parkingLotById = useMemo(() => new Map(parkingLots.map((lot) => [lot.parkingLotId, lot])), [parkingLots]);
  const vehicleTypeById = useMemo(() => new Map(vehicleTypes.map((type) => [type.vehicleTypeId, type])), [vehicleTypes]);

  const activeVehicles = vehicles.filter((vehicle) => vehicle.status === "ACTIVE");
  const subscriptionGuideEnabled = !loading
    && user?.roleCode === "CUSTOMER"
    && canRegisterSubscription
    && Boolean(profile?.customer?.customerId)
    && !profile?.onboardingRequired
    && profile?.customer?.customerApprovalStatus === "APPROVED"
    && (activeVehicles.length > 0 || canCreateVehicle);

  useUserGuideActivation("CUSTOMER_SUBSCRIPTION_REGISTER", subscriptionGuideEnabled);

  useEffect(() => {
    if (activeGuide?.code !== "CUSTOMER_SUBSCRIPTION_REGISTER") return;
    const anchorKey = currentStep?.anchorKey;
    const shouldShowRegistration = Boolean(anchorKey && anchorKey !== "CUSTOMER.SUBSCRIPTION.OPEN_REGISTER");
    setRegistrationModalOpen(shouldShowRegistration);
    if (anchorKey !== "CUSTOMER.SUBSCRIPTION.ADD_VEHICLE") setVehicleModalOpen(false);
  }, [activeGuide?.code, currentStep?.anchorKey]);
  const selectedVehicle = vehicleById.get(form.customerVehicleId);
  const selectedParkingLot = parkingLotById.get(form.parkingLotId);
  const selectedPriceRule = findMatchingPriceRule(selectedVehicle, form.ticketTypeId, priceRules, partnerVehicleTypes);
  const registrationSpaceKey = [form.parkingLotId, form.customerVehicleId, form.ticketTypeId,
    form.requestedEffectiveFrom, form.periodQuantity].join("|");
  const registrationHold = useSubscriptionRegistrationHold(Boolean(registrationModalOpen && !lotLookupsLoading && selectedPriceRule
    && form.parkingLotId && form.customerVehicleId && form.ticketTypeId && form.requestedEffectiveFrom), registrationSpaceKey, form);
  const registrationSpaces = registrationHold.availability;
  const registrationSpacesLoading = registrationHold.loading;
  const registrationSpacesError = registrationHold.error;
  const selectedTicketType = ticketTypeById.get(form.ticketTypeId);
  const subscriptionSubtotal = selectedPriceRule?.basePrice == null
    ? null
    : Number(selectedPriceRule.basePrice) * form.periodQuantity;
  const physicalCardDeposit = form.physicalCardRequested
    ? Number(selectedPriceRule?.lostCardFee ?? 0)
    : 0;
  const subscriptionChargeSubtotal = subscriptionSubtotal == null
    ? null
    : subscriptionSubtotal + physicalCardDeposit;
  const activeSubscription = subscriptions.find((subscription) => subscription.status === "ACTIVE");
  const selectedSubscription = subscriptions.find((subscription) => subscription.subscriptionId === selectedSubscriptionId);
  const detailSubscription = selectedSubscription ?? activeSubscription;
  const detailInvoice = detailSubscription ? invoiceBySubscriptionId[detailSubscription.subscriptionId] : undefined;
  // API chỉ trả các voucher đã được bật quảng bá. Một chiến dịch bật ở trang tổng quan
  // cũng cần xuất hiện ở đầu trang vé tháng để khách có thể áp dụng mã ngay tại nơi đăng ký.
  const subscriptionVoucherBanners = voucherBanners;
  const pendingCount = subscriptions.filter((subscription) => subscription.status?.startsWith("PENDING")).length;
  const activePeriod = getSubscriptionPeriod(toDateInputValue(getDisplayEffectiveFrom(activeSubscription)), activeSubscription?.effectiveTo);
  const activeDaysLeft = activePeriod?.remainingDays ?? null;
  const activeTotal = subscriptions
    .filter((subscription) => subscription.status === "ACTIVE")
    .reduce((sum, subscription) => sum + Number(invoiceBySubscriptionId[subscription.subscriptionId]?.finalAmount ?? subscription.price ?? 0), 0);

  const getSubscriptionTotal = (subscription?: CustomerPortalSubscription | null) => (
    subscription ? invoiceBySubscriptionId[subscription.subscriptionId]?.finalAmount ?? subscription.price : null
  );

  const filteredSubscriptions = useMemo(() => {
    const normalizedKeyword = keyword.trim().toLowerCase();
    return subscriptions.filter((subscription) => {
      const vehicle = vehicleById.get(subscription.customerVehicleId);
      const ticketType = ticketTypeById.get(subscription.ticketTypeId);
      const matchesStatus = statusFilter === "ALL" || subscription.status === statusFilter;
      const matchesKeyword = !normalizedKeyword
        || subscription.subscriptionId.toLowerCase().includes(normalizedKeyword)
        || (vehicle?.licensePlate ?? "").toLowerCase().includes(normalizedKeyword)
        || (ticketType?.name ?? "").toLowerCase().includes(normalizedKeyword);
      return matchesStatus && matchesKeyword;
    });
  }, [keyword, statusFilter, subscriptions, ticketTypeById, vehicleById]);
  const totalPages = Math.max(1, Math.ceil(filteredSubscriptions.length / pageSize));
  const safeCurrentPage = Math.min(currentPage, totalPages);
  const pagedSubscriptions = filteredSubscriptions.slice((safeCurrentPage - 1) * pageSize, safeCurrentPage * pageSize);

  async function loadData() {
    setLoading(true);
    setLoadError("");
    try {
      const nextProfile = await getCustomerPortalProfile();
      const [nextVehicles, nextSubscriptions, nextParkingLots, globalLookups] = await Promise.all([
        getMyCustomerVehicles(),
        getMySubscriptions(),
        getCustomerPortalParkingLots(),
        getCustomerPortalLookups(),
      ]);
      const parkingLotId = nextParkingLots.find((lot) => lot.parkingLotId === form.parkingLotId)?.parkingLotId
        ?? nextParkingLots[0]?.parkingLotId ?? "";
      const [lookups, nextVoucherBanners] = await Promise.all([
        parkingLotId ? getCustomerPortalLookups(parkingLotId) : Promise.resolve({ priceRules: [], ticketTypes: [], vehicleTypes: [] }),
        getCustomerPortalVoucherBanners(parkingLotId || undefined).catch(() => []),
      ]);
      let invoiceEntries: Array<readonly [string, InvoiceSummaryResponse]> = [];
      try {
        const invoices = await getMySubscriptionInvoices(nextSubscriptions.map((subscription) => subscription.subscriptionId));
        const bySubscription = new Map<string, InvoiceSummaryResponse[]>();
        invoices.forEach((invoice) => {
          if (!invoice.subscriptionId) return;
          if (invoice.purpose && invoice.purpose !== "SUBSCRIPTION_PURCHASE") return;
          const group = bySubscription.get(invoice.subscriptionId) ?? [];
          group.push(invoice as InvoiceSummaryResponse);
          bySubscription.set(invoice.subscriptionId, group);
        });
        invoiceEntries = [...bySubscription].map(([subscriptionId, group]) => [
          subscriptionId,
          group.find((invoice) => invoice.status === "UNPAID")
            ?? group.find((invoice) => invoice.status === "PAID")
            ?? group[0],
        ] as const).filter((entry): entry is readonly [string, InvoiceSummaryResponse] => entry[1] !== undefined);
      } catch {
        invoiceEntries = [];
      }
      setProfile(nextProfile);
      setVehicles(nextVehicles);
      setSubscriptions(nextSubscriptions);
      setInvoiceBySubscriptionId(Object.fromEntries(invoiceEntries));
      setVoucherBanners(nextVoucherBanners);
      setParkingLots(nextParkingLots);
      setPriceRules(lookups.priceRules);
      setTicketTypes(lookups.ticketTypes);
      setVehicleTypes(globalLookups.vehicleTypes);
      setPartnerVehicleTypes(lookups.vehicleTypes);
      setForm((current) => ({
        ...current,
        parkingLotId,
        customerVehicleId: current.customerVehicleId || nextVehicles.find((vehicle) => vehicle.status === "ACTIVE")?.customerVehicleId || "",
        ticketTypeId: current.ticketTypeId || defaultRegistrationTicketType(lookups.ticketTypes),
      }));
    } catch (requestError) {
      setLoadError(requestError instanceof Error ? requestError.message : "Không thể tải dữ liệu vé tháng.");
      toast.error(
        requestError instanceof Error ? requestError.message : "Không thể tải dữ liệu vé tháng.",
        "Tải dữ liệu thất bại",
      );
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void loadData();
  }, []);

  useEffect(() => {
    if (!voucherCodeFromUrl) return;
    setForm((current) => current.voucherCode === voucherCodeFromUrl
      ? current
      : { ...current, voucherCode: voucherCodeFromUrl });
  }, [voucherCodeFromUrl]);

  useEffect(() => {
    if (searchParams.get("register") === "true") setRegistrationModalOpen(true);
  }, [searchParams]);

  useEffect(() => {
    if (searchParams.get("walletPayment") === "success") {
      toast.success(
        "Hồ sơ đang được hoàn tất sau khi thanh toán.",
        "Thanh toán bằng ví thành công",
      );
      const nextParams = new URLSearchParams(searchParams);
      nextParams.delete("walletPayment");
      setSearchParams(nextParams, { replace: true });
      void loadData();
      return;
    }
    const vnpayResult = searchParams.get("vnpayResult");
    if (!vnpayResult || handledVnpayReturnRef.current) return;
    handledVnpayReturnRef.current = true;

    if (vnpayResult === "success" && searchParams.get("paymentStatus") === "SUCCESS") {
      toast.success(
        "Hệ thống đang cập nhật vé và yêu cầu thẻ sau thanh toán.",
        "Thanh toán VNPay thành công",
      );
      void loadData();
    } else if (vnpayResult === "cancelled") {
      toast.warning(
        "Hóa đơn vẫn đang chờ; bạn có thể chọn lại VNPay hoặc thanh toán tại quầy.",
        "Đã hủy giao dịch VNPay",
      );
    } else {
      toast.error(
        "Hóa đơn vẫn được giữ ở trạng thái chờ và có thể thực hiện thanh toán lại.",
        "Giao dịch VNPay chưa thành công",
      );
    }

    const nextParams = new URLSearchParams(searchParams);
    ["vnpayResult", "transactionRef", "responseCode", "paymentStatus"].forEach((key) => nextParams.delete(key));
    setSearchParams(nextParams, { replace: true });
  }, [searchParams, setSearchParams, toast]);

  useEffect(() => {
    setCurrentPage(1);
  }, [keyword, pageSize, statusFilter]);

  const changeParkingLot = async (parkingLotId: string) => {
    const requestId = ++lotLookupRequestRef.current;
    setForm((current) => ({ ...current, parkingLotId, ticketTypeId: "", periodQuantity: 1 }));
    setPriceRules([]);
    setTicketTypes([]);
    setPartnerVehicleTypes([]);
    setSubscriptionFormError("");
    clearVoucherQuote();
    if (!parkingLotId) return;
    setLotLookupsLoading(true);
    try {
      const [lookups, scopedVouchers] = await Promise.all([
        getCustomerPortalLookups(parkingLotId),
        getCustomerPortalVoucherBanners(parkingLotId).catch(() => []),
      ]);
      if (requestId !== lotLookupRequestRef.current) return;
      setPriceRules(lookups.priceRules);
      setTicketTypes(lookups.ticketTypes);
      setPartnerVehicleTypes(lookups.vehicleTypes);
      setVoucherBanners(scopedVouchers);
      setForm((current) => ({ ...current, ticketTypeId: defaultRegistrationTicketType(lookups.ticketTypes), periodQuantity: 1 }));
    } catch (error) {
      if (requestId === lotLookupRequestRef.current) {
        setSubscriptionFormError(error instanceof Error ? error.message : "Không thể tải giá vé của bãi xe.");
      }
    } finally {
      if (requestId === lotLookupRequestRef.current) setLotLookupsLoading(false);
    }
  };

  useEffect(() => {
    if (!parkingLotIdFromUrl || form.parkingLotId === parkingLotIdFromUrl) return;
    if (!parkingLots.some((parkingLot) => parkingLot.parkingLotId === parkingLotIdFromUrl)) return;
    void changeParkingLot(parkingLotIdFromUrl);
  }, [form.parkingLotId, parkingLotIdFromUrl, parkingLots]);

  const clearVoucherQuote = () => {
    voucherQuoteRequestRef.current += 1;
    setVoucherQuote(null);
    setVoucherQuoteError("");
    setVoucherQuoteLoading(false);
  };

  const handleQuoteVoucher = async () => {
    const voucherCode = form.voucherCode.trim();
    if (!voucherCode) {
      clearVoucherQuote();
      return;
    }

    if (!form.parkingLotId || !form.customerVehicleId || !form.ticketTypeId || !form.requestedEffectiveFrom) {
      setVoucherQuote(null);
      setVoucherQuoteError("Chọn bãi xe, phương tiện, loại vé và ngày bắt đầu trước khi áp dụng mã ưu đãi.");
      return;
    }

    setVoucherQuoteLoading(true);
    setVoucherQuoteError("");
    const requestId = voucherQuoteRequestRef.current + 1;
    voucherQuoteRequestRef.current = requestId;
    try {
      const quote = await quoteMySubscriptionVoucher({ ...form, voucherCode });
      if (requestId !== voucherQuoteRequestRef.current) return;
      setVoucherQuote(quote);
    } catch (error) {
      if (requestId !== voucherQuoteRequestRef.current) return;
      const message = error instanceof Error ? error.message : "Không thể kiểm tra mã ưu đãi.";
      setVoucherQuote(null);
      setVoucherQuoteError(
        message === "Dữ liệu gửi lên không hợp lệ."
          ? "Mã chưa áp dụng được cho thông tin đã chọn. Vui lòng kiểm tra điều kiện hoặc thử mã khác."
          : message,
      );
    } finally {
      if (requestId === voucherQuoteRequestRef.current) setVoucherQuoteLoading(false);
    }
  };

  useEffect(() => {
    setRegistrationSpacePickerOpen(false);
  }, [registrationSpaceKey]);
  useEffect(() => {
    if (!registrationModalOpen || !registrationSpacePickerOpen || registrationSpacesError) return undefined;
    const timer = window.setInterval(() => void registrationHold.refresh().catch(() => {}), 5000);
    return () => window.clearInterval(timer);
  }, [registrationModalOpen, registrationSpacePickerOpen, registrationSpacesError, registrationHold.refresh]);
  const handleCreate = async () => {
    if (saving) return;
    setSaving(true);
    setSubscriptionFormError("");
    try {
      if (!form.customerVehicleId) {
        throw new Error("Vui lòng chọn xe đăng ký.");
      }
      if (!form.parkingLotId) {
        throw new Error("Vui lòng chọn bãi xe đăng ký.");
      }
      if (!form.ticketTypeId) {
        throw new Error("Vui lòng chọn loại vé.");
      }
      if (!form.requestedEffectiveFrom) {
        throw new Error("Vui lòng chọn ngày bắt đầu.");
      }
      const holdFields = await registrationHold.prepareSubmission();
      await createMySubscription({ ...form, ...holdFields }, typeof crypto !== "undefined" && "randomUUID" in crypto ? crypto.randomUUID() : `${Date.now()}-${Math.random().toString(36).slice(2)}`);
      registrationHold.markSubmitted();
      toast.success(
        "Yêu cầu đang chờ nhân viên phê duyệt.",
        "Đã gửi đăng ký vé",
      );
      if (profile) {
        setSubscriptions(await getMySubscriptions());
      }
      closeRegistrationModal();
    } catch (requestError) {
      const message = requestError instanceof Error
        ? requestError.message
        : "Không thể gửi yêu cầu đăng ký vé.";
      setSubscriptionFormError(message);
      registrationHold.resumeAfterFailure();
      void registrationHold.refresh().catch(() => {});
      toast.error(
        message,
        message.includes("Ngày bắt đầu") ? "Ngày bắt đầu chưa hợp lệ" : "Đăng ký không thành công",
      );
    } finally {
      setSaving(false);
    }
  };

  const openPaymentInvoice = async (
    invoice: InvoiceSummaryResponse,
    context: CustomerPaymentContext,
  ) => {
    setPaymentModalOpen(true);
    setPaymentChoice("WALLET");
    setPaymentContext(context);
    setPaymentInvoice(invoice);
    setWalletBalance(null);
    setPaymentError("");
    setPaymentLoading(true);

    try {
      const walletResponse = await getMyWallet();
      setWalletBalance(Number(walletResponse.data.availableBalance));
    } catch (requestError) {
      setPaymentError(requestError instanceof Error ? requestError.message : "Không thể tải thông tin thanh toán.");
    } finally {
      setPaymentLoading(false);
    }
  };

  const handleOpenPayment = async (
    subscription: CustomerPortalSubscription,
    context: CustomerPaymentContext = "SUBSCRIPTION",
  ) => {
    setPaymentModalOpen(true);
    setPaymentChoice("WALLET");
    setPaymentContext(context);
    setPaymentInvoice(null);
    setWalletBalance(null);
    setPaymentError("");
    setPaymentLoading(true);

    try {
      const [invoice, walletResponse] = await Promise.all([
        context === "PHYSICAL_CARD"
          ? getMySubscriptionCardDepositInvoice(subscription.subscriptionId)
          : getMySubscriptionInvoice(subscription.subscriptionId),
        getMyWallet(),
      ]);
      if (!invoice || invoice.status !== "UNPAID") {
        throw new Error(context === "PHYSICAL_CARD"
          ? "Không tìm thấy hóa đơn cọc thẻ đang chờ thanh toán."
          : "Không tìm thấy hóa đơn đang chờ thanh toán của đăng ký này.");
      }
      setPaymentInvoice(invoice);
      setWalletBalance(Number(walletResponse.data.availableBalance));
    } catch (requestError) {
      setPaymentError(requestError instanceof Error ? requestError.message : "Không thể tải hóa đơn đăng ký.");
    } finally {
      setPaymentLoading(false);
    }
  };

  const handleRequestPhysicalCard = async (subscription: CustomerPortalSubscription) => {
    if (physicalCardRequestingId) return;
    setPhysicalCardRequestingId(subscription.subscriptionId);
    try {
      const invoice = await requestMySubscriptionPhysicalCard(subscription.subscriptionId);
      if (invoice.status === "UNPAID") {
        await openPaymentInvoice(invoice, "PHYSICAL_CARD");
      } else {
        toast.success(
          "Yêu cầu thẻ đã được ghi nhận. Hệ thống đang giữ thẻ khả dụng cho bạn.",
          "Đã yêu cầu thẻ vật lý",
        );
        await loadData();
      }
    } catch (requestError) {
      toast.error(
        requestError instanceof Error ? requestError.message : "Không thể gửi yêu cầu cấp thẻ vật lý.",
        "Yêu cầu thẻ thất bại",
      );
    } finally {
      setPhysicalCardRequestingId("");
    }
  };

  const handleSubmitPayment = async () => {
    if (!paymentInvoice) return;

    if (paymentChoice === "AT_COUNTER") {
      setPaymentModalOpen(false);
      toast.info(
        `Hóa đơn ${paymentInvoice.invoiceNo} sẽ được nhân viên xác nhận sau khi nhận tiền.`,
        "Đã chọn thanh toán tại quầy",
      );
      return;
    }

    if (paymentChoice === "WALLET") {
      const amount = Number(paymentInvoice.finalAmount);
      if (walletBalance === null) {
        setPaymentError("Không tải được số dư ví. Vui lòng thử lại.");
        return;
      }
      if (walletBalance < amount) {
        setPaymentModalOpen(false);
        navigate(`/customer/wallet/topup?invoiceId=${encodeURIComponent(paymentInvoice.invoiceId)}`);
        return;
      }

      setPaymentLoading(true);
      setPaymentError("");
      const keyName = `wallet-payment-idempotency:${paymentInvoice.invoiceId}`;
      const paymentKey = sessionStorage.getItem(keyName) ?? crypto.randomUUID();
      sessionStorage.setItem(keyName, paymentKey);
      try {
        await payInvoiceByWallet(paymentInvoice.invoiceId, paymentKey);
        sessionStorage.removeItem(keyName);
        setPaymentModalOpen(false);
        toast.success(
          paymentContext === "PHYSICAL_CARD"
            ? "Tiền cọc đã được ghi nhận. Hệ thống đang giữ thẻ khả dụng cho bạn."
            : paymentContext === "RENEWAL"
              ? "Thời hạn mới đã được nối tiếp trên vé hiện tại; QR và thẻ cũ vẫn được giữ nguyên."
              : "Hồ sơ đang được hoàn tất sau khi thanh toán.",
          "Thanh toán bằng ví thành công",
        );
        await loadData();
      } catch (requestError) {
        setPaymentError(requestError instanceof Error ? requestError.message : "Không thể thanh toán bằng ví.");
      } finally {
        setPaymentLoading(false);
      }
      return;
    }

    if (Number(paymentInvoice.finalAmount) < VNPAY_MINIMUM_AMOUNT) {
      setPaymentError("VNPay Sandbox chỉ nhận hóa đơn từ 10.000 đồng. Vui lòng chọn thanh toán tại quầy.");
      return;
    }

    setPaymentLoading(true);
    setPaymentError("");
    try {
      const response = await createVnpayInvoicePayment(
        paymentInvoice.invoiceId,
        "/customer/subscriptions",
      );
      window.location.assign(response.data.paymentUrl);
    } catch (requestError) {
      setPaymentError(requestError instanceof Error ? requestError.message : "Không thể tạo giao dịch VNPay.");
      setPaymentLoading(false);
    }
  };

  const currentVehicle = detailSubscription ? vehicleById.get(detailSubscription.customerVehicleId) : undefined;
  const currentTicketType = detailSubscription ? ticketTypeById.get(detailSubscription.ticketTypeId) : undefined;
  const currentEffectiveFrom = getDisplayEffectiveFrom(detailSubscription);
  const currentEffectiveFromValue = toDateInputValue(currentEffectiveFrom);
  const isDetailSubscriptionActive = detailSubscription?.status === "ACTIVE";
  const detailPeriod = getSubscriptionPeriod(currentEffectiveFromValue, detailSubscription?.effectiveTo);
  const detailDaysLeft = isDetailSubscriptionActive ? detailPeriod?.remainingDays : null;
  const detailRemainingPercent = isDetailSubscriptionActive ? detailPeriod?.remainingPercent ?? 0 : 0;

  const renderActionMenu = (subscription: CustomerPortalSubscription, onTicket = false) => {
    const closeMenu = (element: HTMLElement) => {
      element.closest("details")?.removeAttribute("open");
    };
    const itemClass = "tw-flex tw-w-full tw-items-center tw-gap-2 tw-border-0 tw-bg-transparent tw-px-3 tw-py-2 tw-text-left tw-text-[0.76rem] tw-font-semibold tw-text-[#24344f] hover:tw-bg-[#eef5ff] disabled:tw-cursor-not-allowed disabled:tw-opacity-50";
    const canRequestCard = subscription.status === "ACTIVE"
      && (!subscription.physicalCardStatus || subscription.physicalCardStatus === "NOT_REQUESTED");
    const canPayCardDeposit = subscription.status === "ACTIVE"
      && subscription.physicalCardStatus === "PAYMENT_PENDING"
      && canPaySubscription;

    return <details className="tw-relative open:tw-z-30" name="subscription-actions" onClick={(event) => event.stopPropagation()}>
      <summary className={`tw-flex tw-h-7 tw-cursor-pointer tw-list-none tw-items-center tw-justify-center tw-gap-2 tw-rounded-md tw-border tw-border-solid tw-px-3 tw-text-[0.72rem] tw-font-semibold [&::-webkit-details-marker]:tw-hidden ${onTicket ? "tw-border-white/35 tw-bg-white/10 tw-text-white hover:tw-bg-white/20" : "tw-border-[#b9d3fb] tw-bg-white tw-text-[#0756d8] hover:tw-bg-[#eef5ff]"}`}>
        <i className="fas fa-ellipsis-h" />Thao tác<i className="fas fa-chevron-down tw-text-[0.55rem]" />
      </summary>
      <div className="tw-absolute tw-right-0 tw-top-[calc(100%+6px)] tw-z-50 tw-min-w-[218px] tw-overflow-hidden tw-rounded-lg tw-border tw-border-solid tw-border-[#dce5f0] tw-bg-white tw-py-1 tw-shadow-[0_14px_34px_rgba(17,42,81,0.2)]">
        {canMessageParkingLot && subscription.parkingLotId ? <button className={itemClass} disabled={Boolean(chatOpeningSubscriptionId)} type="button" onClick={(event) => { closeMenu(event.currentTarget); void messageParkingLot(subscription); }}><i className="far fa-comment-dots tw-w-4 tw-text-center tw-text-[#1263e9]" />{chatOpeningSubscriptionId === subscription.subscriptionId ? "Đang mở hội thoại..." : "Nhắn tin với bãi xe"}</button> : null}
        {subscription.status === "PENDING_PAYMENT" && canPaySubscription ? <button className={itemClass} type="button" onClick={(event) => { closeMenu(event.currentTarget); void handleOpenPayment(subscription); }}><i className="fas fa-wallet tw-w-4 tw-text-center tw-text-[#1263e9]" />Thanh toán vé</button> : null}
        {subscription.spaceSelectionRequired && !subscription.spaceSelectionConfirmedAt && subscription.status === "PENDING_SPACE" ? <button className={itemClass} type="button" onClick={(event) => { closeMenu(event.currentTarget); setSpaceSelectionSubscriptionId(subscription.subscriptionId); }}><i className="fas fa-map-marker-alt tw-w-4 tw-text-center tw-text-[#1263e9]" />Chọn vị trí</button> : null}
        {canRequestCard ? <button className={itemClass} disabled={physicalCardRequestingId === subscription.subscriptionId} type="button" onClick={(event) => { closeMenu(event.currentTarget); void handleRequestPhysicalCard(subscription); }}><i className="far fa-credit-card tw-w-4 tw-text-center tw-text-[#1263e9]" />{physicalCardRequestingId === subscription.subscriptionId ? "Đang gửi yêu cầu..." : "Yêu cầu thẻ vật lý"}</button> : null}
        {canPayCardDeposit ? <button className={itemClass} type="button" onClick={(event) => { closeMenu(event.currentTarget); void handleOpenPayment(subscription, "PHYSICAL_CARD"); }}><i className="fas fa-money-check-alt tw-w-4 tw-text-center tw-text-[#1263e9]" />Thanh toán cọc thẻ</button> : null}
        {canRenewSubscription(subscription) ? <button className={itemClass} type="button" onClick={(event) => { closeMenu(event.currentTarget); openRenewalModal(subscription); }}><i className="fas fa-calendar-plus tw-w-4 tw-text-center tw-text-[#1263e9]" />Gia hạn vé</button> : null}
        {subscription.status === "ACTIVE" ? <button className={itemClass} disabled={qrActionLoading} type="button" onClick={(event) => { closeMenu(event.currentTarget); void toggleSubscriptionAccess(subscription); }}><i className={`fas ${subscription.accessBlocked ? "fa-unlock" : "fa-lock"} tw-w-4 tw-text-center ${subscription.accessBlocked ? "tw-text-emerald-600" : "tw-text-amber-600"}`} />{subscription.accessBlocked ? "Kích hoạt lại vé" : "Khóa vé đang sử dụng"}</button> : null}
      </div>
    </details>;
  };

  return (
    <CustomerPortalLayout>
      <div className="min-[1440px]:tw-px-7">
      {subscriptionVoucherBanners.length > 0 ? <div className="tw-mb-5"><VoucherPromotionBanner vouchers={subscriptionVoucherBanners} /></div> : null}
      <header className="tw-mb-5 tw-flex tw-items-center tw-justify-between tw-gap-6 max-[640px]:tw-flex-wrap">
        <div>
          <span className="tw-block tw-text-[0.75rem] tw-font-semibold tw-leading-4 tw-tracking-[0.04em] tw-text-[#1263e9]">DỊCH VỤ ĐỊNH KỲ</span>
          <h1 className="tw-m-0 tw-mt-1.5 tw-font-[Cambria,Georgia,serif] tw-text-[clamp(2.25rem,3.4vw,3.25rem)] tw-font-bold tw-leading-[1.1] tw-text-[#0b1c3d]">Vé tháng của tôi</h1>
          <div className="tw-mt-1 tw-flex tw-flex-wrap tw-items-center tw-gap-4"><p className="tw-m-0 tw-text-[0.94rem] tw-font-medium tw-text-[#61738e]">Quản lý hành trình định kỳ trong một không gian rõ ràng.</p><UserGuideHelpButton enabled={subscriptionGuideEnabled} guideCode="CUSTOMER_SUBSCRIPTION_REGISTER" /></div>
        </div>
        {canRegisterSubscription ? <button data-user-guide-anchor="CUSTOMER.SUBSCRIPTION.OPEN_REGISTER" className="tw-inline-flex tw-h-11 tw-shrink-0 tw-items-center tw-gap-2 tw-rounded-md tw-border-0 tw-bg-[linear-gradient(135deg,#146cf3,#0756d8)] tw-px-5 tw-text-[0.84rem] tw-font-semibold tw-text-white tw-shadow-[0_10px_20px_rgba(20,99,230,0.2)] disabled:tw-opacity-60" type="button" disabled={!profile || saving} onClick={openRegistrationModal}><i className="fas fa-plus" />Đăng ký vé mới</button> : null}
      </header>

      {loadError ? <div role="alert" className="tw-mb-4 tw-rounded-lg tw-border tw-border-solid tw-border-red-200 tw-bg-red-50 tw-p-3 tw-text-sm tw-text-red-700">{loadError}</div> : null}
      <section aria-label="Tổng quan vé tháng" className="tw-grid tw-grid-cols-[minmax(0,1.3fr)_minmax(0,1fr)] tw-gap-4 max-[1100px]:tw-grid-cols-1">
        <article aria-label="Thông tin vé tháng" className="tw-relative tw-min-w-0 tw-text-white [filter:drop-shadow(0_6px_9px_rgba(4,24,64,0.16))]">
          <SubscriptionTicketFrame />
          <div className="vm-subscription-ticket-layout tw-relative tw-grid tw-min-h-[296px] tw-grid-cols-[52%_48%]">
            <div className="vm-subscription-ticket-main tw-min-w-0 tw-py-6 tw-pl-7 tw-pr-4">
              <span className="tw-inline-flex tw-items-center tw-gap-2 tw-text-[0.84rem] tw-font-normal tw-text-[#f7ce68]"><SubscriptionIcon name="ticket" className="!tw-h-6 !tw-w-6" />{detailSubscription && !isDetailSubscriptionActive ? "Chi tiết vé tháng" : "Vé tháng đang sử dụng"}</span>
              <h2 className="tw-m-0 tw-mt-2 tw-text-[1.18rem] tw-font-semibold tw-leading-snug tw-text-white">{loading ? "Đang tải vé đăng ký..." : currentTicketType?.name ?? (detailSubscription ? "Vé đăng ký" : "Chưa có vé đăng ký")}</h2>
              {detailSubscription?.parkingLotId ? <p className="tw-m-0 tw-mt-1 tw-text-[0.72rem] tw-text-[#b8c6db]">Bãi xe: {parkingLotById.get(detailSubscription.parkingLotId)?.name ?? "Không còn hoạt động"}</p> : null}
              <div className="tw-mt-3 tw-flex tw-flex-wrap tw-items-center tw-gap-x-2 tw-gap-y-2">
                <strong className="tw-whitespace-nowrap tw-rounded-[4px] tw-border tw-border-solid tw-border-[#b5c6da] tw-px-2.5 tw-py-1 tw-text-[1.1rem] tw-font-semibold tw-leading-tight">{currentVehicle?.licensePlate ?? "--"}</strong>
                <span className="tw-min-w-0 tw-text-[0.76rem] tw-font-normal tw-text-[#e0e7f2]">{[currentVehicle?.brand, currentVehicle?.vehicleTypeId ? vehicleTypeById.get(currentVehicle.vehicleTypeId)?.name : undefined].filter(Boolean).join(" · ") || "Chưa gán phương tiện"}</span>
              </div>
              <SubscriptionParkingLocation location={detailSubscription?.parkingLocation} className="tw-mt-3 tw-text-[0.74rem] tw-text-[#e0e7f2]" />
              <div className="tw-mt-4 tw-grid tw-grid-cols-[minmax(0,.8fr)_minmax(0,1.4fr)] tw-gap-2">
                <span className="tw-min-w-0"><small className="tw-block tw-text-[0.72rem] tw-font-normal tw-text-[#b8c6db]">Mã vé</small><span title={detailSubscription?.subscriptionId} className="tw-mt-1 tw-block tw-break-words tw-text-[0.8rem] tw-font-normal">{compactCode(detailSubscription?.subscriptionId)}</span></span>
                <span><small className="tw-block tw-text-[0.72rem] tw-font-normal tw-text-[#b8c6db]">{isDetailSubscriptionActive || detailSubscription?.effectiveFrom ? "Hiệu lực" : "Thời gian dự kiến"}</small><span className="tw-mt-1 tw-block tw-text-[0.77rem] tw-font-normal tw-leading-5">{detailSubscription ? formatDateRange(currentEffectiveFromValue, detailSubscription.effectiveTo) : "--"}</span></span>
              </div>
              <div className="tw-mt-3 tw-border-0 tw-border-t tw-border-solid tw-border-white/25 tw-pt-2.5">
                <small className="tw-block tw-text-[0.72rem] tw-font-normal tw-text-[#b8c6db]">{detailInvoice ? "Đã thanh toán" : "Tổng phí"}</small>
                <strong className="tw-mt-1 tw-block tw-text-[1.5rem] tw-font-semibold tw-leading-tight tw-text-[#f7ce68]">{getSubscriptionTotal(detailSubscription) != null ? formatCurrency(getSubscriptionTotal(detailSubscription)) : "--"}</strong>
                {detailInvoice && detailInvoice.discountAmount > 0 ? <small className="tw-mt-1 tw-block tw-text-[0.68rem] tw-font-normal tw-text-[#b8c6db]">Giá gốc {formatCurrency(detailInvoice.amount)} · Giảm {formatCurrency(detailInvoice.discountAmount)}</small> : null}
              </div>
            </div>
            <div className="vm-subscription-ticket-aside tw-relative tw-flex tw-min-w-0 tw-flex-col tw-py-5 tw-pl-4 tw-pr-6">
              <div className="tw-flex tw-min-h-8 tw-justify-end">{detailSubscription ? <SubscriptionStatusPill accessBlocked={detailSubscription.accessBlocked === true} status={detailSubscription.status} onTicket /> : null}</div>
              <div className="tw-relative tw-z-[1] tw-mt-5 tw-flex tw-items-center tw-justify-center tw-gap-3"><span className="!tw-font-[Cambria,Georgia,serif] tw-text-[4.5rem] tw-font-normal tw-leading-none tw-text-[#f7ce68]">{detailDaysLeft ?? "--"}</span><span className="tw-text-[1.05rem] tw-font-normal tw-leading-6 tw-text-white">ngày<br />còn lại</span></div>
              <div className="tw-mt-auto tw-h-[62px] tw-overflow-hidden"><PortalTicketArtwork className="tw-pointer-events-none tw-h-full tw-w-full tw-text-[#c9b170]/30 [transform:scaleX(1.8)]" /></div>
              <SubscriptionProgress percent={detailRemainingPercent} />
              <div className="tw-mt-1.5 tw-flex tw-items-center tw-justify-between tw-gap-2 tw-text-[0.66rem] tw-font-normal tw-text-[#c8d4e6]"><span>{isDetailSubscriptionActive && detailPeriod ? `${detailPeriod.elapsedDays} ngày đã qua` : "-- ngày đã qua"}</span><span>{detailPeriod ? `${detailPeriod.totalDays} ngày` : "-- ngày"}</span></div>
              <div className="tw-mt-3 tw-flex tw-flex-wrap tw-justify-end tw-gap-2">
                <button disabled={detailSubscription?.status !== "ACTIVE"} className="tw-inline-flex tw-h-7 tw-w-fit tw-items-center tw-justify-center tw-gap-2 tw-rounded-md tw-border tw-border-solid tw-border-[#f7ce68]/70 tw-bg-[#f7ce68]/10 tw-px-3 tw-text-[0.72rem] tw-font-semibold tw-text-[#f7ce68] hover:tw-bg-[#f7ce68]/20 disabled:tw-cursor-not-allowed disabled:tw-opacity-40" type="button" onClick={() => { if (detailSubscription) void openQrModal(detailSubscription); }}>
                  <i className="fas fa-qrcode" />QR
                </button>
                {detailSubscription ? renderActionMenu(detailSubscription, true) : null}
              </div>
            </div>
          </div>
        </article>
        <div className="vm-subscription-stat-grid tw-grid tw-grid-cols-2 tw-gap-3">
          <SubscriptionStat icon="ticket" label="Vé đang hoạt động" value={String(subscriptions.filter((item) => item.status === "ACTIVE").length).padStart(2, "0")} />
          <SubscriptionStat icon="calendar" label="Ngày còn lại" value={activeDaysLeft ?? "--"} />
          <SubscriptionStat icon="clock" label="Chờ xử lý" value={String(pendingCount).padStart(2, "0")} />
          <SubscriptionStat icon="wallet" label="Đã thanh toán vé hiệu lực" value={formatCurrency(activeTotal)} monetary />
        </div>
      </section>


      <div className="tw-mt-5">
        <section className="tw-min-w-0 tw-overflow-visible tw-rounded-[14px] tw-border tw-border-solid tw-border-[#e0e4ec] tw-bg-white tw-p-4 tw-shadow-[0_2px_5px_rgba(18,48,88,0.065)]">
          <div className="tw-flex tw-flex-wrap tw-items-center tw-justify-between tw-gap-3">
            <h2 className="tw-m-0 tw-text-[1.05rem] tw-font-bold tw-text-[#12213d]">Lịch sử đăng ký</h2>
            <div className="tw-flex tw-min-w-0 tw-flex-wrap tw-items-center tw-gap-3">
              <SelectMenu ariaLabel="Lọc trạng thái vé" className="!tw-w-[190px] max-[640px]:!tw-w-full" options={[{ label: "Tất cả trạng thái", value: "ALL" }, { label: "Đang hoạt động", value: "ACTIVE" }, { label: "Chờ duyệt", value: "PENDING" }, { label: "Chờ thanh toán", value: "PENDING_PAYMENT" }, { label: "Chờ chọn vị trí", value: "PENDING_SPACE" }, { label: "Hết hạn", value: "EXPIRED" }, { label: "Đã hủy", value: "CANCELLED" }, { label: "Từ chối", value: "REJECTED" }]} portal searchable={false} triggerClassName="!tw-h-10 !tw-text-[0.78rem] !tw-font-normal" value={statusFilter} onChange={setStatusFilter} />
              <label className="tw-relative"><i className="fas fa-search tw-pointer-events-none tw-absolute tw-left-3 tw-top-1/2 [transform:translateY(-50%)] tw-text-[#7a8ba4]" /><input aria-label="Tìm biển số hoặc mã vé" className="tw-h-10 tw-w-[218px] max-[1300px]:tw-w-[180px] max-[640px]:tw-w-full tw-rounded-md tw-border tw-border-solid tw-border-[#dce5f0] tw-pl-9 tw-pr-3 tw-text-[0.78rem] tw-font-normal tw-text-[#334a6e] placeholder:tw-text-[#91a0b6]" value={keyword} onChange={(event) => setKeyword(event.target.value)} placeholder="Tìm biển số, mã vé..." /></label>
            </div>
          </div>

          <div className="tw-mt-4 tw-grid tw-gap-2">
            {pagedSubscriptions.map((subscription) => {
              const vehicle = vehicleById.get(subscription.customerVehicleId);
              const ticketType = ticketTypeById.get(subscription.ticketTypeId);
              const selected = selectedSubscriptionId === subscription.subscriptionId;
              return (
                <article key={subscription.subscriptionId} aria-label={"Xem chi tiết vé " + compactCode(subscription.subscriptionId)} aria-pressed={selected} className={["tw-grid tw-min-h-[94px] tw-grid-cols-[48px_minmax(0,1.1fr)_minmax(0,1fr)_minmax(0,1.25fr)_minmax(124px,.6fr)_minmax(176px,.8fr)] max-[1300px]:tw-grid-cols-[38px_minmax(0,1fr)_minmax(0,.85fr)_minmax(0,1.15fr)_112px_176px] max-[760px]:tw-grid-cols-[38px_minmax(0,1fr)_minmax(0,1fr)] tw-items-center tw-gap-x-3 tw-gap-y-2 tw-rounded-xl tw-border tw-border-solid tw-p-3 tw-transition", selected ? "tw-border-[#1263e9] tw-bg-[#f4f8ff]" : "tw-border-[#e0e3e9] tw-bg-white hover:tw-border-[#b9d3fb]"].join(" ")} role="button" tabIndex={0} title={"Xem vé " + subscription.subscriptionId} onClick={() => setSelectedSubscriptionId(subscription.subscriptionId)} onKeyDown={(event) => { if (event.target !== event.currentTarget) return; if (event.key === "Enter" || event.key === " ") { event.preventDefault(); setSelectedSubscriptionId(subscription.subscriptionId); } }}>
                  <span className={["tw-grid tw-h-12 tw-w-12 tw-place-items-center tw-rounded-full max-[1300px]:tw-h-9 max-[1300px]:tw-w-9", subscription.accessBlocked ? "tw-bg-[#fff5e6] tw-text-[#b45309]" : subscription.status === "ACTIVE" ? "tw-bg-[#edf7f0] tw-text-[#438c76]" : subscription.status?.startsWith("PENDING") ? "tw-bg-[#fff5e6] tw-text-[#e69a49]" : "tw-bg-[#f3f3f3] tw-text-[#777777]"].join(" ")}><SubscriptionIcon name="ticket" /></span>
                  <span className="tw-min-w-0"><strong title={subscription.subscriptionId} className="tw-block tw-truncate tw-text-[0.82rem] tw-font-semibold tw-text-[#17233e]">{compactCode(subscription.subscriptionId)}</strong><small title={ticketType?.name} className="tw-mt-1 tw-block tw-truncate tw-text-[0.72rem] tw-font-normal tw-text-[#4b5668]">{ticketType?.name ?? "Vé đăng ký"}</small><small className="tw-block tw-truncate tw-text-[0.68rem] tw-text-[#64748b]">{subscription.parkingLotId ? parkingLotById.get(subscription.parkingLotId)?.name ?? "Bãi ngừng hoạt động" : "Chưa xác định bãi"}</small></span>
                  <span className="tw-min-w-0 tw-border-0 tw-border-l tw-border-solid tw-border-[#edf0f3] tw-pl-3"><strong className="tw-block tw-whitespace-nowrap tw-text-[0.82rem] tw-font-semibold tw-text-[#17233e]">{vehicle?.licensePlate ?? "--"}</strong><small title={vehicleLabel(vehicle, vehicleTypeById)} className="tw-mt-1 tw-block tw-truncate tw-text-[0.72rem] tw-font-normal tw-text-[#4b5668]">{[vehicle?.brand, vehicle?.vehicleTypeId ? vehicleTypeById.get(vehicle.vehicleTypeId)?.name : undefined].filter(Boolean).join(" · ") || "--"}</small></span>
                  <span className="tw-min-w-0 tw-border-0 tw-border-l tw-border-solid tw-border-[#edf0f3] tw-pl-3 max-[640px]:tw-col-start-2">
                    <span className="tw-flex tw-flex-wrap tw-gap-x-1 tw-text-[0.7rem] tw-font-semibold tw-leading-5 tw-text-[#17233e]"><span className="tw-whitespace-nowrap">{formatDate(toDateInputValue(getDisplayEffectiveFrom(subscription)) ?? subscription.requestedEffectiveFrom)}</span><span className="tw-whitespace-nowrap">— {subscription.effectiveTo ? formatDate(subscription.effectiveTo) : "Chưa xác định"}</span></span>
                    <small className="tw-mt-1 tw-block tw-text-[0.72rem] tw-font-normal tw-text-[#4b5668]">{getSubscriptionTotal(subscription) != null ? formatCurrency(getSubscriptionTotal(subscription)) : "Chưa xác định phí"}</small>
                    <SubscriptionParkingLocation location={subscription.parkingLocation} className="tw-mt-1 tw-text-[0.68rem] tw-text-[#64748b]" />
                  </span>
                  <span className="tw-flex tw-min-w-0 tw-justify-center tw-border-0 tw-border-l tw-border-solid tw-border-[#edf0f3] tw-pl-3 max-[760px]:tw-col-start-2 max-[760px]:tw-justify-start">
                    <SubscriptionStatusPill accessBlocked={subscription.accessBlocked === true} status={subscription.status} />
                  </span>
                  <span className="tw-grid tw-justify-items-end tw-gap-1.5 max-[760px]:tw-col-span-2 max-[760px]:tw-col-start-2 max-[760px]:tw-w-full">
                    <span className="tw-flex tw-items-center tw-justify-end tw-gap-2">
                      <button className="tw-inline-flex tw-h-7 tw-items-center tw-gap-1.5 tw-rounded-md tw-border tw-border-solid tw-border-[#b9d3fb] tw-bg-white tw-px-3 tw-text-[0.72rem] tw-font-semibold tw-text-[#0756d8] hover:tw-bg-[#eef5ff] disabled:tw-cursor-not-allowed disabled:tw-opacity-40" disabled={subscription.status !== "ACTIVE"} type="button" onClick={(event) => { event.stopPropagation(); void openQrModal(subscription); }}><i className="fas fa-qrcode" />QR</button>
                      {renderActionMenu(subscription)}
                    </span>
                    {subscription.status === "ACTIVE" && ["RESERVED", "WAITING_INVENTORY", "ASSIGNED"].includes(subscription.physicalCardStatus ?? "") ? <small className="tw-text-right tw-text-[0.62rem] tw-font-semibold tw-leading-4 tw-text-[#52627a]">{physicalCardStatusLabel(subscription)}</small> : null}
                  </span>
                </article>
              );
            })}
            {!loading && filteredSubscriptions.length === 0 ? <p className="tw-my-8 tw-text-center tw-text-[0.8rem] tw-font-semibold tw-text-[#7a8ba4]">Chưa có vé phù hợp với bộ lọc.</p> : null}
            {loading ? <p className="tw-my-8 tw-text-center tw-text-[0.8rem] tw-font-semibold tw-text-[#7a8ba4]">Đang tải dữ liệu...</p> : null}
          </div>

          <PortalPagination currentPage={safeCurrentPage} pageSize={pageSize} totalRecords={filteredSubscriptions.length} onPageChange={setCurrentPage} onPageSizeChange={setPageSize} />
        </section>

        <Modal description="Chọn phương tiện và gói phù hợp với bạn." onClose={closeRegistrationModal} open={registrationModalOpen && !vehicleModalOpen && !registrationSpacePickerOpen} title="Đăng ký vé mới" width="lg">
        <div data-user-guide-anchor="CUSTOMER.SUBSCRIPTION.MODAL" className="tw-min-w-0 tw-max-w-full [&_select]:tw-w-full [&_input]:tw-w-full [&_label]:tw-min-w-0">
          {subscriptionFormError ? <div className="tw-mt-3 tw-flex tw-gap-2 tw-rounded-md tw-border tw-border-solid tw-border-red-200 tw-bg-red-50 tw-p-3 tw-text-[0.76rem] tw-font-medium tw-text-red-700" role="alert"><i className="fas fa-exclamation-circle tw-mt-0.5" /><span>{subscriptionFormError}</span></div> : null}
          <div className="tw-mt-3 tw-grid tw-gap-2.5">
            <div data-user-guide-anchor="CUSTOMER.SUBSCRIPTION.PARKING_LOT" className="tw-grid tw-gap-1 tw-text-[0.72rem] tw-font-normal tw-text-[#263044]"><span>Bãi xe đăng ký</span>
              <SelectMenu ariaLabel="Chọn bãi xe" options={[{ label: "Chọn bãi xe", value: "" }, ...parkingLots.map((lot) => ({ label: `${lot.name}${lot.addressDisplay ? ` · ${lot.addressDisplay}` : ""}`, value: lot.parkingLotId }))]} portal triggerClassName="!tw-h-10 !tw-text-[0.78rem] !tw-font-normal" triggerLabel={selectedParkingLot?.name} value={form.parkingLotId} onChange={(value) => { void changeParkingLot(value); }} />
              {selectedParkingLot?.addressDisplay ? <small className="tw-break-words tw-text-[0.66rem] tw-leading-5 tw-text-[#64748b]">{selectedParkingLot.addressDisplay}</small> : null}
              {lotLookupsLoading ? <small className="tw-text-[#64748b]">Đang tải giá vé của bãi...</small> : null}
              {!loading && parkingLots.length === 0 ? <small className="tw-text-amber-700">Hiện chưa có bãi xe đang hoạt động để đăng ký.</small> : null}
            </div>
            <div data-user-guide-anchor="CUSTOMER.SUBSCRIPTION.VEHICLE" className="tw-grid tw-gap-1 tw-text-[0.72rem] tw-font-normal tw-text-[#263044]"><div className="tw-flex tw-items-center tw-justify-between tw-gap-2"><span>Phương tiện</span>
              {canCreateVehicle ? <button data-user-guide-anchor="CUSTOMER.SUBSCRIPTION.ADD_VEHICLE" type="button" disabled={saving || loading} onClick={() => setVehicleModalOpen(true)} className="tw-inline-flex tw-items-center tw-gap-1.5 tw-rounded-md tw-border tw-border-solid tw-border-brand-200 tw-bg-brand-50 tw-px-2.5 tw-py-1.5 tw-text-xs tw-font-bold tw-text-vm-primary disabled:tw-opacity-50"><i className="fas fa-plus" aria-hidden="true" />Thêm mới</button> : null}
              </div>
              <span className="tw-relative"><SubscriptionIcon name="vehicle" className="tw-pointer-events-none tw-absolute tw-left-3 tw-top-3 tw-z-[1] !tw-h-4 !tw-w-4 tw-text-[#677181]" /><SelectMenu ariaLabel="Chọn xe đăng ký vé" options={[{ label: "Chọn xe", value: "" }, ...activeVehicles.map((vehicle) => ({ label: vehicleLabel(vehicle, vehicleTypeById), value: vehicle.customerVehicleId }))]} portal triggerClassName="!tw-h-10 !tw-pl-10 !tw-text-[0.78rem] !tw-font-normal" value={form.customerVehicleId} onChange={(value) => { setSubscriptionFormError(""); clearVoucherQuote(); setForm((current) => ({ ...current, customerVehicleId: value })); }} /></span>
            </div>
            <div data-user-guide-anchor="CUSTOMER.SUBSCRIPTION.TICKET_TYPE" className="tw-grid tw-gap-1 tw-text-[0.72rem] tw-font-normal tw-text-[#263044]"><span>Loại vé</span>
              <span className="tw-relative"><SubscriptionIcon name="ticket" className="tw-pointer-events-none tw-absolute tw-left-3 tw-top-3 tw-z-[1] !tw-h-4 !tw-w-4 tw-text-[#677181]" /><SelectMenu ariaLabel="Chọn loại vé" options={[{ label: "Chọn loại vé", value: "" }, ...ticketTypes.map((ticketType) => ({ label: ticketType.name, value: ticketType.ticketTypeId }))]} portal triggerClassName="!tw-h-10 !tw-pl-10 !tw-text-[0.78rem] !tw-font-normal" value={form.ticketTypeId} onChange={(value) => { setSubscriptionFormError(""); clearVoucherQuote(); setForm((current) => ({ ...current, ticketTypeId: value, periodQuantity: 1 })); }} /></span>
            </div>
            <label data-user-guide-anchor="CUSTOMER.SUBSCRIPTION.PERIOD" className="tw-grid tw-gap-1 tw-text-[0.72rem] tw-font-normal tw-text-[#263044]">
              <span>Số kỳ thanh toán</span>
              <span className="tw-flex tw-h-10 tw-overflow-hidden tw-rounded-md tw-border tw-border-solid tw-border-[#dcdfe5] tw-bg-white">
                <strong className="tw-flex tw-min-w-0 tw-flex-1 tw-items-center tw-px-4 tw-text-left tw-text-[0.84rem] tw-font-semibold tw-text-[#273345]" aria-live="polite">{form.periodQuantity}</strong>
                <span className="tw-grid tw-w-10 tw-shrink-0 tw-grid-rows-2 tw-border-0 tw-border-l tw-border-solid tw-border-[#dcdfe5] tw-bg-[#f8fafc]">
                  <button
                    aria-label="Tăng số kỳ thanh toán"
                    className="tw-grid tw-place-items-center tw-border-0 tw-border-b tw-border-solid tw-border-[#e5e7eb] tw-bg-transparent tw-p-0 tw-text-[0.7rem] tw-leading-none tw-text-[#94a3b8] hover:tw-bg-[#eef4ff] hover:tw-text-[#475569] disabled:tw-cursor-not-allowed disabled:tw-opacity-35"
                    disabled={!form.ticketTypeId || selectedTicketType?.code?.toUpperCase() === "FREE" || form.periodQuantity >= 12}
                    type="button"
                    onClick={() => {
                      clearVoucherQuote();
                      setForm((current) => ({ ...current, periodQuantity: Math.min(12, current.periodQuantity + 1) }));
                    }}
                  >
                    <i className="fas fa-caret-up" />
                  </button>
                  <button
                    aria-label="Giảm số kỳ thanh toán"
                    className="tw-grid tw-place-items-center tw-border-0 tw-bg-transparent tw-p-0 tw-text-[0.7rem] tw-leading-none tw-text-[#94a3b8] hover:tw-bg-[#eef4ff] hover:tw-text-[#475569] disabled:tw-cursor-not-allowed disabled:tw-opacity-35"
                    disabled={!form.ticketTypeId || selectedTicketType?.code?.toUpperCase() === "FREE" || form.periodQuantity <= 1}
                    type="button"
                    onClick={() => {
                      clearVoucherQuote();
                      setForm((current) => ({ ...current, periodQuantity: Math.max(1, current.periodQuantity - 1) }));
                    }}
                  >
                    <i className="fas fa-caret-down" />
                  </button>
                </span>
              </span>
              <small className="tw-text-[0.66rem] tw-text-[#64748b]">
                Thanh toán một lần cho tối đa 12 kỳ; mã ưu đãi được tính trên tổng đơn.
              </small>
            </label>
            <div data-user-guide-anchor="CUSTOMER.SUBSCRIPTION.EFFECTIVE_DATE" className="tw-grid tw-gap-1 tw-text-[0.72rem] tw-font-normal tw-text-[#263044]"><span>Ngày bắt đầu</span>
              <DatePicker
                ariaDescribedBy={subscriptionFormError.includes("Ngày bắt đầu") ? "subscription-effective-from-error" : undefined}
                ariaInvalid={subscriptionFormError.includes("Ngày bắt đầu")}
                ariaLabel="Ngày bắt đầu"
                size="compact"
                triggerClassName={subscriptionFormError.includes("Ngày bắt đầu") ? "!tw-border-red-500 !tw-bg-red-50" : "!tw-border-[#dcdfe5]"}
                value={form.requestedEffectiveFrom}
                onChange={(value) => {
                  setSubscriptionFormError("");
                  clearVoucherQuote();
                  setForm((current) => ({ ...current, requestedEffectiveFrom: value }));
                }}
              />
              {subscriptionFormError.includes("Ngày bắt đầu") ? <small className="tw-text-[0.7rem] tw-font-medium tw-text-red-600" id="subscription-effective-from-error">{subscriptionFormError}</small> : null}
            </div>
            {registrationSpaces?.spaceSelectionRequired === true && registrationSpaces.zones.some((zone) => zone.spaces.length > 0) ? <section
              className="tw-grid tw-gap-2 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-p-3" aria-label="Vị trí đỗ khi đăng ký">
              <div className="tw-flex tw-flex-wrap tw-items-center tw-justify-between tw-gap-3">
                <div className="tw-grid tw-gap-1">
                  <strong className="tw-text-sm tw-text-vm-slate-900">Vị trí đỗ</strong>
                  <span className="tw-text-sm tw-text-vm-slate-600">{registrationSpaces?.selectedParkingSpaceCode
                    ? `Tạm giữ ô ${registrationSpaces.selectedParkingSpaceCode}`
                    : registrationSpacesLoading ? "Đang tự động chọn chỗ..." : "Chưa có ô tạm giữ"}</span>
                  {registrationSpaces?.holdExpiresAt ? <RegistrationHoldCountdown expiresAt={registrationSpaces.holdExpiresAt} /> : null}
                </div>
                <Button size="sm" variant="secondary" disabled={saving} onClick={() => {
                  setRegistrationSpacePickerOpen(true);
                  void registrationHold.refresh().catch(() => {});
                }}>Chọn vị trí</Button>
              </div>
              {registrationSpacesLoading ? <small role="status" className="tw-text-vm-slate-500">Đang kiểm tra vị trí còn trống...</small> : null}
              {registrationSpacesError ? <small role="alert" className="tw-text-vm-slate-500">{registrationSpacesError}</small> : null}
            </section> : null}
            <div data-user-guide-anchor="CUSTOMER.SUBSCRIPTION.PHYSICAL_CARD" className="tw-grid tw-gap-1.5 tw-text-[0.72rem] tw-font-normal tw-text-[#263044]">
              <span>Bạn có muốn sử dụng thẻ vật lý không?</span>
              <div className="tw-grid tw-grid-cols-2 tw-gap-2" role="group" aria-label="Lựa chọn sử dụng thẻ vật lý">
                <button
                  className={["tw-h-10 tw-rounded-md tw-border tw-border-solid tw-text-[0.76rem] tw-font-medium tw-transition", !form.physicalCardRequested ? "tw-border-[#1263e9] tw-bg-[#eef5ff] tw-text-[#0756d8]" : "tw-border-[#dcdfe5] tw-bg-white tw-text-[#4f586a] hover:tw-border-[#9fc1f7]"].join(" ")}
                  type="button"
                  aria-pressed={!form.physicalCardRequested}
                  onClick={() => {
                    clearVoucherQuote();
                    setForm((current) => ({ ...current, physicalCardRequested: false }));
                  }}
                >
                  <i className="fas fa-qrcode tw-mr-2" />Không, dùng mã QR
                </button>
                <button
                  className={["tw-h-10 tw-rounded-md tw-border tw-border-solid tw-text-[0.76rem] tw-font-medium tw-transition", form.physicalCardRequested ? "tw-border-[#1263e9] tw-bg-[#eef5ff] tw-text-[#0756d8]" : "tw-border-[#dcdfe5] tw-bg-white tw-text-[#4f586a] hover:tw-border-[#9fc1f7]"].join(" ")}
                  type="button"
                  aria-pressed={form.physicalCardRequested}
                  onClick={() => {
                    clearVoucherQuote();
                    setForm((current) => ({ ...current, physicalCardRequested: true }));
                  }}
                >
                  <i className="far fa-credit-card tw-mr-2" />Có, nhận thẻ vật lý
                </button>
              </div>
              <small className="tw-text-[0.66rem] tw-leading-5 tw-text-[#64748b]">
                {form.physicalCardRequested
                  ? `Khoản cọc thẻ ${formatCurrency(physicalCardDeposit)} được cộng vào đơn và có thể hoàn lại khi trả thẻ.`
                  : "Không phát sinh tiền cọc thẻ; bạn sử dụng mã QR của vé để vào/ra bãi."}
              </small>
            </div>
            <label data-user-guide-anchor="CUSTOMER.SUBSCRIPTION.VOUCHER" className="tw-grid tw-gap-1 tw-text-[0.72rem] tw-font-normal tw-text-[#263044]">Mã ưu đãi <span className="tw-font-normal tw-text-[#7b879b]">(nếu có)</span>
              <span className="tw-grid tw-grid-cols-[minmax(0,1fr)_auto] tw-gap-2"><span className="tw-relative"><i className="fas fa-tag tw-pointer-events-none tw-absolute tw-left-3 tw-top-2.5 tw-text-[0.75rem] tw-text-[#677181]" /><input className="tw-h-9 tw-rounded-md tw-border tw-border-solid tw-border-[#dcdfe5] tw-bg-white tw-pl-9 tw-pr-3 tw-text-[0.78rem] tw-font-normal tw-uppercase tw-text-[#273345] placeholder:tw-normal-case placeholder:tw-text-[#93a0b3]" maxLength={50} value={form.voucherCode} onChange={(event) => { setSubscriptionFormError(""); clearVoucherQuote(); setForm((current) => ({ ...current, voucherCode: event.target.value.toUpperCase() })); }} placeholder="Ví dụ: WELCOME10" /></span><button className="tw-h-9 tw-rounded-md tw-border tw-border-solid tw-border-[#1263e9] tw-bg-[#1263e9] tw-px-3 tw-text-[0.74rem] tw-font-medium tw-text-white tw-transition hover:tw-bg-[#0751cf] disabled:tw-cursor-not-allowed disabled:tw-opacity-60" type="button" disabled={voucherQuoteLoading || !form.voucherCode.trim()} onClick={() => { void handleQuoteVoucher(); }}>{voucherQuoteLoading ? "Đang kiểm tra" : "Áp dụng"}</button></span>
              {voucherQuoteLoading ? <small className="tw-text-[0.66rem] tw-font-normal tw-text-[#64748b]"><i className="fas fa-spinner fa-spin tw-mr-1" />Đang kiểm tra mã ưu đãi...</small> : null}
              {!voucherQuoteLoading && voucherQuote ? <small className="tw-text-[0.66rem] tw-font-medium tw-text-[#16824a]"><i className="fas fa-check-circle tw-mr-1" />Mã {voucherQuote.voucherCode} hợp lệ, đã áp dụng ưu đãi.</small> : null}
              {!voucherQuoteLoading && voucherQuoteError ? <small className="tw-text-[0.66rem] tw-font-medium tw-text-red-600"><i className="fas fa-exclamation-circle tw-mr-1" />{voucherQuoteError}</small> : null}
              {!voucherQuoteLoading && !voucherQuote && !voucherQuoteError ? <small className="tw-text-[0.66rem] tw-font-normal tw-text-[#64748b]">Chỉ áp dụng cho vé đăng ký; nhập mã rồi nhấn Áp dụng để kiểm tra ưu đãi.</small> : null}
            </label>
          </div>
          <div data-user-guide-anchor="CUSTOMER.SUBSCRIPTION.QUOTE" className="tw-mt-3 tw-grid tw-gap-1.5 tw-rounded-lg tw-border tw-border-solid tw-border-[#e8e8f0] tw-bg-[#f8f8fc] tw-p-3">
            <div className="tw-flex tw-flex-wrap tw-items-center tw-justify-between tw-gap-1"><span className="tw-text-[0.78rem] tw-font-medium tw-text-[#273345]">Tổng cần thanh toán</span><strong className="tw-text-[1.1rem] tw-font-semibold tw-text-[#101d39]">{voucherQuote ? formatCurrency(voucherQuote.finalAmount) : subscriptionChargeSubtotal != null ? formatCurrency(subscriptionChargeSubtotal) : "Chưa có mức phí"}</strong></div>
            <div className="tw-flex tw-items-start tw-justify-between tw-gap-2 tw-text-[0.68rem] tw-font-normal tw-text-[#4f586a]"><span>Tiền vé · {ticketTypeById.get(form.ticketTypeId)?.name ?? "Chưa chọn loại vé"} × {form.periodQuantity} kỳ</span>{subscriptionSubtotal != null ? <span className="tw-whitespace-nowrap">{formatCurrency(subscriptionSubtotal)}</span> : null}</div>
            {form.physicalCardRequested ? <div className="tw-flex tw-items-start tw-justify-between tw-gap-2 tw-text-[0.68rem] tw-font-normal tw-text-[#4f586a]"><span>Cọc thẻ vật lý</span><span className="tw-whitespace-nowrap">{formatCurrency(physicalCardDeposit)}</span></div> : null}
            {voucherQuote ? <div className="tw-flex tw-items-start tw-justify-between tw-gap-2 tw-text-[0.68rem] tw-font-medium tw-text-[#16824a]"><span>Giảm giá {voucherQuote.voucherCode ? `· ${voucherQuote.voucherCode}` : ""}</span><span className="tw-whitespace-nowrap">−{formatCurrency(voucherQuote.discountAmount)}</span></div> : null}
            <div className="tw-flex tw-items-start tw-justify-between tw-gap-2 tw-text-[0.68rem] tw-font-normal tw-text-[#4f586a]"><span>{selectedVehicle ? `Phương tiện: ${selectedVehicle.licensePlate} · ${selectedVehicle.brand || vehicleTypeById.get(selectedVehicle.vehicleTypeId ?? "")?.name || "--"}` : "Chưa chọn phương tiện"}</span>{selectedPriceRule ? <span className="tw-shrink-0 tw-text-[#257640]">Phù hợp</span> : null}</div>
          </div>
          <small className="tw-mt-2 tw-block tw-text-[0.66rem] tw-font-normal tw-text-[#586273]">Mức phí theo gói và phương tiện đã chọn.</small>
          <button data-user-guide-anchor="CUSTOMER.SUBSCRIPTION.SUBMIT" className="tw-mt-3 tw-h-11 tw-w-full tw-rounded-md tw-border tw-border-solid tw-border-[#1683ff] tw-bg-[linear-gradient(135deg,#087bff,#0059e4)] tw-text-[0.86rem] tw-font-medium tw-text-white tw-shadow-[0_2px_4px_rgba(20,99,230,0.15)] disabled:tw-opacity-60" type="button" disabled={saving || !profile || lotLookupsLoading || !form.parkingLotId} onClick={handleCreate}>{saving ? "Đang gửi..." : "Gửi đăng ký"}</button>
        </div>
        </Modal>
      </div>

      <details className="tw-mt-4 tw-rounded-lg tw-border tw-border-solid tw-border-[#e0e8f3] tw-bg-white tw-px-4 tw-py-3 tw-text-[0.76rem] tw-font-normal tw-text-[#52627a]">
        <summary className="tw-cursor-pointer tw-font-medium">Lưu ý về vé tháng và quy trình đăng ký</summary>
        <div className="tw-mt-3 tw-grid tw-gap-2">
          <p className="tw-m-0">Chỉ xe đang hoạt động mới được đăng ký vé. Giá hiển thị theo quy tắc giá đang hoạt động của hệ thống.</p>
          <p className="tw-m-0">Sau khi vé được duyệt và thanh toán, QR có thể sử dụng độc lập. Thẻ vật lý là tùy chọn và có thể yêu cầu bổ sung khi vé đang hoạt động.</p>
          <p className="tw-m-0">Vé bị hủy hoặc từ chối không thể kích hoạt lại trực tiếp từ phía khách hàng.</p>
        </div>
      </details>

      </div>
      <Modal
        actions={(
          <div className="tw-flex tw-justify-end tw-gap-3">
            <button
              className="tw-h-10 tw-rounded-md tw-border tw-border-solid tw-border-[#dce5f0] tw-bg-white tw-px-4 tw-font-bold tw-text-[#3d506d]"
              type="button"
              disabled={paymentLoading}
              onClick={() => setPaymentModalOpen(false)}
            >
              Đóng
            </button>
            <button
              className="tw-h-10 tw-rounded-md tw-border-0 tw-bg-[#1263e9] tw-px-4 tw-font-bold tw-text-white disabled:tw-bg-[#dce5f0]"
              type="button"
              disabled={paymentLoading || !paymentInvoice}
              onClick={() => void handleSubmitPayment()}
            >
              {paymentLoading
                ? "Đang xử lý..."
                : paymentChoice === "WALLET"
                  ? "Thanh toán bằng ví"
                  : paymentChoice === "VNPAY"
                  ? "Thanh toán qua VNPay"
                  : "Xác nhận trả tại quầy"}
            </button>
          </div>
        )}
        description={paymentContext === "PHYSICAL_CARD"
          ? "Thanh toán khoản cọc thẻ bằng ví, VNPay hoặc trực tiếp tại quầy. Vé QR hiện tại vẫn hoạt động bình thường."
          : paymentContext === "RENEWAL"
            ? "Thanh toán hóa đơn gia hạn; vé, QR và thẻ hiện tại không bị tạo lại."
            : "Chọn thanh toán bằng ví, VNPay hoặc trực tiếp với nhân viên tại quầy."}
        onClose={() => setPaymentModalOpen(false)}
        open={paymentModalOpen}
        title={paymentContext === "PHYSICAL_CARD"
          ? "Thanh toán cọc thẻ vật lý"
          : paymentContext === "RENEWAL" ? "Thanh toán gia hạn vé" : "Thanh toán đăng ký vé"}
      >
        <div className="tw-grid tw-gap-4">
          {paymentError ? (
            <div className="tw-rounded-md tw-border tw-border-solid tw-border-red-200 tw-bg-red-50 tw-p-3 tw-text-sm tw-font-bold tw-text-red-600">
              {paymentError}
            </div>
          ) : null}
          <div className="tw-rounded-md tw-bg-[#f4f7fb] tw-p-4">
            <span className="tw-block tw-text-xs tw-font-bold tw-text-[#71819a]">Số tiền cần thanh toán</span>
            <strong className="tw-mt-1 tw-block tw-text-xl tw-font-bold tw-text-[#1263e9]">
              {paymentInvoice ? formatCurrency(paymentInvoice.finalAmount) : "Đang tải..."}
            </strong>
            {paymentInvoice ? <span className="tw-mt-1 tw-block tw-text-xs tw-font-semibold tw-text-[#71819a]">{paymentInvoice.invoiceNo}</span> : null}
            {paymentContext === "PHYSICAL_CARD" ? <span className="tw-mt-2 tw-block tw-text-xs tw-font-semibold tw-text-[#52627a]">Đây là hóa đơn cọc thẻ riêng; không làm thay đổi thời hạn hoặc trạng thái sử dụng QR của vé.</span> : null}
            {paymentContext === "RENEWAL" ? <span className="tw-mt-2 tw-block tw-text-xs tw-font-semibold tw-text-[#52627a]">Hóa đơn này nối thêm thời hạn vào cùng vé đăng ký. Mã QR và thẻ vật lý hiện có tiếp tục được sử dụng.</span> : null}
          </div>
          <div className="tw-grid tw-grid-cols-1 md:tw-grid-cols-3 tw-gap-3">
            <button
              className={`tw-min-h-[92px] tw-rounded-md tw-border tw-border-solid tw-p-3 tw-text-left ${paymentChoice === "WALLET" ? "tw-border-[#1263e9] tw-bg-[#edf4ff]" : "tw-border-[#dce5f0] tw-bg-white"}`}
              type="button"
              onClick={() => {
                setPaymentChoice("WALLET");
                setPaymentError("");
              }}
            >
              <i className="fas fa-wallet tw-mr-2 tw-text-[#1263e9]" />
              <strong>Ví CoParking</strong>
              <span className="tw-mt-2 tw-block tw-text-xs tw-font-semibold tw-text-[#71819a]">
                {walletBalance === null ? "Đang tải số dư..." : `Khả dụng: ${formatCurrency(walletBalance)}`}
              </span>
            </button>
            <button
              className={`tw-min-h-[92px] tw-rounded-md tw-border tw-border-solid tw-p-3 tw-text-left ${paymentChoice === "VNPAY" ? "tw-border-[#1263e9] tw-bg-[#edf4ff]" : "tw-border-[#dce5f0] tw-bg-white"}`}
              type="button"
              onClick={() => {
                setPaymentChoice("VNPAY");
                setPaymentError("");
              }}
            >
              <i className="fas fa-qrcode tw-mr-2 tw-text-[#1263e9]" />
              <strong>VNPay</strong>
              <span className="tw-mt-2 tw-block tw-text-xs tw-font-semibold tw-text-[#71819a]">Chuyển sang cổng thanh toán VNPay Sandbox.</span>
            </button>
            <button
              className={`tw-min-h-[92px] tw-rounded-md tw-border tw-border-solid tw-p-3 tw-text-left ${paymentChoice === "AT_COUNTER" ? "tw-border-emerald-500 tw-bg-emerald-50" : "tw-border-[#dce5f0] tw-bg-white"}`}
              type="button"
              onClick={() => {
                setPaymentChoice("AT_COUNTER");
                setPaymentError("");
              }}
            >
              <i className="fas fa-money-bill-wave tw-mr-2 tw-text-emerald-600" />
              <strong>Tại quầy</strong>
              <span className="tw-mt-2 tw-block tw-text-xs tw-font-semibold tw-text-[#71819a]">Hồ sơ tiếp tục chờ đến khi nhân viên nhận tiền và xác nhận.</span>
            </button>
          </div>
        </div>
      </Modal>
      <Modal
        description="Gia hạn trực tiếp trên vé hiện tại. QR, thẻ vật lý và vị trí đã giữ không bị tạo lại."
        onClose={() => { if (!renewalLoading) setRenewalSubscription(null); }}
        open={Boolean(renewalSubscription)}
        title="Gia hạn vé đăng ký"
        width="md"
      >
        <div className="tw-grid tw-gap-4">
          <div className="tw-grid tw-grid-cols-1 tw-gap-3 md:tw-grid-cols-2">
            <div className="tw-rounded-lg tw-border tw-border-solid tw-border-[#dce5f0] tw-bg-[#f7faff] tw-p-3 tw-text-sm tw-text-[#405473]">
              <span className="tw-block tw-text-xs tw-font-bold tw-uppercase tw-text-[#71819a]">Bãi xe</span>
              <strong className="tw-mt-1 tw-block">{renewalSubscription?.parkingLotId ? parkingLotById.get(renewalSubscription.parkingLotId)?.name ?? "--" : "--"}</strong>
            </div>
            <div className="tw-rounded-lg tw-border tw-border-solid tw-border-[#dce5f0] tw-bg-[#f7faff] tw-p-3 tw-text-sm tw-text-[#405473]">
              <span className="tw-block tw-text-xs tw-font-bold tw-uppercase tw-text-[#71819a]">Phương tiện</span>
              <strong className="tw-mt-1 tw-block">{renewalSubscription ? vehicleLabel(vehicleById.get(renewalSubscription.customerVehicleId), vehicleTypeById) : "--"}</strong>
            </div>
            <div className="tw-rounded-lg tw-border tw-border-solid tw-border-[#dce5f0] tw-bg-[#f7faff] tw-p-3 tw-text-sm tw-text-[#405473]">
              <span className="tw-block tw-text-xs tw-font-bold tw-uppercase tw-text-[#71819a]">Vé hiện tại hết hạn</span>
              <strong className="tw-mt-1 tw-block">{formatDate(renewalSubscription?.effectiveTo)}</strong>
            </div>
            <div className="tw-rounded-lg tw-border tw-border-solid tw-border-[#dce5f0] tw-bg-[#f7faff] tw-p-3 tw-text-sm tw-text-[#405473]">
              <span className="tw-block tw-text-xs tw-font-bold tw-uppercase tw-text-[#71819a]">Kỳ mới bắt đầu</span>
              <strong className="tw-mt-1 tw-block">{formatDate(renewalQuote?.effectiveFrom ?? nextDate(renewalSubscription?.effectiveTo))}</strong>
            </div>
          </div>
          <label className="tw-grid tw-gap-1.5 tw-text-sm tw-font-semibold tw-text-[#263044]">
            <span>Loại vé</span>
            <SelectMenu ariaLabel="Loại vé gia hạn"
                  triggerClassName={"tw-h-11 tw-rounded-md tw-border tw-border-solid tw-border-[#dce5f0] tw-bg-white tw-px-3 tw-text-[#334a6e]"}
                  value={renewalTicketTypeId}
                  onChange={(selectedValue) => { setRenewalTicketTypeId(selectedValue); setRenewalQuote(null); }}
                  options={[...renewalTicketTypes.map((ticketType) => ({ label: ticketType.name, value: ticketType.ticketTypeId }))]} portal clearValue="" />
          </label>
          <label className="tw-grid tw-gap-1.5 tw-text-sm tw-font-semibold tw-text-[#263044]">
            <span>Số kỳ gia hạn</span>
            <span className="tw-flex tw-h-11 tw-overflow-hidden tw-rounded-md tw-border tw-border-solid tw-border-[#dce5f0] tw-bg-white">
              <strong className="tw-flex tw-flex-1 tw-items-center tw-px-4 tw-text-base">{renewalPeriodQuantity}</strong>
              <span className="tw-grid tw-w-11 tw-grid-rows-2 tw-border-0 tw-border-l tw-border-solid tw-border-[#dce5f0]">
                <button aria-label="Tăng số kỳ gia hạn" className="tw-border-0 tw-border-b tw-border-solid tw-border-[#dce5f0] tw-bg-[#f8fafc] tw-text-[#60738e] hover:tw-bg-[#edf4ff]" type="button" onClick={() => { setRenewalPeriodQuantity((value) => Math.min(12, value + 1)); setRenewalQuote(null); }}><i className="fas fa-caret-up" /></button>
                <button aria-label="Giảm số kỳ gia hạn" className="tw-border-0 tw-bg-[#f8fafc] tw-text-[#60738e] hover:tw-bg-[#edf4ff]" type="button" onClick={() => { setRenewalPeriodQuantity((value) => Math.max(1, value - 1)); setRenewalQuote(null); }}><i className="fas fa-caret-down" /></button>
              </span>
            </span>
          </label>
          {renewalSubscription && (renewalSubscription.physicalCardRequested
            || renewalSubscription.cardId
            || (renewalSubscription.physicalCardStatus && renewalSubscription.physicalCardStatus !== "NOT_REQUESTED")) ? (
            <div className="tw-rounded-md tw-border tw-border-solid tw-border-emerald-200 tw-bg-emerald-50 tw-p-3 tw-text-sm tw-font-semibold tw-text-emerald-800">
              <i className="fas fa-id-card tw-mr-2" />Thẻ vật lý hiện tại sẽ tiếp tục được dùng; không thu lại tiền cọc và không cấp thẻ mới.
            </div>
          ) : (
            <label className="tw-flex tw-items-start tw-gap-3 tw-rounded-md tw-border tw-border-solid tw-border-[#dce5f0] tw-bg-white tw-p-3 tw-text-sm tw-text-[#334a6e]">
              <input
                className="tw-mt-1 tw-h-4 tw-w-4"
                type="checkbox"
                checked={renewalPhysicalCardRequested}
                onChange={(event) => { setRenewalPhysicalCardRequested(event.target.checked); setRenewalQuote(null); }}
              />
              <span><strong className="tw-block">Yêu cầu thêm thẻ vật lý</strong><small className="tw-mt-1 tw-block tw-text-[#71819a]">Chỉ thu tiền cọc một lần; QR của vé vẫn giữ nguyên và dùng song song.</small></span>
            </label>
          )}
          <label className="tw-grid tw-gap-1.5 tw-text-sm tw-font-semibold tw-text-[#263044]">
            <span>Mã ưu đãi <small className="tw-font-normal tw-text-[#71819a]">(nếu có)</small></span>
            <span className="tw-flex tw-gap-2">
              <input className="tw-h-11 tw-min-w-0 tw-flex-1 tw-rounded-md tw-border tw-border-solid tw-border-[#dce5f0] tw-px-3 tw-font-normal tw-uppercase tw-text-[#334a6e]" maxLength={50} placeholder="Ví dụ: WELCOME10" value={renewalVoucherCode} onChange={(event) => { setRenewalVoucherCode(event.target.value.toUpperCase()); setRenewalQuote(null); }} />
              <button className="tw-h-11 tw-rounded-md tw-border tw-border-solid tw-border-[#1263e9] tw-bg-white tw-px-4 tw-font-bold tw-text-[#1263e9]" disabled={renewalQuoteLoading || !renewalTicketTypeId} type="button" onClick={() => renewalSubscription && void requestRenewalQuote(renewalSubscription)}>{renewalQuoteLoading ? <i className="fas fa-spinner fa-spin" /> : "Áp dụng"}</button>
            </span>
          </label>
          {renewalQuote ? (
            <div className="tw-rounded-lg tw-border tw-border-solid tw-border-[#dce5f0] tw-bg-[#f7faff] tw-p-4 tw-text-sm tw-text-[#405473]">
              <div className="tw-flex tw-justify-between tw-gap-4"><span>Tiền vé</span><strong>{formatCurrency(renewalQuote.ticketAmount)}</strong></div>
              <div className="tw-mt-2 tw-flex tw-justify-between tw-gap-4"><span>Cọc thẻ vật lý</span><strong>{formatCurrency(renewalQuote.physicalCardDeposit)}</strong></div>
              <div className="tw-mt-2 tw-flex tw-justify-between tw-gap-4 tw-text-emerald-700"><span>Ưu đãi{renewalQuote.voucherCode ? ` (${renewalQuote.voucherCode})` : ""}</span><strong>-{formatCurrency(renewalQuote.discountAmount)}</strong></div>
              <div className="tw-mt-3 tw-flex tw-justify-between tw-gap-4 tw-border-0 tw-border-t tw-border-solid tw-border-[#dce5f0] tw-pt-3 tw-text-base"><span>Tổng thanh toán</span><strong className="tw-text-[#1263e9]">{formatCurrency(renewalQuote.finalAmount)}</strong></div>
              <div className="tw-mt-2 tw-text-xs tw-text-[#71819a]">Hiệu lực mới: {formatDateRange(renewalQuote.effectiveFrom, renewalQuote.effectiveTo)}</div>
            </div>
          ) : null}
          {renewalError ? <div className="tw-rounded-md tw-border tw-border-solid tw-border-red-200 tw-bg-red-50 tw-p-3 tw-text-sm tw-font-semibold tw-text-red-700" role="alert">{renewalError}</div> : null}
          <div className="tw-flex tw-justify-end tw-gap-2">
            <button className="tw-h-10 tw-rounded-md tw-border tw-border-solid tw-border-[#dce5f0] tw-bg-white tw-px-4 tw-font-semibold tw-text-[#405473]" disabled={renewalLoading} type="button" onClick={() => setRenewalSubscription(null)}>Hủy</button>
            <button className="tw-h-10 tw-rounded-md tw-border-0 tw-bg-[#1263e9] tw-px-5 tw-font-bold tw-text-white hover:tw-bg-[#0756d8] disabled:tw-opacity-60" disabled={renewalLoading || renewalQuoteLoading || !renewalTicketTypeId} type="button" onClick={() => void submitRenewal()}>{renewalLoading ? <><i className="fas fa-spinner fa-spin tw-mr-2" />Đang tạo hóa đơn...</> : "Gia hạn & thanh toán"}</button>
          </div>
        </div>
      </Modal>
      <Modal
        description="Dùng mã này để nhân viên kiểm tra vé tại đúng bãi xe và phương tiện đã đăng ký."
        onClose={() => setQrModalOpen(false)}
        open={qrModalOpen}
        title="QR vé đăng ký"
        width="sm"
      >
        <div className="tw-grid tw-gap-4 tw-text-center">
          {qrLoading ? (
            <div className="tw-rounded-md tw-bg-[#f4f7fb] tw-p-8 tw-text-sm tw-font-semibold tw-text-[#61738e]">
              <i className="fas fa-spinner fa-spin tw-mr-2" />Đang chuẩn bị mã QR...
            </div>
          ) : null}
          {qrError ? (
            <div className="tw-rounded-md tw-border tw-border-solid tw-border-red-200 tw-bg-red-50 tw-p-3 tw-text-left tw-text-sm tw-font-semibold tw-text-red-700" role="alert">
              {qrError}
            </div>
          ) : null}
          {qrCredential ? (
            <>
              <div className="tw-mx-auto tw-rounded-xl tw-border tw-border-solid tw-border-[#dce5f0] tw-bg-white tw-p-3 tw-shadow-sm">
                <img alt="QR vé đăng ký CoParking" className="tw-block tw-h-[260px] tw-w-[260px]" src={qrCredential.qrCodeDataUrl} />
              </div>
              <div className="tw-rounded-md tw-bg-[#f4f7fb] tw-p-3 tw-text-left tw-text-sm tw-text-[#3d506d]">
                <span className="tw-block">Biển số: <strong>{currentVehicle?.licensePlate ?? "--"}</strong></span>
                <span className="tw-mt-1 tw-block">Hiệu lực: <strong>{formatDateRange(qrCredential.effectiveFrom, qrCredential.effectiveTo)}</strong></span>
                <span className="tw-mt-1 tw-block">Bãi xe: <strong>{parkingLotById.get(qrCredential.parkingLotId)?.name ?? qrCredential.parkingLotId}</strong></span>
              </div>
              {qrCredential.accessBlocked ? (
                <div className="tw-rounded-md tw-border tw-border-solid tw-border-amber-200 tw-bg-amber-50 tw-p-3 tw-text-left tw-text-sm tw-font-semibold tw-text-amber-800" role="status">
                  <i className="fas fa-lock tw-mr-2" />Vé đang bị tạm khóa. QR và thẻ vật lý hiện không thể dùng để vào bãi.
                </div>
              ) : null}
              <div className="tw-grid tw-grid-cols-2 tw-gap-2 max-[520px]:tw-grid-cols-1">
                <a
                  className="tw-inline-flex tw-h-10 tw-items-center tw-justify-center tw-gap-2 tw-rounded-md tw-bg-[#1263e9] tw-px-4 tw-font-bold tw-text-white tw-no-underline hover:tw-bg-[#0756d8]"
                  download={`coparking-qr-${compactCode(qrCredential.subscriptionId)}.png`}
                  href={qrCredential.qrCodeDataUrl}
                >
                  <i className="fas fa-download" />Tải ảnh QR
                </a>
                <button className="tw-inline-flex tw-h-10 tw-items-center tw-justify-center tw-gap-2 tw-rounded-md tw-border tw-border-solid tw-border-[#b9d3fb] tw-bg-[#edf4ff] tw-px-4 tw-font-bold tw-text-[#0756d8] hover:tw-bg-[#dfeaff] disabled:tw-cursor-not-allowed disabled:tw-opacity-60" disabled={qrActionLoading} type="button" onClick={() => void refreshQrCredential()}>
                  <i className={`fas ${qrActionLoading ? "fa-spinner fa-spin" : "fa-sync-alt"}`} />Làm mới QR
                </button>
              </div>
              <p className="tw-m-0 tw-text-left tw-text-xs tw-leading-5 tw-text-[#71819a]">
                QR này là mã cố định của vé và chỉ hợp lệ với phương tiện đã đăng ký. Việc kiểm tra QR ở giai đoạn này chưa tự động ghi nhận xe vào/ra.
              </p>
            </>
          ) : null}
        </div>
      </Modal>
      {vehicleModalOpen && canCreateVehicle && registrationModalOpen ? <CreateVehicleDialog vehicleTypes={vehicleTypes} onClose={() => setVehicleModalOpen(false)} onCreated={(vehicle) => {
        setVehicles((current) => [...current.filter((item) => item.customerVehicleId !== vehicle.customerVehicleId).map((item) => vehicle.isDefault ? { ...item, isDefault: false } : item), vehicle]);
        setSubscriptionFormError("");
        clearVoucherQuote();
        setForm((current) => ({ ...current, customerVehicleId: vehicle.customerVehicleId }));
        setVehicleModalOpen(false);
      }} /> : null}
      <SubscriptionRegistrationSpacePicker open={registrationModalOpen && registrationSpacePickerOpen}
        availability={registrationSpaces} loading={registrationSpacesLoading} error={registrationSpacesError} selectedSpaceId={registrationSpaces?.selectedParkingSpaceId ?? undefined}
        onChange={async (parkingSpaceId) => { await registrationHold.selectSpace(parkingSpaceId); }}
        onClose={() => setRegistrationSpacePickerOpen(false)}
        onRefresh={() => void registrationHold.refresh().catch(() => {})} />
      <SubscriptionSpaceSelectionModal
        open={Boolean(spaceSelectionSubscriptionId)}
        subscriptionId={spaceSelectionSubscriptionId}
        onClose={() => setSpaceSelectionSubscriptionId("")}
        onConfirmed={loadData}
      />
      {confirmationDialog}
    </CustomerPortalLayout>
  );
}
