import { getEnumLabel } from "@/shared/utils/enumLabels";
import { useConfirmDialog } from "@/hooks/useConfirmDialog";
import { SelectMenu } from "@/shared/components/ui/SelectMenu";
import { useEffect, useLayoutEffect, useMemo, useRef, useState } from "react";
import { Link, useLocation, useParams } from "react-router-dom";
import { useAuth } from "@/core/auth/useAuth";
import { isApiError } from "@/core/api/apiError";
import { apiFailure, isUncertainApiResult } from "@/core/api/apiFailure";
import { ApiErrorState, DataState } from "@/shared/components/ui/DataState";
import { hasAnyPermission } from "@/shared/auth/permissions";
import { VNPAY_MINIMUM_AMOUNT } from "@/features/billing/api/invoicePaymentsApi";
import { LayoutCanvas, type CanvasSelection, type LayoutSpaceVisualState } from "@/features/parking/components/LayoutCanvas";

import { getPublicParkingLotDirectory, type PublicParkingLotDirectoryItem } from "@/features/parking/api/publicParkingApi";
import {
  cancelCustomerReservation,
  cancelOwnedReservation,
  createCustomerReservation,
  discardGuestReservationAccess,
  discardLegacyGuestReservationHistory,
  getCustomerReservation,
  getOwnedReservation,
  getMyReservations,
  getSavedReservations,
  getReservationOptions,
  getPublicReservationLayout,
  prepareReservationReturn,
  startReservationPayment,
  type CustomerReservation,
  type PublicReservationLayout,
  type ReservationPaymentStart,
  type ReservationOption,
} from "@/features/parking/api/customerReservationApi";

const money = (amount: number) => `${new Intl.NumberFormat("vi-VN").format(amount)}đ`;
type ReservationListItem = { reservation: CustomerReservation; owned: boolean };

async function loadReservationList(accountId: string | null, canReadOwnedReservations: boolean, signal?: AbortSignal) {
  const [saved, owned] = await Promise.all([
    getSavedReservations(accountId, { signal }),
    canReadOwnedReservations ? getMyReservations({ signal }).then((response) => response.data ?? []) : Promise.resolve([]),
  ]);
  const ownedIds = new Set(owned.map((reservation) => reservation.reservationId));
  const items: ReservationListItem[] = [
    ...owned.map((reservation) => ({ reservation, owned: true })),
    ...saved.reservations.filter((reservation) => !ownedIds.has(reservation.reservationId))
      .map((reservation) => ({ reservation, owned: false })),
  ];
  return { items, error: saved.error };
}

const dateTime = (value: string | null) => value
  ? new Date(value).toLocaleString("vi-VN", { timeZone: "Asia/Ho_Chi_Minh" }) : "—";

function errorMessage(error: unknown) {
  if (isApiError(error) && (error.kind !== "http" || error.status === 401 || error.status === 403 || (error.status ?? 0) >= 500)) {
    return apiFailure(error, "Dịch vụ đặt chỗ tạm thời gián đoạn. Vui lòng kiểm tra lại sau.").description;
  }
  if (!(error instanceof Error)) return "Có lỗi xảy ra. Vui lòng thử lại.";
  if (error.message.includes("SePay monthly transaction limit has been reached")) {
    return "SePay đã đạt giới hạn giao dịch trong tháng. Hiện chưa thể thanh toán đặt chỗ dưới 10.000đ.";
  }
  if (error.message.includes("SePay integration is disabled") || error.message.includes("SePay configuration is incomplete")) {
    return "Thanh toán SePay đang tạm thời chưa được cấu hình.";
  }
  if (error.message.includes("This license plate already has an active reservation")) {
    return "Biển số này đã có đặt chỗ còn hiệu lực trong khu vực. Vị trí bạn chọn chưa bị giữ thêm.";
  }
  if (error.message.includes("This license plate already has an open parking session")) {
    return "Biển số này đang gửi xe tại bãi đã chọn, nên không thể đặt thêm chỗ trước.";
  }
  if (error.message.includes("Selected parking space is no longer available")) {
    return "Vị trí này vừa hết chỗ. Sơ đồ đang được cập nhật, vui lòng chọn ô khác.";
  }
  return error.message;
}

function statusLabel(status: CustomerReservation["status"]) {
  return ({
    PENDING_PAYMENT: "Chờ thanh toán",
    HELD: "Đang giữ chỗ",
    CHECKED_IN: "Đã check-in",
    CANCELLED: "Đã hủy",
    EXPIRED: "Đã hết hạn",
    PAYMENT_REVIEW: "Thanh toán cần nhân viên đối soát",
  } satisfies Record<CustomerReservation["status"], string>)[status];
}

function ReservationCountdown({ reservation }: { reservation: CustomerReservation }) {
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => {
    const timer = window.setInterval(() => setNow(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, []);

  const pending = reservation.status === "PENDING_PAYMENT";
  const deadline = new Date(pending ? reservation.paymentHoldExpiresAt : reservation.checkInDeadline ?? "").getTime();
  if (!Number.isFinite(deadline)) return null;
  const start = pending ? deadline - 10 * 60 * 1000 : new Date(reservation.paidAt ?? "").getTime();
  const remainingSeconds = Math.max(0, Math.ceil((deadline - now) / 1000));
  const remainingPercent = Number.isFinite(start) && deadline > start
    ? Math.max(0, Math.min(100, (deadline - now) / (deadline - start) * 100)) : 0;
  const countdown = `${String(Math.floor(remainingSeconds / 60)).padStart(2, "0")}:${String(remainingSeconds % 60).padStart(2, "0")}`;

  return (
    <div className="tw-mt-5 tw-border-0 tw-border-t tw-border-solid tw-border-slate-200 tw-pt-4">
      <div className="tw-mb-2 tw-flex tw-flex-wrap tw-justify-between tw-gap-2 tw-text-sm tw-font-semibold">
        <span>{pending ? "Thời gian còn lại để thanh toán" : "Thời gian còn lại để check-in"}</span>
        <strong className={remainingSeconds > 0 ? "tw-text-blue-700" : "tw-text-red-700"}>{countdown}</strong>
      </div>
      <div className="tw-h-3 tw-overflow-hidden tw-rounded-full tw-bg-slate-200" role="progressbar"
        aria-label={pending ? "Thời gian thanh toán còn lại" : "Thời gian giữ chỗ còn lại"}
        aria-valuemin={0} aria-valuemax={100} aria-valuenow={Math.round(remainingPercent)}>
        <div className={`tw-h-full tw-rounded-full tw-transition-[width] tw-duration-1000 ${remainingSeconds > 0 ? "tw-bg-blue-600" : "tw-bg-red-600"}`}
          style={{ width: `${remainingPercent}%` }} />
      </div>
      {remainingSeconds === 0 ? <p className="tw-mb-0 tw-mt-2 tw-text-sm tw-text-red-700">Đã hết thời gian. Vui lòng tải lại trang để cập nhật trạng thái đặt chỗ.</p> : null}
    </div>
  );
}

export function CustomerReservationPage({ modalParkingLotId, modalReservationId, modalReservationOwned, embedded = false, onClose, onSelectReservation, onLookup }: {
  modalParkingLotId?: string;
  modalReservationId?: string;
  modalReservationOwned?: boolean;
  embedded?: boolean;
  onClose?: () => void;
  onSelectReservation?: (reservationId: string, owned: boolean) => void;
  onLookup?: () => void;
} = {}) {
  const { confirm, confirmationDialog } = useConfirmDialog();
  const { parkingLotId: routeParkingLotId, reservationId: routeReservationId } = useParams();
  const parkingLotId = modalParkingLotId ?? routeParkingLotId;
  const reservationId = modalReservationId ?? routeReservationId;
  const location = useLocation();
  const { authenticationStatus, user } = useAuth();
  const accountId = user?.id ?? null;
  const canReadOwnedReservations = hasAnyPermission(user, ["PAYMENT_CREATE_OWN"]);
  const publicFlow = modalReservationOwned === undefined
    ? !location.pathname.startsWith("/customer/")
    : !modalReservationOwned;
  const [lots, setLots] = useState<PublicParkingLotDirectoryItem[]>([]);
  const [reservations, setReservations] = useState<ReservationListItem[]>([]);
  const [current, setCurrent] = useState<CustomerReservation | null>(null);
  const [sepayPayment, setSepayPayment] = useState<ReservationPaymentStart | null>(null);
  const [vehicleTypeId, setVehicleTypeId] = useState("");
  const [options, setOptions] = useState<ReservationOption[]>([]);
  const [zoneId, setZoneId] = useState("");
  const [parkingSpaceId, setParkingSpaceId] = useState("");
  const [layout, setLayout] = useState<PublicReservationLayout | null>(null);
  const [licensePlate, setLicensePlate] = useState("");
  const [policyAccepted, setPolicyAccepted] = useState(false);
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [readError, setReadError] = useState<unknown>(null);
  const [partialError, setPartialError] = useState<unknown>(null);
  const [optionsError, setOptionsError] = useState<unknown>(null);
  const [layoutError, setLayoutError] = useState<unknown>(null);
  const [paymentStatusError, setPaymentStatusError] = useState<unknown>(null);
  const [optionsLoading, setOptionsLoading] = useState(false);
  const [layoutLoading, setLayoutLoading] = useState(false);
  const [loadVersion, setLoadVersion] = useState(0);
  const [optionsVersion, setOptionsVersion] = useState(0);
  const [layoutVersion, setLayoutVersion] = useState(0);
  const [paymentCheckVersion, setPaymentCheckVersion] = useState(0);
  const mutationRef = useRef(false);
  const accountIdRef = useRef(accountId);
  const returningFromPaymentRef = useRef(false);
  const guestAccessLifecycleRef = useRef(0);
  const selectedZone = options.find((option) => option.zoneId === zoneId);

  useEffect(() => {
    discardLegacyGuestReservationHistory();
  }, []);

  useEffect(() => {
    if (accountId) return;
    const lifecycle = ++guestAccessLifecycleRef.current;
    const onPageHide = () => {
      if (!returningFromPaymentRef.current) discardGuestReservationAccess();
    };
    window.addEventListener("pagehide", onPageHide);
    return () => {
      window.removeEventListener("pagehide", onPageHide);
      // StrictMode reconnects effects immediately. Only discard access after an
      // actual departure, while still clearing it when the booking popup closes.
      queueMicrotask(() => {
        if (guestAccessLifecycleRef.current === lifecycle && !returningFromPaymentRef.current) discardGuestReservationAccess();
      });
    };
  }, [accountId]);

  useLayoutEffect(() => {
    accountIdRef.current = accountId;
    setReservations([]);
    setCurrent(null);
    setSepayPayment(null);
    setError("");
    setReadError(null);
    setPartialError(null);
    setPaymentStatusError(null);
    setBusy(false);
    mutationRef.current = false;
    setLoading(true);
  }, [accountId, parkingLotId, publicFlow, reservationId]);

  useEffect(() => {
    if (authenticationStatus === "initializing" || (authenticationStatus !== "unauthenticated" && !accountId)) {
      if (authenticationStatus === "error") {
        setError("Không thể xác định tài khoản hiện tại. Vui lòng đăng nhập lại.");
        setLoading(false);
      }
      return;
    }
    let active = true;
    const controller = new AbortController();
    const isCurrentAccount = () => active && accountIdRef.current === accountId;
    setLoading(true);
    setReadError(null);
    setPartialError(null);
    const request = Promise.resolve().then(() => reservationId
      ? (publicFlow ? getCustomerReservation(reservationId, accountId, { signal: controller.signal }) : getOwnedReservation(reservationId, { signal: controller.signal }))
        .then((response) => { if (isCurrentAccount()) setCurrent(response.data); })
      : parkingLotId
        ? getPublicParkingLotDirectory({ signal: controller.signal }).then((response) => { if (isCurrentAccount()) setLots(response.data ?? []); })
        : loadReservationList(accountId, canReadOwnedReservations, controller.signal)
          .then((values) => { if (isCurrentAccount()) { setReservations(values.items); setPartialError(values.error); } }));
    void request.catch((cause: unknown) => { if (isCurrentAccount()) setReadError(cause); })
      .finally(() => { if (isCurrentAccount()) setLoading(false); });
    return () => { active = false; controller.abort(); };
  }, [accountId, authenticationStatus, canReadOwnedReservations, loadVersion, parkingLotId, publicFlow, reservationId]);

  useEffect(() => {
    if (!parkingLotId || !vehicleTypeId) return;
    let active = true;
    const controller = new AbortController();
    let timer: number | undefined;
    setOptions([]);
    setOptionsError(null);
    setOptionsLoading(true);
    setZoneId("");
    setParkingSpaceId("");
    const refresh = async () => {
      try {
        const response = await getReservationOptions(parkingLotId, vehicleTypeId, { signal: controller.signal });
        if (!active) return;
        setOptions(response.data ?? []);
        setOptionsError(null);
      } catch (cause) {
        if (!active) return;
        setOptionsError(cause);
        if (!apiFailure(cause, "").retryable) return;
      } finally {
        if (active) setOptionsLoading(false);
      }
      if (active) timer = window.setTimeout(refresh, 5000);
    };
    void refresh();
    return () => { active = false; controller.abort(); window.clearTimeout(timer); };
  }, [optionsVersion, parkingLotId, vehicleTypeId]);

  useEffect(() => {
    if (!parkingLotId || !zoneId || selectedZone?.trackingMode !== "SPACE") return;
    let active = true;
    const controller = new AbortController();
    setLayout(null);
    setLayoutLoading(true);
    setLayoutError(null);
    void getPublicReservationLayout(parkingLotId, zoneId, { signal: controller.signal })
      .then((response) => { if (active) setLayout(response.data); })
      .catch((cause: unknown) => { if (active && !(isApiError(cause) && cause.status === 404)) setLayoutError(cause); })
      .finally(() => { if (active) setLayoutLoading(false); });
    return () => { active = false; controller.abort(); };
  }, [layoutVersion, parkingLotId, zoneId, selectedZone?.trackingMode]);

  useEffect(() => {
    const activeReservationId = current?.reservationId ?? reservationId;
    if (!activeReservationId || current?.status !== "PENDING_PAYMENT") return;
    let active = true;
    const controller = new AbortController();
    let timer: number | undefined;
    async function checkStatus() {
      try {
        const response = await (publicFlow ? getCustomerReservation(activeReservationId!, accountId, { signal: controller.signal }) : getOwnedReservation(activeReservationId!, { signal: controller.signal }));
        if (!active || accountIdRef.current !== accountId) return;
        setCurrent(response.data);
        setPaymentStatusError(null);
        if (response.data.status !== "PENDING_PAYMENT") return;
      } catch (cause) {
        if (!active || accountIdRef.current !== accountId) return;
        setPaymentStatusError(cause);
        if (!apiFailure(cause, "").retryable) return;
      }
      if (active) timer = window.setTimeout(checkStatus, 4000);
    }
    if (paymentCheckVersion) void checkStatus();
    else timer = window.setTimeout(checkStatus, 4000);
    return () => { active = false; controller.abort(); window.clearTimeout(timer); };
  }, [accountId, reservationId, current?.reservationId, current?.status, paymentCheckVersion, publicFlow]);

  const lot = useMemo(() => lots.find((item) => item.parkingLotId === parkingLotId), [lots, parkingLotId]);
  const availableSpaces = useMemo(() => selectedZone?.spaces ?? [], [selectedZone]);
  const availableIds = useMemo(() => new Set(availableSpaces.map((space) => space.parkingSpaceId)), [availableSpaces]);
  const visibleItems = useMemo(() => (layout?.items ?? []).filter((item) =>
    item.vehicleTypeId === vehicleTypeId), [layout, vehicleTypeId]);
  const spaceVisuals = useMemo(() => new Map<string, LayoutSpaceVisualState>(visibleItems.flatMap((item) =>
    item.parkingSpaceId ? [[item.parkingSpaceId, {
      status: availableIds.has(item.parkingSpaceId) ? "AVAILABLE" as const : "UNAVAILABLE" as const,
    }]] : [])), [visibleItems, availableIds]);
  const selectedSpace = availableSpaces.find((space) => space.parkingSpaceId === parkingSpaceId);

  useEffect(() => {
    if (parkingSpaceId && !availableIds.has(parkingSpaceId)) setParkingSpaceId("");
  }, [availableIds, parkingSpaceId]);

  function selectFromMap(selection: CanvasSelection[]) {
    const chosen = [...selection].reverse().find((item) => item.kind === "space");
    if (chosen?.kind !== "space") return;
    const item = visibleItems.find((space) => space.spaceCode.toUpperCase() === chosen.code.toUpperCase());
    if (item?.parkingSpaceId && availableIds.has(item.parkingSpaceId)) setParkingSpaceId(item.parkingSpaceId);
  }

  async function submit() {
    if (mutationRef.current || loading || readError || optionsLoading || optionsError || !parkingLotId || !selectedZone || !vehicleTypeId || !policyAccepted) return;
    mutationRef.current = true;
    const requestAccountId = accountId;
    setBusy(true);
    setError("");
    try {
      const created = await createCustomerReservation({
        parkingLotId,
        zoneId: selectedZone.zoneId,
        parkingSpaceId: selectedZone.trackingMode === "SPACE" ? parkingSpaceId : null,
        vehicleTypeId,
        licensePlate: licensePlate.trim(),
        policyAccepted,
      }, accountId);
      if (accountIdRef.current !== requestAccountId) return;
      if (created.data.paymentMethod === "VNPAY") {
        prepareReservationReturn(created.data.paymentMethod, created.data.reservation.reservationId, Boolean(onClose));
        returningFromPaymentRef.current = true;
        window.location.assign(created.data.paymentUrl);
        return;
      }
      setCurrent(created.data.reservation);
      setSepayPayment({
        paymentMethod: "SEPAY",
        paymentUrl: created.data.paymentUrl,
        transactionRef: created.data.transactionRef,
        bankCode: created.data.bankCode,
        accountNumber: created.data.accountNumber,
        accountHolder: created.data.accountHolder,
        expiresAt: created.data.paymentExpiresAt,
      });
    } catch (cause) {
      if (accountIdRef.current === requestAccountId) setError(isUncertainApiResult(cause)
        ? "Chưa nhận được kết quả đặt chỗ. Hãy kiểm tra đặt chỗ hoặc tra cứu biển số trước khi gửi lại yêu cầu." : errorMessage(cause));
      if (accountIdRef.current === requestAccountId && parkingLotId && vehicleTypeId) {
        void getReservationOptions(parkingLotId, vehicleTypeId)
          .then((response) => { if (accountIdRef.current === requestAccountId) setOptions(response.data ?? []); })
          .catch(() => undefined);
      }
    } finally {
      if (accountIdRef.current === requestAccountId) { setBusy(false); mutationRef.current = false; }
    }
  }

  async function payPending(reservation: CustomerReservation) {
    if (mutationRef.current || paymentStatusError) return;
    mutationRef.current = true;
    const requestAccountId = accountId;
    setBusy(true);
    setError("");
    try {
      const payment = await startReservationPayment(reservation, accountId, !publicFlow, Boolean(onClose));
      if (accountIdRef.current !== requestAccountId) return;
      if (payment.paymentMethod === "VNPAY") {
        returningFromPaymentRef.current = true;
        window.location.assign(payment.paymentUrl);
        return;
      }
      setSepayPayment(payment);
    } catch (cause) {
      if (accountIdRef.current === requestAccountId) {
        setError(isUncertainApiResult(cause) ? "Chưa xác nhận được yêu cầu thanh toán. Hãy kiểm tra trạng thái đặt chỗ trước khi thanh toán lại." : errorMessage(cause));
      }
    } finally {
      if (accountIdRef.current === requestAccountId) { setBusy(false); mutationRef.current = false; }
    }
  }

  async function cancel(reservation: CustomerReservation) {
    if (mutationRef.current) return;
    const requestAccountId = accountId;
    if (!await confirm({ title: "Hủy đặt chỗ", tone: "danger", message: "Hủy đặt chỗ sẽ giải phóng chỗ ngay và không hoàn tiền đã trả. Bạn xác nhận hủy?" })) return;
    if (accountIdRef.current !== requestAccountId) return;
    if (mutationRef.current) return;
    mutationRef.current = true;
    setBusy(true);
    setError("");
    try {
      const response = await (publicFlow
        ? cancelCustomerReservation(reservation.reservationId, accountId)
        : cancelOwnedReservation(reservation.reservationId));
      if (accountIdRef.current === requestAccountId) setCurrent(response.data);
    } catch (cause) {
      if (accountIdRef.current === requestAccountId) setError(isUncertainApiResult(cause)
        ? "Chưa xác nhận được việc hủy đặt chỗ. Hãy tải lại trạng thái đặt chỗ trước khi thực hiện thao tác khác." : errorMessage(cause));
    } finally {
      if (accountIdRef.current === requestAccountId) { setBusy(false); mutationRef.current = false; }
    }
  }

  const Container = embedded ? "div" : "main";
  return (
    <Container className={embedded ? "tw-min-w-0" : "tw-mx-auto tw-w-full tw-max-w-4xl tw-px-4 tw-py-8"}>
      {!embedded ? <div className="tw-mb-5 tw-flex tw-flex-wrap tw-items-center tw-justify-between tw-gap-3">
        <h1 className="tw-m-0 tw-text-2xl tw-font-black tw-text-slate-950">Đặt chỗ trước</h1>
        <div className="tw-flex tw-items-center tw-gap-4">
          <Link to={accountId ? (canReadOwnedReservations ? "/customer/reservations" : "/reservations") : "/parking-lots/nearby?tab=lookup"}
            className="tw-text-sm tw-font-bold">{accountId ? "Đặt chỗ của tôi" : "Tra cứu vị trí đỗ xe"}</Link>
          {onClose ? <button type="button" onClick={onClose} aria-label="Đóng form đặt chỗ" autoFocus
            className="tw-rounded-lg tw-border-0 tw-bg-slate-100 tw-px-3 tw-py-1 tw-text-xl tw-font-bold tw-text-slate-700">×</button> : null}
        </div>
      </div> : null}
      {loading ? <DataState kind="loading" title="Đang tải thông tin đặt chỗ" className="tw-mb-4" /> : null}
      <ApiErrorState error={readError || partialError} fallback="Không tải được đầy đủ thông tin đặt chỗ. Vui lòng thử tải lại dữ liệu." onRetry={() => setLoadVersion((value) => value + 1)} className="tw-mb-4" />
      {busy ? <DataState kind="loading" title="Đang xử lý yêu cầu đặt chỗ" description="Vui lòng chờ kết quả trước khi thực hiện thao tác khác." className="tw-mb-4" /> : null}
      {error ? <DataState kind="error" title="Chưa thể hoàn tất thao tác" description={error} className="tw-mb-4" /> : null}
      <ApiErrorState error={paymentStatusError} fallback="Chưa kiểm tra được trạng thái thanh toán. Không thanh toán lại trước khi kết quả được xác nhận." onRetry={() => setPaymentCheckVersion((value) => value + 1)} retryLabel="Kiểm tra lại trạng thái" className="tw-mb-4" />

      {current ? (
        <section className="tw-rounded-xl tw-border tw-border-solid tw-border-slate-200 tw-bg-white tw-p-5 tw-shadow-sm">
          <h2 className="tw-mt-0 tw-text-lg tw-font-bold">{statusLabel(current.status)}</h2>
          <div className="tw-grid tw-gap-x-8 sm:tw-grid-cols-2">
            <div>
              <p>Biển số: <strong>{current.licensePlate}</strong></p>
              <p>Đã trả trước: <strong>{money(current.prepaidAmount)}</strong></p>
              <p>Thanh toán thành công: {dateTime(current.paidAt)}</p>
            </div>
            <div>
              <p>Bãi xe: <strong>{current.parkingLotName ?? "Chưa rõ"}</strong></p>
              {current.status === "PENDING_PAYMENT" ? <p>Hoàn tất thanh toán trước: <strong>{dateTime(current.paymentHoldExpiresAt)}</strong></p> : null}
              <p>Hạn check-in: <strong>{dateTime(current.checkInDeadline)}</strong></p>
              <p>{current.parkingSpaceId ? <>
                Vị trí đã chọn: <strong>{current.parkingLevelName ?? "Chưa phân tầng"} · {current.zoneName ?? "Chưa rõ khu"} · Ô {current.parkingSpaceCode ?? "Chưa rõ"}</strong>
              </> : "Đã giữ một suất trong khu vực Capacity"}</p>
            </div>
          </div>
          {current.status === "PENDING_PAYMENT" && new Date(current.paymentHoldExpiresAt).getTime() > Date.now() ? (
            sepayPayment ? (
              <div className="tw-mt-5 tw-grid tw-gap-5 tw-rounded-xl tw-bg-blue-50 tw-p-4 md:tw-grid-cols-[280px_1fr]">
                <img src={sepayPayment.paymentUrl} alt="Mã VietQR thanh toán đặt chỗ qua SePay"
                  className="tw-mx-auto tw-w-full tw-max-w-[280px] tw-rounded-xl tw-bg-white tw-p-2" />
                <div className="tw-text-sm tw-leading-6 tw-text-slate-800">
                  <h3 className="tw-mt-0 tw-text-base tw-font-black">Thanh toán qua SePay</h3>
                  <p>Ngân hàng: <strong>{sepayPayment.bankCode}</strong></p>
                  <p>Số tài khoản: <strong>{sepayPayment.accountNumber}</strong></p>
                  <p>Chủ tài khoản: <strong>{sepayPayment.accountHolder}</strong></p>
                  <p>Nội dung chuyển khoản: <strong>{sepayPayment.transactionRef}</strong></p>
                  <p className="tw-mb-0 tw-text-red-700">Vui lòng giữ nguyên số tiền và nội dung chuyển khoản. Hệ thống sẽ tự cập nhật sau khi nhận webhook SePay.</p>
                </div>
              </div>
            ) : (
              <button disabled={busy || Boolean(paymentStatusError)} type="button" onClick={() => void payPending(current)}
                className="tw-rounded-lg tw-border-0 tw-bg-blue-700 tw-px-4 tw-py-2 tw-font-bold tw-text-white">
                Tiếp tục thanh toán qua {current.prepaidAmount < VNPAY_MINIMUM_AMOUNT ? "SePay" : "VNPay"}
              </button>
            )
          ) : null}
          {current.status === "PAYMENT_REVIEW" ? <p>Khoản thanh toán cần được nhân viên đối soát thủ công. Chưa có chỗ được xác nhận.</p> : null}
          {current.status === "HELD" ? <p className="tw-mb-0 tw-mt-4">Vui lòng cung cấp biển số đúng với thông tin đã đăng ký đặt chỗ khi đến bãi</p> : null}
          {(current.status === "HELD" && current.checkInDeadline && current.paidAt) || current.status === "PENDING_PAYMENT"
            ? <ReservationCountdown reservation={current} /> : null}
          {current.status === "HELD" ? (
            <div className="tw-mt-5 tw-flex tw-justify-center">
              <button disabled={busy} type="button" onClick={() => void cancel(current)}
                className="tw-rounded-lg tw-border tw-border-solid tw-border-red-200 tw-bg-white tw-px-4 tw-py-2 tw-font-bold tw-text-red-700">
                Hủy đặt chỗ
              </button>
            </div>
          ) : null}
        </section>
      ) : null}

      {!reservationId && !parkingLotId && !loading && !readError ? (
        <section className="tw-space-y-3">
          <Link to={accountId ? "/parking-lots/nearby" : "/parking-lots/nearby?tab=lookup"}
            className="tw-inline-flex tw-items-center tw-gap-1.5 tw-text-sm tw-font-semibold tw-text-blue-700"
            onClick={(event) => {
              const action = accountId ? onClose : onLookup;
              if (!action || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
              event.preventDefault();
              action();
            }}>
            <i className="fas fa-arrow-left" aria-hidden="true" />
            {accountId ? "Tìm bãi xe" : "Tra cứu vị trí đỗ xe"}</Link>
          {!accountId ? <p>Khách vãng lai có thể xem kết quả khi đang đặt chỗ. Sau khi rời trang, vui lòng tra cứu vị trí đỗ xe bằng biển số.</p> : null}
          {accountId ? (reservations.length === 0 ? (!partialError ? <DataState kind="empty" title="Bạn chưa có đặt chỗ nào" description="Tìm bãi xe phù hợp để bắt đầu đặt chỗ." /> : null) : reservations.map(({ reservation, owned }) => (
            <Link key={reservation.reservationId} to={`${owned ? "/customer/reservations" : "/reservations"}/${reservation.reservationId}`}
              onClick={(event) => {
                if (!onSelectReservation || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
                event.preventDefault();
                onSelectReservation(reservation.reservationId, owned);
              }}
              className="tw-flex tw-items-center tw-justify-between tw-gap-3 tw-rounded-lg tw-border tw-border-solid tw-border-slate-200 tw-bg-white tw-p-4 tw-no-underline hover:tw-border-blue-400 focus-visible:tw-outline-blue-600">
              <span className="tw-min-w-0 tw-break-words">
                <strong>{reservation.licensePlate}</strong> · {statusLabel(reservation.status)} · {money(reservation.prepaidAmount)}
                {reservation.parkingLotName ? <span className="tw-mt-1 tw-block tw-text-sm tw-text-slate-600">{reservation.parkingLotName}</span> : null}
              </span>
              <i className="fas fa-arrow-right tw-shrink-0 tw-text-blue-600" aria-hidden="true" />
            </Link>
          ))) : null}
        </section>
      ) : null}

      {parkingLotId && !reservationId && !current && !loading && !readError && !lot ? <DataState kind="empty" title="Bãi xe hiện không nhận đặt chỗ" description="Hãy chọn một bãi xe khác trong danh sách tìm bãi." /> : null}
      {parkingLotId && !reservationId && !current && !loading && !readError && lot ? (
        <section className="tw-space-y-5 tw-rounded-xl tw-border tw-border-solid tw-border-slate-200 tw-bg-white tw-p-5 tw-shadow-sm">
          <div><h2 className="tw-mt-0 tw-text-lg tw-font-bold">{lot?.name ?? "Bãi xe"}</h2><p>{lot?.addressDisplay}</p></div>
          <label className="tw-block tw-font-semibold">Loại xe
            <SelectMenu ariaLabel="Loại xe đặt chỗ"
                  value={vehicleTypeId}
                  onChange={(selectedValue) => setVehicleTypeId(selectedValue)}
                  triggerClassName={"tw-mt-1 tw-block tw-w-full tw-rounded-lg tw-border tw-border-solid tw-border-slate-300 tw-p-2"}
                  options={[{ label: "Chọn loại xe", value: "" }, ...(lot?.vehicleTypes ?? []).map((type) => ({ label: `${type.name}${type.acceptingNew === false ? " · Ngừng nhận mới" : type.visitorAvailable <= 0 ? " · Hết chỗ" : ""}`, value: type.vehicleTypeId, disabled: type.acceptingNew === false || type.visitorAvailable <= 0 }))]} portal clearValue="" />
          </label>
          {vehicleTypeId && optionsLoading ? <DataState kind="loading" title="Đang kiểm tra chỗ trống" /> : null}
          {vehicleTypeId ? <ApiErrorState error={optionsError} fallback="Không tải được chỗ trống. Hãy kiểm tra lại trước khi xác nhận đặt chỗ." onRetry={() => setOptionsVersion((value) => value + 1)} /> : null}
          {vehicleTypeId && !optionsLoading && !optionsError && options.length === 0 ? <DataState kind="empty" title="Hiện không có khu vực còn chỗ phù hợp" description="Hãy chọn loại xe hoặc bãi xe khác." /> : null}
          {options.length > 0 ? <label className="tw-block tw-font-semibold">Khu vực
            <SelectMenu ariaLabel="Khu vực đặt chỗ"
                  value={zoneId}
                  onChange={(selectedValue) => { setZoneId(selectedValue); setParkingSpaceId(""); }}
                  triggerClassName={"tw-mt-1 tw-block tw-w-full tw-rounded-lg tw-border tw-border-solid tw-border-slate-300 tw-p-2"}
                  options={[{ label: "Chọn khu vực", value: "" }, ...options.map((option) => ({ label: `${option.zoneName} · ${getEnumLabel("trackingMode", option.trackingMode)} · còn ${option.available}`, value: option.zoneId }))]} portal clearValue="" />
          </label> : null}
          {selectedZone?.trackingMode === "SPACE" ? <div className="tw-space-y-2">
            <p className="tw-mb-1 tw-font-semibold">Chọn vị trí trên sơ đồ bãi xe</p>
            <p className="tw-text-sm tw-text-slate-600">Ô xanh có thể đặt; ô xám hiện không thể đặt. Trạng thái tự cập nhật mỗi 5 giây.</p>
            {layout && visibleItems.length > 0 ? <div className="tw-h-[640px] tw-overflow-hidden">
              <LayoutCanvas
                vehicleTypes={lot?.vehicleTypes ?? []}
                canvasWidth={Math.max(1200, ...visibleItems.map((item) => item.x + item.width + 50))}
                canvasHeight={Math.max(800, ...visibleItems.map((item) => item.y + item.height + 50))}
                elements={layout.elements}
                items={visibleItems}
                onElementsChange={() => undefined}
                onItemsChange={() => undefined}
                onSelect={selectFromMap}
                readOnly
                selected={selectedSpace ? [{ kind: "space", code: selectedSpace.code }] : []}
                spaceVisuals={spaceVisuals}
              />
            </div> : !layoutLoading && !layoutError ? <DataState kind="empty" title="Sơ đồ khu vực chưa được xuất bản" description="Chọn trong các ô còn trống bên dưới." /> : null}
            {layoutLoading ? <DataState kind="loading" title="Đang tải sơ đồ khu vực" /> : null}
            <ApiErrorState error={layoutError} fallback="Không tải được sơ đồ. Bạn vẫn có thể chọn các ô trống đã được xác nhận bên dưới." onRetry={() => setLayoutVersion((value) => value + 1)} />
            {!layout && !layoutLoading ? <div className="tw-grid tw-grid-cols-4 tw-gap-2 sm:tw-grid-cols-6">
              {availableSpaces.map((space) => <button key={space.parkingSpaceId} type="button"
                onClick={() => setParkingSpaceId(space.parkingSpaceId)}
                className={`tw-rounded-lg tw-border tw-border-solid tw-p-2 tw-font-semibold ${parkingSpaceId === space.parkingSpaceId ? "tw-border-blue-700 tw-bg-blue-100" : "tw-border-green-400 tw-bg-green-50"}`}>
                {space.code}
              </button>)}
            </div> : null}
            <p className="tw-text-sm">Đã chọn: <strong>{selectedSpace?.code ?? "Chưa chọn vị trí"}</strong></p>
          </div> : null}
          {selectedZone?.trackingMode === "CAPACITY" ? <p>Hệ thống sẽ giữ một suất trong khu vực này; vị trí cụ thể được bố trí khi bạn đến.</p> : null}
          <label className="tw-block tw-font-semibold">Biển số
            <input value={licensePlate} onChange={(event) => setLicensePlate(event.target.value)} maxLength={20}
              className="tw-mt-1 tw-block tw-w-full tw-rounded-lg tw-border tw-border-solid tw-border-slate-300 tw-p-2" />
          </label>
          {selectedZone ? <div className="tw-rounded-lg tw-bg-amber-50 tw-p-4 tw-text-sm tw-leading-6 tw-text-amber-950">
            <strong>Quy định đặt chỗ</strong>
            <p className="tw-mb-0">Bạn thanh toán trước {money(selectedZone.prepaidAmount)}, bằng giá một lượt gửi xe. Hãy hoàn tất thanh toán trong 10 phút sau khi xác nhận đặt. Thời gian tính phí bắt đầu khi thanh toán thành công. Bạn cần check-in trong 60 phút; chỗ sẽ được giải phóng nếu quá hạn.</p>
            <p className="tw-mb-0">Khi checkout, bảng giá được áp một lần cho toàn bộ thời gian từ thanh toán đến checkout. Khoản đã trả được cấn trừ; bạn chỉ trả phần phát sinh thêm. Hủy sau thanh toán hoặc không đến sẽ không được hoàn tiền.</p>
            <p className="tw-mb-0 tw-font-bold">Khoản dưới 10.000đ thanh toán bằng SePay; từ 10.000đ trở lên thanh toán bằng VNPay.</p>
          </div> : null}
          <label className="tw-flex tw-items-start tw-gap-2 tw-text-sm">
            <input type="checkbox" checked={policyAccepted} onChange={(event) => setPolicyAccepted(event.target.checked)} />
            <span>Tôi đã đọc và đồng ý với quy định tính phí, thời hạn check-in và không hoàn tiền.</span>
          </label>
          <button type="button" aria-busy={busy || undefined} disabled={busy || optionsLoading || Boolean(optionsError) || !selectedZone || !vehicleTypeId || !licensePlate.trim()
            || !policyAccepted || selectedZone.trackingMode === "SPACE" && !parkingSpaceId}
            onClick={() => void submit()}
            className="tw-w-full tw-rounded-lg tw-border-0 tw-bg-blue-700 tw-p-3 tw-font-bold tw-text-white disabled:tw-opacity-50">
            {busy ? "Đang xử lý..." : `Xác nhận và thanh toán ${money(selectedZone?.prepaidAmount ?? 0)} qua ${
              (selectedZone?.prepaidAmount ?? 0) < VNPAY_MINIMUM_AMOUNT ? "SePay" : "VNPay"
            }`}
          </button>
        </section>
      ) : null}
      {confirmationDialog}
    </Container>
  );
}
