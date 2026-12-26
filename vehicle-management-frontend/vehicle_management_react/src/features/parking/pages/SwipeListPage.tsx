import { getOperationLevels as getLevelsByLot, getOperationZones as getZones, getOperationSpaces as getZoneSpaces, getOperationLanes as fetchParkingLanes } from "@/features/parking/api/parkingOperationReadApi";
import { type ReactNode, useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useSearchParams } from "react-router-dom";

import { SelectMenu, useToast } from "@/components/ui";
import { isApiError } from "@/core/api/apiError";
import { apiFailure, isUncertainApiResult } from "@/core/api/apiFailure";
import { ApiErrorState, DataState } from "@/shared/components/ui/DataState";
import { useAuth } from "@/core/auth/useAuth";
import type { SepayPaymentResponse } from "@/features/billing/api/invoicePaymentsApi";
import {
  createParkingSepayPayment,
  createParkingVnpayPayment,
  recordParkingCashPayment,
  VNPAY_MINIMUM_AMOUNT,
} from "@/features/parking/api/parkingPaymentApi";
import { getDevices, type DeviceApiResponse } from "@/features/hardware/api/deviceApi";
import { getParkingLots, type ParkingLotApiResponse } from "@/features/parking/api/parkingLotsApi";
import {
  type ParkingLevelApi,
  type ParkingSpaceApi,
} from "@/features/parking/api/parkingLayoutApi";
import { useParkingRealtime, type ParkingRealtimeEvent } from "@/features/parking/api/parkingRealtime";
import { getGates, type GateApiResponse, type ZoneApiResponse } from "@/features/parking/api/parkingTopologyApi";
import {
  checkInParkingSession,
  checkOutParkingSession,
  fetchCardTypes,
  fetchOpenParkingSessionByCardUid,
  fetchOpenParkingSessionBySubscriptionQr,
  fetchParkingCheckOutByInvoice,
  fetchParkingCards,
  fetchVehicleTypes,
  prepareVisitorParkingCheckOut,
  recognizeLicensePlate,
  type CardTypeResponse,
  type LaneDirection,
  type LicensePlateOcrCandidate,
  type LicensePlateOcrResponse,
  type LaneResponse,
  type ParkingCardResponse,
  type ParkingCardStatus,
  type ParkingSessionCheckOutResponse,
  type ParkingSessionCheckOutPreviewResponse,
  type ParkingSessionOperationResponse,
  type ParkingSessionCheckInPreviewResponse,
  type VehicleTypeResponse,
} from "@/features/parking/api/parkingSessionApi";
import { ParkingCheckInLocationPanel } from "@/features/parking/components/ParkingCheckInLocationPanel";
import { OperationModeTabs, type ParkingOperationMode } from "@/features/parking/components/OperationModeTabs";
import { ParkingCameraPanel } from "@/features/parking/components/ParkingCameraPanel";
import {
  ParkingOperationForm,
  type CheckOutPaymentMethod,
  type ParkingOperationValidationChip,
  type ParkingOperationValidationErrors,
} from "@/features/parking/components/ParkingOperationForm";
import { ParkingSessionSummary } from "@/features/parking/components/ParkingSessionSummary";
import { useCheckInSpaceHold } from "@/features/parking/hooks/useCheckInSpaceHold";
import { useCheckInPreview } from "@/features/parking/hooks/useCheckInPreview";
import { isCompleteCardUuid, useParkingCardValidation } from "@/features/parking/hooks/useParkingCardValidation";
import { useRfidReaderOptions } from "@/features/parking/hooks/useRfidReaderOptions";
import { getSuggestedParkingSpaceId, isCheckInPreviewAdmissible } from "@/features/parking/utils/parkingCheckInState";
import { SubscriptionQrScannerModal } from "@/features/parking/components/SubscriptionQrScannerModal";
import type { SubscriptionQrVerification } from "@/features/subscriptions/api/subscriptionQrApi";
import {
  UserGuideHelpButton,
  userGuideAnchorProps,
  useUserGuideActivation,
} from "@/features/user-guide";
import { cn } from "@/lib/cn";
import { hasAnyPermission } from "@/shared/auth/permissions";
import { formatApplicationDateTime, todayApplicationIsoDate } from "@/shared/time/applicationTime";

type OcrStatus = "idle" | "recognizing" | "success" | "review" | "error";
type OperationReadKey = "lots" | "topology" | "cardTypes" | "vehicleTypes" | "cameras" | "lanes" | "cards" | "checkout" | "payment";

const CARD_TYPE_REGISTERED = "REGISTERED";
const CARD_TYPE_VISITOR = "VISITOR";
const LOCAL_CAMERA_ID = "local-browser-camera";
const LOCAL_CAMERA_LABEL = "Camera mặc định";
const PENDING_VNPAY_CHECKOUT_KEY = "parking.pending-vnpay-checkout";
const DEFAULT_CHECK_IN_VEHICLE_TYPE_BY_LANE_KEY = "parking.operations.default-check-in-vehicle-type-by-lane";

type PendingVnpayCheckOut = {
  invoiceId: string;
  parkingSessionId: string;
  savedAt: string;
};

type ParkingCameraValidationErrors = {
  licensePlateImage?: string;
  vehicleImage?: string;
  personImage?: string;
};

function readPendingVnpayCheckOut(): PendingVnpayCheckOut | null {
  try {
    const rawValue = sessionStorage.getItem(PENDING_VNPAY_CHECKOUT_KEY);
    if (!rawValue) return null;
    const parsed = JSON.parse(rawValue) as Partial<PendingVnpayCheckOut> & {
      result?: ParkingSessionCheckOutResponse;
    };
    const pendingCheckOut = {
      invoiceId: parsed.invoiceId ?? parsed.result?.invoice?.invoiceId ?? "",
      parkingSessionId:
        parsed.parkingSessionId ?? parsed.result?.parkingSession?.parkingSessionId ?? "",
      savedAt: parsed.savedAt ?? new Date().toISOString(),
    } satisfies PendingVnpayCheckOut;
    if (!pendingCheckOut.invoiceId || !pendingCheckOut.parkingSessionId) return null;
    if (parsed.result) writePendingVnpayCheckOut(pendingCheckOut);
    return pendingCheckOut;
  } catch {
    return null;
  }
}

function writePendingVnpayCheckOut(pendingCheckOut: PendingVnpayCheckOut) {
  sessionStorage.setItem(PENDING_VNPAY_CHECKOUT_KEY, JSON.stringify(pendingCheckOut));
}

function storePendingVnpayCheckOut(result: ParkingSessionCheckOutResponse) {
  const invoiceId = result.invoice?.invoiceId;
  const parkingSessionId = result.parkingSession?.parkingSessionId;
  if (!invoiceId || !parkingSessionId) return;
  writePendingVnpayCheckOut({
    invoiceId,
    parkingSessionId,
    savedAt: new Date().toISOString(),
  });
}

function clearPendingVnpayCheckOut() {
  sessionStorage.removeItem(PENDING_VNPAY_CHECKOUT_KEY);
}

function readDefaultCheckInVehicleTypesByLane(): Record<string, string> {
  if (typeof window === "undefined") return {};
  try {
    const value = JSON.parse(window.localStorage.getItem(DEFAULT_CHECK_IN_VEHICLE_TYPE_BY_LANE_KEY) ?? "{}");
    if (!value || typeof value !== "object" || Array.isArray(value)) return {};
    return Object.fromEntries(Object.entries(value).filter((entry): entry is [string, string] => typeof entry[1] === "string"));
  } catch {
    return {};
  }
}

function writeDefaultCheckInVehicleTypesByLane(defaults: Record<string, string>) {
  try {
    window.localStorage.setItem(DEFAULT_CHECK_IN_VEHICLE_TYPE_BY_LANE_KEY, JSON.stringify(defaults));
    return true;
  } catch {
    return false;
  }
}

function normalizeCardInput(value: string) {
  return value.trim().toLowerCase();
}

function formatCurrentCheckOutTime() {
  return formatApplicationDateTime(new Date());
}

function formatDateOnly(value?: string) {
  if (!value) return "";
  const [year, month, day] = value.split("-");
  if (!year || !month || !day) return value;
  return `${day}/${month}/${year}`;
}

function getRegisteredCardAvailabilityError(card?: ParkingCardResponse) {
  if (!card) return "";

  const today = todayApplicationIsoDate();
  if (card.effectiveFrom && today < card.effectiveFrom) {
    return `Vé đăng ký chưa đến ngày hiệu lực. Có thể ghi nhận xe vào từ ${formatDateOnly(card.effectiveFrom)}.`;
  }
  if (card.effectiveTo && today > card.effectiveTo) {
    return `Vé đăng ký đã hết hiệu lực từ ${formatDateOnly(card.effectiveTo)}.`;
  }
  return "";
}

function normalizeCardTypeCode(cardType?: CardTypeResponse) {
  return (cardType?.code ?? "").trim().toUpperCase();
}

function isEligibleParkingCard(
  card: ParkingCardResponse,
  mode: ParkingOperationMode,
  cardTypeById: Map<string, CardTypeResponse>,
  hasCardTypeMetadata: boolean,
) {
  if (mode === "check-out") return card.status === "IN_USE";
  if (!hasCardTypeMetadata) return card.status === "AVAILABLE" || card.status === "ASSIGNED";

  const cardTypeCode = normalizeCardTypeCode(card.cardTypeId ? cardTypeById.get(card.cardTypeId) : undefined);
  return (
    (card.status === "AVAILABLE" && cardTypeCode === CARD_TYPE_VISITOR) ||
    (card.status === "ASSIGNED" && cardTypeCode === CARD_TYPE_REGISTERED)
  );
}

function getCardOptionLabel(card: ParkingCardResponse, cardTypeById: Map<string, CardTypeResponse>) {
  const cardType = card.cardTypeId ? cardTypeById.get(card.cardTypeId) : undefined;
  const cardTypeLabel = cardType?.name || cardType?.code;

  return [card.cardNumber, card.uid, cardTypeLabel].filter(Boolean).join(" • ");
}

function getCameraOptionLabel(device: DeviceApiResponse) {
  return [device.deviceCode, device.name].filter(Boolean).join(" • ") || "Camera chưa đặt tên";
}

function isLocalCamera(cameraId: string) {
  return cameraId === LOCAL_CAMERA_ID;
}

function FilterSelect({
  ariaLabel,
  className,
  icon,
  label,
  onChange,
  options,
  portalViewportPadding,
  selectedOptionAdornment,
  value,
}: {
  ariaLabel: string;
  className?: string;
  icon?: string;
  label: string;
  onChange: (value: string) => void;
  options: Array<{ label: string; value: string }>;
  portalViewportPadding?: number;
  selectedOptionAdornment?: ReactNode;
  value: string;
}) {
  const selectedLabel = options.find((option) => option.value === value)?.label ?? options[0]?.label;

  return (
    <div className={cn("tw-grid tw-min-w-0 tw-gap-[0.35rem]", className)}>
      <span className="tw-text-[0.78rem] tw-font-bold tw-text-vm-slate-500">{label}</span>
      <div
        className={cn(
          "tw-flex tw-h-10 tw-min-w-0 tw-items-center tw-gap-2 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-px-3 tw-shadow-[0_8px_18px_rgba(15,23,42,0.035)]",
        )}
        title={selectedLabel}
      >
        <div className="tw-flex tw-min-w-0 tw-flex-1 tw-items-center tw-gap-2">
          {icon ? (
            <span className="tw-inline-flex tw-w-5 tw-flex-shrink-0 tw-items-center tw-justify-center tw-text-vm-slate-700">
              <i className={icon} />
            </span>
          ) : null}
          <SelectMenu
            ariaLabel={ariaLabel}
            className="tw-min-w-0 tw-flex-1"
            options={options}
            portal
            portalFitContent
            portalViewportPadding={portalViewportPadding}
            selectedOptionAdornment={selectedOptionAdornment}
            truncateTriggerLabel
            value={value}
            clearValue={options[0]?.value}
            onChange={onChange}
            triggerClassName="!tw-h-8 !tw-min-h-0 !tw-border-0 !tw-bg-transparent !tw-px-0 !tw-py-0 !tw-shadow-none tw-text-[0.84rem]"
          />
        </div>
      </div>
    </div>
  );
}

function CheckInVehicleTypeSelect({
  defaultValue,
  disabled,
  error,
  onChange,
  onSetDefault,
  options,
  value,
}: {
  defaultValue: string;
  disabled: boolean;
  error?: string;
  onChange: (value: string) => void;
  onSetDefault: (value: string) => void;
  options: Array<{ label: string; value: string }>;
  value: string;
}) {
  return (
    <div className="tw-grid tw-min-w-0 tw-gap-1">
      <span className="tw-text-[0.78rem] tw-font-bold tw-text-vm-slate-500">Loại xe</span>
      <div className={cn(
        "tw-flex tw-h-10 tw-min-w-0 tw-items-center tw-rounded-vm-md tw-border tw-border-solid tw-bg-white tw-pl-3 tw-shadow-[0_8px_18px_rgba(15,23,42,0.035)]",
        error ? "tw-border-red-300" : "tw-border-vm-slate-100",
      )}>
        <SelectMenu
          ariaLabel="Chọn loại xe check-in"
          className="tw-min-w-0 tw-flex-1"
          clearValue=""
          disabled={disabled}
          getOptionAction={(option) => {
            if (!option.value) return undefined;
            const optionIsDefault = option.value === defaultValue;
            return {
              ariaLabel: optionIsDefault
                ? `${option.label} là loại xe mặc định của làn này`
                : `Đặt ${option.label} làm loại xe mặc định của làn này`,
              content: optionIsDefault
                ? <span className="tw-whitespace-nowrap">Mặc định</span>
                : <i className="far fa-star tw-text-[0.82rem]" />,
              disabled: optionIsDefault,
              onSelect: () => onSetDefault(option.value),
              title: optionIsDefault
                ? "Loại xe mặc định của làn này"
                : `Đặt ${option.label} làm mặc định cho làn này`,
            };
          }}
          options={options}
          portal
          portalFitContent
          portalViewportPadding={24}
          triggerClassName="!tw-h-8 !tw-min-h-0 !tw-border-0 !tw-bg-transparent !tw-px-2 !tw-py-0 !tw-shadow-none tw-text-[0.84rem]"
          value={value}
          onChange={onChange}
        />
      </div>
      {error ? <span className="tw-text-[0.7rem] tw-font-bold tw-text-red-600">{error}</span> : null}
    </div>
  );
}

export function SwipeListPage() {
  const { user } = useAuth();
  const canReadGateConfiguration = hasAnyPermission(user, ["PARKING_SPACE_READ_ALL"]);
  const toast = useToast();
  const [searchParams, setSearchParams] = useSearchParams();
  const [mode, setMode] = useState<ParkingOperationMode>(() =>
    searchParams.has("vnpayResult") || searchParams.get("mode") === "check-out" ? "check-out" : "check-in",
  );
  const [checkOutPaymentMethod, setCheckOutPaymentMethod] = useState<CheckOutPaymentMethod>("CASH");
  const [cardTypes, setCardTypes] = useState<CardTypeResponse[]>([]);
  const [vehicleTypes, setVehicleTypes] = useState<VehicleTypeResponse[]>([]);
  const [parkingLots, setParkingLots] = useState<ParkingLotApiResponse[]>([]);
  const [parkingLotId, setParkingLotId] = useState("");
  const [zones, setZones] = useState<ZoneApiResponse[]>([]);
  const [gates, setGates] = useState<GateApiResponse[]>([]);
  const [parkingLevels, setParkingLevels] = useState<ParkingLevelApi[]>([]);
  const [checkOutZoneSpaces, setCheckOutZoneSpaces] = useState<ParkingSpaceApi[]>([]);
  const [cards, setCards] = useState<ParkingCardResponse[]>([]);
  const [lanes, setLanes] = useState<LaneResponse[]>([]);
  const [laneId, setLaneId] = useState("");
  const [cameraDevices, setCameraDevices] = useState<DeviceApiResponse[]>([]);
  const [cameraId, setCameraId] = useState("");
  const [cardUid, setCardUid] = useState("");
  const [hardwareScanEnabled, setHardwareScanEnabled] = useState(false);
  const [hardwareRealtimeStatus, setHardwareRealtimeStatus] = useState<"connecting" | "connected" | "disconnected">("connecting");
  const [rfidScanFailure, setRfidScanFailure] = useState<{ scope: string; message: string } | null>(null);
  const [pendingHardwareScan, setPendingHardwareScan] = useState<{
    cardUid: string;
    direction: LaneDirection;
    laneId: string;
    parkingLotId: string;
  } | null>(null);
  const [vehicleTypeId, setVehicleTypeId] = useState("");
  const [defaultCheckInVehicleTypesByLane, setDefaultCheckInVehicleTypesByLane] = useState(readDefaultCheckInVehicleTypesByLane);
  const [licensePlate, setLicensePlate] = useState("");
  const [committedLicensePlate, setCommittedLicensePlate] = useState("");
  const [note, setNote] = useState("");
  const [licensePlateImage, setLicensePlateImage] = useState<File | null>(null);
  const [vehicleImage, setVehicleImage] = useState<File | null>(null);
  const [personImage, setPersonImage] = useState<File | null>(null);
  const [checkOutPreview, setCheckOutPreview] = useState<ParkingSessionCheckOutPreviewResponse | null>(null);
  const [parkingSessionResult, setParkingSessionResult] = useState<ParkingSessionOperationResponse | null>(null);
  const [sepayCheckout, setSepayCheckout] = useState<SepayPaymentResponse | null>(null);
  const activeCheckoutInvoiceId = parkingSessionResult && "invoice" in parkingSessionResult
    ? parkingSessionResult.invoice?.invoiceId
    : undefined;
  const activeSepayCheckout = mode === "check-out" && sepayCheckout?.invoiceId === activeCheckoutInvoiceId
    ? sepayCheckout
    : null;
  const [cardError, setCardError] = useState("");
  const [parkingLotError, setParkingLotError] = useState("");
  const [vehicleTypeError, setVehicleTypeError] = useState("");
  const [cardsLoaded, setCardsLoaded] = useState(false);
  const [loadedLanesFor, setLoadedLanesFor] = useState("");
  const [isLoadingCards, setIsLoadingCards] = useState(false);
  const [isLoadingCameras, setIsLoadingCameras] = useState(false);
  const [isLoadingLanes, setIsLoadingLanes] = useState(false);
  const [cameraError, setCameraError] = useState("");
  const [laneError, setLaneError] = useState("");
  const [submitError, setSubmitError] = useState("");
  const [validationShown, setValidationShown] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [readVersions, setReadVersions] = useState<Partial<Record<OperationReadKey, number>>>({});
  const [readFailures, setReadFailures] = useState<Partial<Record<OperationReadKey, { error: unknown; fallback: string }>>>({});
  const [readLoading, setReadLoading] = useState<Partial<Record<OperationReadKey, boolean>>>({ lots: true, cardTypes: true, vehicleTypes: true });
  const startRead = useCallback((key: OperationReadKey) => {
    setReadFailures((current) => { const next = { ...current }; delete next[key]; return next; });
    setReadLoading((current) => ({ ...current, [key]: true }));
  }, []);
  const finishRead = useCallback((key: OperationReadKey) => setReadLoading((current) => ({ ...current, [key]: false })), []);
  const failRead = useCallback((key: OperationReadKey, error: unknown, fallback: string) => {
    setReadFailures((current) => ({ ...current, [key]: { error, fallback } }));
    return apiFailure(error, fallback).description;
  }, []);
  const retryRead = useCallback((key: OperationReadKey) => setReadVersions((current) => ({ ...current, [key]: (current[key] ?? 0) + 1 })), []);
  const operationInFlightRef = useRef(false);
  const [isCompletingPendingPayment, setIsCompletingPendingPayment] = useState(false);
  const [pendingPaymentError, setPendingPaymentError] = useState("");
  const [checkOutRefreshVersion, setCheckOutRefreshVersion] = useState(0);
  const [qrScannerOpen, setQrScannerOpen] = useState(false);
  const [subscriptionQrPayload, setSubscriptionQrPayload] = useState("");
  const [reservationQrPayload, setReservationQrPayload] = useState("");
  const [subscriptionQrLicensePlate, setSubscriptionQrLicensePlate] = useState("");
  const [ocrStatus, setOcrStatus] = useState<OcrStatus>("idle");
  const [ocrMessage, setOcrMessage] = useState("");
  const [ocrResult, setOcrResult] = useState<LicensePlateOcrResponse | null>(null);
  const [autoCaptureKey, setAutoCaptureKey] = useState(0);
  const [cameraResetKey, setCameraResetKey] = useState(0);
  const lastAutoCapturedCardRef = useRef("");
  const receivedHardwareScanIds = useRef(new Set<string>());
  const ocrRequestSeq = useRef(0);
  const skipInitialModeResetRef = useRef(searchParams.has("vnpayResult"));
  const restoredPendingCheckoutRef = useRef(false);
  const realtimeRefreshTimeoutRef = useRef<number | undefined>(undefined);
  const lastOperationErrorToastRef = useRef("");
  const lastCardValidationErrorToastRef = useRef("");
  const cardInputSourceRef = useRef<"manual" | "rfid">("manual");
  const operationError = submitError || parkingLotError || laneError || cameraError || cardError || vehicleTypeError;
  const isLoadingOperationData = Object.entries(readLoading).some(([key, value]) => key !== "payment" && Boolean(value));
  const operationScopeReady = !isLoadingOperationData && parkingLots.some((lot) => lot.parkingLotId === parkingLotId);
  const visibleReadFailures = Object.entries(readFailures) as Array<[OperationReadKey, { error: unknown; fallback: string }]>;
  const isReadErrorVisible = visibleReadFailures.some(([, failure]) => apiFailure(failure.error, failure.fallback).description === operationError);
  const canRunCurrentOperation = hasAnyPermission(
    user,
    [mode === "check-in" ? "PARKING_SESSION_CHECK_IN_ALL" : "PARKING_SESSION_CHECK_OUT_ALL"],
  );
  const canUseRfid = hasAnyPermission(user, ["PARKING_SESSION_CHECK_IN_ALL", "PARKING_SESSION_CHECK_OUT_ALL"]);
  const { readers, readerCode: hardwareReaderCode, isLoadingReaders, readerLoadError, selectReader, reloadReaders } = useRfidReaderOptions(parkingLotId, canUseRfid);
  const readerScope = `${parkingLotId}:${hardwareReaderCode}`;
  const rfidScanError = rfidScanFailure?.scope === readerScope ? rfidScanFailure.message : "";
  const readerPlaceholder = isLoadingReaders ? "Đang tải đầu đọc..."
    : readerLoadError ? "Không tải được đầu đọc"
      : readers.length ? "Chọn đầu đọc RFID" : "Không có đầu đọc hoạt động";
  const hardwareReaderOptions = [
    { label: readerPlaceholder, value: "" },
    ...readers.map((reader) => ({ label: reader.deviceCode, value: reader.deviceCode })),
  ];
  const activeGuideCode = mode === "check-in"
    ? "PARKING_CHECK_IN_FIRST_RUN"
    : "PARKING_CHECK_OUT_FIRST_RUN";
  useUserGuideActivation(
    activeGuideCode,
    canRunCurrentOperation && parkingLots.length > 0 && !isLoadingLanes && !isLoadingCameras,
  );

  useEffect(() => {
    if (!operationError) {
      lastOperationErrorToastRef.current = "";
      return;
    }
    if (lastOperationErrorToastRef.current === operationError) return;

    lastOperationErrorToastRef.current = operationError;
    toast.show({
      durationMs: 9000,
      message: operationError,
      title: mode === "check-in" ? "Không thể xác nhận check-in" : "Không thể xác nhận check-out",
      tone: "error",
    });
  }, [mode, operationError, toast]);

  useEffect(() => {
    const vnpayResult = searchParams.get("vnpayResult");
    if (!vnpayResult) return;
    const pendingCheckOut = readPendingVnpayCheckOut();

    if (pendingCheckOut) {
      restoredPendingCheckoutRef.current = true;
      setMode("check-out");
      setCheckOutPaymentMethod("CASH");
      setPendingPaymentError("");
      startRead("payment");
      void fetchParkingCheckOutByInvoice(pendingCheckOut.invoiceId)
        .then((latestResult) => {
          setParkingSessionResult(latestResult);
          setParkingLotId(latestResult.parkingSession?.parkingLotId ?? "");
          setLaneId(latestResult.parkingEvent?.laneId ?? "");
          if (vnpayResult === "success") {
            if (latestResult.invoice?.status === "PAID" && latestResult.barrierAction === "OPEN") {
              toast.success(
                "Thanh toán VNPAY đã được máy chủ xác nhận và lượt xe ra đã hoàn tất.",
                "Thanh toán thành công",
              );
              clearPendingVnpayCheckOut();
            } else {
              toast.warning(
                "Cổng thanh toán đã chuyển về nhưng máy chủ chưa xác nhận hóa đơn đã thanh toán.",
                "Đang chờ xác nhận thanh toán",
              );
            }
          }
        })
        .catch((error) => {
          setPendingPaymentError(failRead("payment", error, "Chưa tải được trạng thái xe ra sau thanh toán. Hãy kiểm tra hóa đơn trước khi thu tiền lại."));
        }).finally(() => finishRead("payment"));
    }

    if (vnpayResult === "success" && !pendingCheckOut) {
      toast.info(
        "Đã nhận kết quả từ VNPAY nhưng không còn dữ liệu hóa đơn để xác minh. Vui lòng kiểm tra lại phiên gửi.",
        "Cần kiểm tra trạng thái thanh toán",
      );
    } else if (vnpayResult === "cancelled") {
      toast.warning(
        "Đã trở về từ cổng thanh toán. Vui lòng đối chiếu trạng thái hóa đơn trước khi thu tiền lại.",
        "Đang kiểm tra hóa đơn",
      );
    } else if (vnpayResult !== "success") {
      toast.error(
        "Chưa xác nhận được kết quả từ cổng thanh toán. Vui lòng kiểm tra trạng thái hóa đơn.",
        "Cần đối chiếu thanh toán",
      );
    }

    const nextParams = new URLSearchParams(searchParams);
    ["vnpayResult", "transactionRef", "responseCode", "paymentStatus"].forEach((key) => nextParams.delete(key));
    setSearchParams(nextParams, { replace: true });
  }, [failRead, finishRead, searchParams, setSearchParams, startRead, toast]);

  const laneDirection: LaneDirection = mode === "check-in" ? "IN" : "OUT";
  const {
    checkCard,
    clearCardValidation,
    validatedCard,
    cardValidationError,
    isValidatingCard,
    validatedAttempt,
  } = useParkingCardValidation(parkingLotId, laneDirection);
  useEffect(() => {
    if (!cardValidationError) {
      lastCardValidationErrorToastRef.current = "";
      return;
    }
    if (lastCardValidationErrorToastRef.current === cardValidationError) return;
    lastCardValidationErrorToastRef.current = cardValidationError;
    toast.show({ title: "Không thể sử dụng thẻ", message: cardValidationError, tone: "error", durationMs: 9000 });
  }, [cardValidationError, toast]);

  useEffect(() => {
    setPendingHardwareScan(null);
    setRfidScanFailure(null);
    if (cardInputSourceRef.current !== "rfid") return;
    clearCardValidation();
    resetCardCapture();
    setCardUid("");
    cardInputSourceRef.current = "manual";
  }, [readerScope, hardwareScanEnabled, clearCardValidation]);
  const cardStatuses: ParkingCardStatus[] = mode === "check-in" ? ["AVAILABLE", "ASSIGNED"] : ["IN_USE"];
  const cardTypeById = useMemo(() => new Map(cardTypes.map((cardType) => [cardType.cardTypeId, cardType])), [cardTypes]);
  const eligibleCards = useMemo(
    () => cards.filter((card) => isEligibleParkingCard(card, mode, cardTypeById, cardTypes.length > 0)),
    [cardTypeById, cardTypes.length, cards, mode],
  );
  const selectedParkingCard = validatedCard && normalizeCardInput(cardUid) === normalizeCardInput(validatedCard.uid)
    ? validatedCard : undefined;
  const isQrCheckIn = mode === "check-in" && Boolean(subscriptionQrPayload);
  const isQrCheckOut = mode === "check-out" && Boolean(subscriptionQrPayload);
  const isQrOperation = Boolean(subscriptionQrPayload);
  const getParkingCardTypeCode = useCallback(
    (card?: ParkingCardResponse) => normalizeCardTypeCode(card?.cardTypeId ? cardTypeById.get(card.cardTypeId) : undefined),
    [cardTypeById],
  );
  const laneOptions = useMemo(() => {
    const options = lanes.map((lane) => ({
      label: lane.code || lane.name,
      value: lane.laneId,
    }));
    if (options.length) return options;
    return [{ label: isLoadingLanes ? "Đang tải làn..." : laneError ? "Không tải được danh sách làn" : "Chưa có làn hoạt động", value: "" }];
  }, [isLoadingLanes, laneError, lanes]);
  const parkingLotOptions = useMemo(() => {
    const options = parkingLots.map((parkingLot) => ({
      label: `${parkingLot.code} — ${parkingLot.name}`,
      value: parkingLot.parkingLotId,
    }));
    if (options.length) return options;
    return [{ label: readLoading.lots ? "Đang tải bãi xe..." : readFailures.lots ? "Không tải được danh sách bãi xe" : "Chưa có bãi xe đang hoạt động", value: "" }];
  }, [parkingLots, readFailures.lots, readLoading.lots]);
  const cameraOptions = useMemo(() => {
    const options = cameraDevices.map((device) => ({
      label: getCameraOptionLabel(device),
      value: device.deviceId,
    }));
    if (!options.length) {
      return [{ label: isLoadingCameras ? "Đang tải camera..." : LOCAL_CAMERA_LABEL, value: isLoadingCameras ? "" : LOCAL_CAMERA_ID }];
    }
    return [{ label: "Chọn camera", value: "" }, ...options];
  }, [cameraDevices, isLoadingCameras]);
  const selectedCamera = useMemo(
    () => cameraDevices.find((device) => device.deviceId === cameraId),
    [cameraDevices, cameraId],
  );
  const cardOptions = useMemo(() => [
    { label: isLoadingCards ? "Đang tải thẻ..." : "Quẹt hoặc chọn thẻ hợp lệ", value: "" },
    ...eligibleCards.map((card) => ({
      label: getCardOptionLabel(card, cardTypeById),
      value: card.uid,
    })),
  ], [cardTypeById, eligibleCards, isLoadingCards]);
  const vehicleTypeOptions = useMemo(() => [
    { label: "Chọn loại xe", value: "" },
    ...vehicleTypes.map((vehicleType) => ({
      label: vehicleType.name?.trim() || "Loại xe chưa đặt tên",
      value: vehicleType.vehicleTypeId,
    })),
  ], [vehicleTypes]);
  const selectedCardTypeCode = getParkingCardTypeCode(selectedParkingCard);
  const selectedIsVisitorCard =
    mode === "check-in" &&
    Boolean(selectedParkingCard) &&
    (selectedCardTypeCode
      ? selectedCardTypeCode === CARD_TYPE_VISITOR
      : selectedParkingCard?.status === "AVAILABLE");
  const selectedIsRegisteredCard =
    mode === "check-in" &&
    Boolean(selectedParkingCard) &&
    (selectedCardTypeCode
      ? selectedCardTypeCode === CARD_TYPE_REGISTERED
      : selectedParkingCard?.status === "ASSIGNED");
  const selectedRegisteredVehicleTypeId = selectedIsRegisteredCard
    ? selectedParkingCard?.registeredVehicleTypeId ?? ""
    : "";
  const selectedRequiresVehicleType = selectedIsVisitorCard;
  const selectedLocksVehicleType = selectedIsRegisteredCard && Boolean(selectedRegisteredVehicleTypeId);
  const registeredCardAvailabilityError = selectedIsRegisteredCard
    ? getRegisteredCardAvailabilityError(selectedParkingCard)
    : "";
  const canCaptureCurrentCard = isQrOperation || Boolean(
    selectedParkingCard &&
    !isValidatingCard &&
    !registeredCardAvailabilityError,
  );
  const formVehicleTypeOptions = useMemo(() => {
    const lockedVehicleTypeId = mode === "check-out" ? checkOutPreview?.parkingSession.vehicleTypeId ?? "" : selectedRegisteredVehicleTypeId;
    if (!lockedVehicleTypeId || vehicleTypeOptions.some((option) => option.value === lockedVehicleTypeId)) {
      return vehicleTypeOptions;
    }

    return [
      ...vehicleTypeOptions,
      {
        label: mode === "check-out"
          ? "Loại xe trong phiên gửi"
          : selectedParkingCard?.registeredVehicleTypeName?.trim()
            || selectedParkingCard?.registeredVehicleTypeCode?.trim()
            || "Chưa xác định loại xe đã đăng ký",
        value: lockedVehicleTypeId,
      },
    ];
  }, [checkOutPreview?.parkingSession.vehicleTypeId, mode, selectedParkingCard?.registeredVehicleTypeCode, selectedParkingCard?.registeredVehicleTypeName, selectedRegisteredVehicleTypeId, vehicleTypeOptions]);
  const defaultCheckInVehicleTypeId = defaultCheckInVehicleTypesByLane[`${parkingLotId}:${laneId}`] ?? "";
  const resolvedDefaultCheckInVehicleTypeId = useMemo(
    () => vehicleTypes.some((vehicleType) => vehicleType.vehicleTypeId === defaultCheckInVehicleTypeId)
      ? defaultCheckInVehicleTypeId
      : "",
    [defaultCheckInVehicleTypeId, vehicleTypes],
  );
  const laneVehicleTypeIds = useMemo(() => {
    const gateId = lanes.find((lane) => lane.laneId === laneId)?.gateId;
    const zoneId = gates.find((gate) => gate.gateId === gateId)?.zoneId;
    const zone = zones.find((item) => item.zoneId === zoneId);
    if (!zone) return null;
    const acceptedIds = zone.vehicleTypeIds?.length
      ? zone.vehicleTypeIds
      : zone.vehicleTypeId ? [zone.vehicleTypeId] : [];
    return acceptedIds.filter((id) => vehicleTypes.some((vehicleType) => vehicleType.vehicleTypeId === id));
  }, [gates, laneId, lanes, vehicleTypes, zones]);
  const validLaneDefaultVehicleTypeId = laneVehicleTypeIds === null
    || laneVehicleTypeIds.includes(resolvedDefaultCheckInVehicleTypeId)
    ? resolvedDefaultCheckInVehicleTypeId
    : "";
  const automaticCheckInVehicleTypeId = laneVehicleTypeIds === null
    ? validLaneDefaultVehicleTypeId
    : laneVehicleTypeIds.length === 1
      ? laneVehicleTypeIds[0]
      : validLaneDefaultVehicleTypeId;
  const checkInVehicleTypeDisabled = isQrOperation || selectedIsRegisteredCard;
  const checkInPreviewRequest = useMemo(() => {
    const normalizedPlate = licensePlate.trim();
    const committedPlate = committedLicensePlate.trim();
    const laneReady = lanes.some((lane) => lane.laneId === laneId && lane.direction === "IN");
    if (
      mode !== "check-in"
      || !parkingLotId
      || !laneReady
      || (!isQrCheckIn && !selectedParkingCard)
      || !canCaptureCurrentCard
      || ocrStatus === "recognizing"
      || !normalizedPlate
      || normalizedPlate !== committedPlate
      || (selectedRequiresVehicleType && !vehicleTypeId)
    ) {
      return null;
    }

    return {
      cardUid: isQrCheckIn ? undefined : selectedParkingCard?.uid,
      laneId,
      licensePlate: normalizedPlate,
      subscriptionQrPayload: isQrCheckIn ? subscriptionQrPayload : undefined,
      reservationQrPayload: reservationQrPayload.trim() || undefined,
      vehicleTypeId: !isQrCheckIn && selectedRequiresVehicleType ? vehicleTypeId : undefined,
    };
  }, [
    canCaptureCurrentCard,
    committedLicensePlate,
    laneId,
    lanes,
    licensePlate,
    mode,
    ocrStatus,
    parkingLotId,
    isQrCheckIn,
    selectedParkingCard,
    selectedRequiresVehicleType,
    subscriptionQrPayload,
    reservationQrPayload,
    vehicleTypeId,
  ]);
  const {
    checkInPreview,
    clearCheckInPreview,
    isLoadingCheckInPreview,
    markCheckInPreviewStale,
    previewError,
    previewStale,
    refreshCheckInPreview,
  } = useCheckInPreview({
    enabled: mode === "check-in",
    request: checkInPreviewRequest,
  });
  const requiresCheckInSpaceHold = checkInPreview?.trackingMode === "SPACE"
    && checkInPreview.customerType === "VISITOR";
  const assignedSubscriptionSpace = checkInPreview?.customerType === "SUBSCRIPTION"
    ? checkInPreview.eligibleSpaces.find((space) => space.parkingSpaceId === getSuggestedParkingSpaceId(checkInPreview))
    : undefined;
  const checkInSpaceHoldRequest = useMemo(() => (
    checkInPreviewRequest
      && requiresCheckInSpaceHold
      && !isLoadingCheckInPreview
      && !previewError
      && !previewStale
      && isCheckInPreviewAdmissible(checkInPreview)
      ? checkInPreviewRequest
      : null
  ), [checkInPreview, checkInPreviewRequest, isLoadingCheckInPreview, previewError, previewStale, requiresCheckInSpaceHold]);
  const {
    clearExpiry: clearCheckInSpaceHoldExpiry,
    error: checkInSpaceHoldError,
    expiredSpaceCode,
    hold: checkInSpaceHold,
    isLoading: isLoadingCheckInSpaceHold,
    markConsumed: markCheckInSpaceHoldConsumed,
    remainingSeconds: checkInSpaceHoldRemainingSeconds,
  } = useCheckInSpaceHold({
    enabled: mode === "check-in",
    request: checkInSpaceHoldRequest,
  });
  const checkInAdmissible = isCheckInPreviewAdmissible(checkInPreview);
  const checkInSpaceHoldReady = !requiresCheckInSpaceHold
    || Boolean(checkInSpaceHold && checkInSpaceHold.status === "HELD" && checkInSpaceHoldRemainingSeconds > 0);
  const checkInPreviewReady = Boolean(
    checkInPreview
      && !isLoadingCheckInPreview
      && !isLoadingCheckInSpaceHold
      && !previewError
      && !checkInSpaceHoldError
      && !previewStale
      && checkInAdmissible
      && checkInSpaceHoldReady,
  );
  const checkInZone = zones.find((zone) => zone.zoneId === checkInPreview?.zoneId);
  const checkInLevel = parkingLevels.find(
    (level) => level.parkingLevelId === checkInZone?.parkingLevelId,
  );
  const checkOutSession = parkingSessionResult?.parkingSession ?? checkOutPreview?.parkingSession;
  const checkOutZone = zones.find((zone) => zone.zoneId === checkOutSession?.zoneId);
  const checkOutSpace = checkOutZoneSpaces.find(
    (space) => space.parkingSpaceId === checkOutSession?.parkingSpaceId,
  );
  const resolvedCheckOutTrackingMode = checkOutSession?.trackingMode ?? checkOutZone?.trackingMode ?? null;
  const submitValidation = useMemo(() => {
    const formErrors: ParkingOperationValidationErrors = {};
    const cameraErrors: ParkingCameraValidationErrors = {};

    if (!isQrOperation && !cardUid.trim()) {
      formErrors.cardUid = "Vui lòng quẹt, nhập UID, chọn thẻ hoặc quét QR vé.";
    }
    if (!laneId) {
      formErrors.laneId = "Vui lòng chọn làn xe active.";
    }
    if (mode === "check-in" && selectedRequiresVehicleType && !vehicleTypeId) {
      formErrors.vehicleTypeId = "Vui lòng chọn loại xe cho thẻ vãng lai.";
    }
    if (!licensePlate.trim()) {
      formErrors.licensePlate = "Vui lòng nhập hoặc nhận diện biển số.";
    }
    if (!licensePlateImage) {
      cameraErrors.licensePlateImage = "Vui lòng chụp hoặc tải lên ảnh biển số.";
    }
    if (!vehicleImage) {
      cameraErrors.vehicleImage = "Vui lòng chụp hoặc tải lên ảnh xe/phương tiện.";
    }
    if (!personImage) {
      cameraErrors.personImage = "Vui lòng chụp ảnh người/tài xế.";
    }
    const missingCheckOutPreview = mode === "check-out"
      && Boolean(cardUid.trim() || subscriptionQrPayload)
      && !checkOutPreview;
    if (missingCheckOutPreview) {
      formErrors.cardUid = formErrors.cardUid ?? "Vui lòng chọn lại thẻ để tải phiên gửi xe.";
    }
    if (ocrStatus === "recognizing") {
      formErrors.licensePlate = formErrors.licensePlate ?? "Vui lòng chờ OCR xử lý xong.";
    }
    const missingCheckInPreview = mode === "check-in" && !checkInPreviewReady;

    const missingLabels = [
      formErrors.cardUid ? "thẻ/RFID" : "",
      formErrors.laneId ? "làn xe" : "",
      formErrors.vehicleTypeId ? "loại xe" : "",
      formErrors.licensePlate ? "biển số" : "",
      cameraErrors.licensePlateImage ? "ảnh biển số" : "",
      cameraErrors.vehicleImage ? "ảnh xe/phương tiện" : "",
      cameraErrors.personImage ? "ảnh người/tài xế" : "",
      missingCheckOutPreview ? "phiên gửi xe" : "",
      missingCheckInPreview ? "điều kiện check-in" : "",
    ].filter(Boolean);

    return {
      cameraErrors,
      formErrors,
      hasErrors: missingLabels.length > 0,
      message: missingLabels.length ? `Còn thiếu: ${missingLabels.join(", ")}.` : "",
    };
  }, [
    cardUid,
    checkOutPreview,
    checkInPreviewReady,
    laneId,
    licensePlate,
    licensePlateImage,
    vehicleImage,
    mode,
    ocrStatus,
    personImage,
    isQrCheckIn,
    isQrOperation,
    selectedRequiresVehicleType,
    subscriptionQrPayload,
    vehicleTypeId,
  ]);
  const visibleFormValidationErrors = validationShown ? submitValidation.formErrors : {};
  const visibleCameraValidationErrors = validationShown ? submitValidation.cameraErrors : {};

  useEffect(() => {
    if (!expiredSpaceCode) return;
    clearCardValidation();
    setPendingHardwareScan(null);
    setRfidScanFailure(null);
    setCardUid("");
    setSubscriptionQrPayload("");
    setReservationQrPayload("");
    setSubscriptionQrLicensePlate("");
    setVehicleTypeId("");
    setLicensePlate("");
    setCommittedLicensePlate("");
    setNote("");
    setLicensePlateImage(null);
    setVehicleImage(null);
    setPersonImage(null);
    setParkingSessionResult(null);
    setSubmitError("");
    clearCheckInPreview();
    resetOcrState();
    ocrRequestSeq.current += 1;
    lastAutoCapturedCardRef.current = "";
    setAutoCaptureKey(0);
    setCameraResetKey((current) => current + 1);
    setValidationShown(false);
    toast.show({
      durationMs: 9000,
      message: "Đã hết thời gian giữ ô. Vui lòng quét lại thẻ.",
      tone: "warning",
    });
    clearCheckInSpaceHoldExpiry();
  }, [clearCardValidation, clearCheckInPreview, clearCheckInSpaceHoldExpiry, expiredSpaceCode, toast]);

  const handleParkingRealtimeEvent = useCallback((event: ParkingRealtimeEvent) => {
    if (event.parkingLotId !== parkingLotId) return;
    if (mode !== "check-in" || !checkInPreview || event.zoneId !== checkInPreview.zoneId) return;
    if (![
      "PARKING_AVAILABILITY_CHANGED",
      "PARKING_SPACE_STATUS_CHANGED",
      "PARKING_SPACE_ALLOCATION_CHANGED",
      "PARKING_SPACE_HOLD_CREATED",
      "PARKING_SPACE_HOLD_CANCELLED",
      "PARKING_SPACE_HOLD_EXPIRED",
      "PARKING_SPACE_HOLD_CONSUMED",
    ].includes(event.eventType)) return;

    // The hold endpoint itself is authoritative for this screen. Refreshing preview on
    // CREATED can cancel the hold before its HTTP response reaches the client.
    if (event.eventType === "PARKING_SPACE_HOLD_CREATED") return;

    markCheckInPreviewStale();
    if (realtimeRefreshTimeoutRef.current) {
      window.clearTimeout(realtimeRefreshTimeoutRef.current);
    }
    realtimeRefreshTimeoutRef.current = window.setTimeout(refreshCheckInPreview, 450);
  }, [
    checkInPreview,
    markCheckInPreviewStale,
    mode,
    parkingLotId,
    refreshCheckInPreview,
  ]);

  const handleParkingRealtimeReconnect = useCallback(() => {
    if (mode === "check-in") {
      refreshCheckInPreview();
      return;
    }
    const invoiceId = parkingSessionResult && "invoice" in parkingSessionResult
      ? parkingSessionResult.invoice?.invoiceId
      : undefined;
    if (invoiceId) {
      void fetchParkingCheckOutByInvoice(invoiceId).then(setParkingSessionResult).catch(() => undefined);
      return;
    }
    setCheckOutRefreshVersion((current) => current + 1);
  }, [mode, parkingSessionResult, refreshCheckInPreview]);

  useParkingRealtime({
    enabled: Boolean(parkingLotId),
    cardScansEnabled: hardwareScanEnabled && Boolean(hardwareReaderCode.trim()) && hasAnyPermission(user, [
      "PARKING_SESSION_CHECK_IN_ALL", "PARKING_SESSION_CHECK_OUT_ALL",
    ]),
    onEvent: handleParkingRealtimeEvent,
    onConnectionChange: setHardwareRealtimeStatus,
    onCardScan: (event) => {
      const direction = event.summary?.direction;
      if (direction !== "IN" && direction !== "OUT") return;
      const targetMode = direction === "IN" ? "check-in" : "check-out";
      const cardUid = event.summary?.cardUid;
      const scannedLaneId = event.summary?.laneId;
      if (!hardwareScanEnabled || !hardwareReaderCode || !cardUid || !scannedLaneId || event.parkingLotId !== parkingLotId
        || event.summary?.deviceCode?.trim().toUpperCase() !== hardwareReaderCode.trim().toUpperCase()) return;
      if (!hasAnyPermission(user, [targetMode === "check-in"
        ? "PARKING_SESSION_CHECK_IN_ALL" : "PARKING_SESSION_CHECK_OUT_ALL"])) return;
      if (receivedHardwareScanIds.current.has(event.eventId)) return;
      receivedHardwareScanIds.current.add(event.eventId);
      if (receivedHardwareScanIds.current.size > 200) {
        receivedHardwareScanIds.current.delete(receivedHardwareScanIds.current.values().next().value!);
      }
      clearCardValidation();
      resetCardCapture();
      setSubscriptionQrPayload("");
      setReservationQrPayload("");
      setSubscriptionQrLicensePlate("");
      setRfidScanFailure(null);
      if (event.status === "REJECTED") {
        const message = event.summary?.errorMessage || "Thẻ không đủ điều kiện vào/ra tại bãi xe này.";
        cardInputSourceRef.current = "rfid";
        setCardUid(cardUid);
        setPendingHardwareScan(null);
        setRfidScanFailure({ scope: readerScope, message });
        toast.show({ title: "Không nhận lượt quẹt RFID", message, tone: "error", durationMs: 9000 });
        return;
      }
      setPendingHardwareScan({
        cardUid,
        direction,
        laneId: scannedLaneId,
        parkingLotId: event.parkingLotId,
      });
      setMode(targetMode);
    },
    onReconnect: handleParkingRealtimeReconnect,
    parkingLotId: parkingLotId || null,
  });

  useEffect(() => {
    if (!pendingHardwareScan) return;
    if (!hardwareScanEnabled || pendingHardwareScan.parkingLotId !== parkingLotId) {
      setPendingHardwareScan(null);
      return;
    }
    const targetMode = pendingHardwareScan.direction === "IN" ? "check-in" : "check-out";
    if (mode !== targetMode || isLoadingLanes
      || loadedLanesFor !== `${parkingLotId}:${pendingHardwareScan.direction}`) return;
    if (!lanes.some((lane) => lane.laneId === pendingHardwareScan.laneId)) {
      toast.warning("Làn của đầu đọc RFID không khả dụng trên màn hình này.", "Không nhận lượt quẹt");
      setPendingHardwareScan(null);
      return;
    }
    setLaneId(pendingHardwareScan.laneId);
    handleCardUidChange(pendingHardwareScan.cardUid, true, "rfid");
    setPendingHardwareScan(null);
  }, [checkCard, hardwareScanEnabled, isLoadingLanes, lanes, loadedLanesFor,
    mode, parkingLotId, pendingHardwareScan, toast]);

  useEffect(() => () => {
    if (realtimeRefreshTimeoutRef.current) window.clearTimeout(realtimeRefreshTimeoutRef.current);
  }, []);

  useEffect(() => {
    let active = true;

    async function loadParkingLots() {
      startRead("lots");
      setParkingLotError("");
      try {
        const response = await getParkingLots({ status: "ACTIVE" });
        if (!active) return;
        const nextParkingLots = response.data ?? [];
        setParkingLots(nextParkingLots);
        setParkingLotId((current) => {
          if (nextParkingLots.some((parkingLot) => parkingLot.parkingLotId === current)) return current;
          return nextParkingLots[0]?.parkingLotId ?? "";
        });
      } catch (error) {
        if (!active) return;
        setParkingLots([]);
        setParkingLotId("");
        setParkingLotError(failRead("lots", error, "Không tải được danh sách bãi xe."));
      } finally {
        if (active) finishRead("lots");
      }
    }

    void loadParkingLots();
    return () => {
      active = false;
    };
  }, [failRead, finishRead, readVersions.lots, startRead]);

  useEffect(() => {
    let active = true;
    startRead("topology");
    if (!parkingLotId) {
      finishRead("topology");
      setZones([]);
      setGates([]);
      setParkingLevels([]);
      return undefined;
    }

    setZones([]);
    setGates([]);
    setParkingLevels([]);
    setParkingLotError("");
    void Promise.all([
      getZones({ parkingLotId, status: "ACTIVE" }),
      getLevelsByLot(parkingLotId),
    ]).then(([zoneResponse, levelResponse]) => {
      if (!active) return;
      const nextZones = zoneResponse.data ?? [];
      setZones(nextZones);
      setParkingLevels(levelResponse.data ?? []);
      return Promise.all((canReadGateConfiguration ? nextZones : []).map((zone) => getGates({ zoneId: zone.zoneId, status: "ACTIVE" })))
        .then((gateResults) => {
          if (active) setGates(gateResults.flatMap((result) => result.data ?? []));
        });
    }).catch((error) => {
      if (!active) return;
      setZones([]);
      setGates([]);
      setParkingLevels([]);
      setParkingLotError(failRead("topology", error, "Không tải được cấu trúc bãi xe."));
    }).finally(() => { if (active) finishRead("topology"); });

    return () => {
      active = false;
    };
  }, [canReadGateConfiguration, failRead, finishRead, parkingLotId, readVersions.topology, startRead]);

  useEffect(() => {
    let active = true;

    async function loadCardTypes() {
      startRead("cardTypes");
      try {
        const nextCardTypes = await fetchCardTypes();
        if (active) setCardTypes(nextCardTypes);
      } catch (error) {
        if (active) { setCardTypes([]); failRead("cardTypes", error, "Không tải được loại thẻ."); }
      } finally {
        if (active) finishRead("cardTypes");
      }
      return;
    }

    void loadCardTypes();
    return () => {
      active = false;
    };
  }, [failRead, finishRead, readVersions.cardTypes, startRead]);

  useEffect(() => {
    let active = true;

    async function loadVehicleTypes() {
      startRead("vehicleTypes");
      setVehicleTypeError("");
      try {
        const nextVehicleTypes = await fetchVehicleTypes();
        if (active) setVehicleTypes(nextVehicleTypes);
      } catch (error) {
        if (!active) return;
        setVehicleTypes([]);
        setVehicleTypeError(failRead("vehicleTypes", error, "Không tải được danh sách loại xe."));
      } finally {
        if (active) finishRead("vehicleTypes");
      }
    }

    void loadVehicleTypes();
    return () => {
      active = false;
    };
  }, [failRead, finishRead, readVersions.vehicleTypes, startRead]);

  useEffect(() => {
    let active = true;

    async function loadCameras() {
      startRead("cameras");
      setCameraError("");
      if (!parkingLotId) {
        setCameraDevices([]);
        setCameraId(LOCAL_CAMERA_ID);
        setIsLoadingCameras(false);
        finishRead("cameras");
        return;
      }
      setIsLoadingCameras(true);
      try {
        const response = await getDevices({ deviceType: "CAMERA", parkingLotId });
        const nextCameras = (response.data ?? []).filter((device) => device.status !== "RETIRED");
        if (!active) return;

        setCameraDevices(nextCameras);
        setCameraId((current) => {
          if (nextCameras.some((device) => device.deviceId === current)) return current;
          return nextCameras.find((device) => device.status === "ACTIVE")?.deviceId ?? nextCameras[0]?.deviceId ?? LOCAL_CAMERA_ID;
        });
      } catch (error) {
        if (!active) return;
        setCameraDevices([]);
        setCameraId(LOCAL_CAMERA_ID);
        setCameraError(failRead("cameras", error, "Không tải được danh sách camera."));
      } finally {
        if (active) { setIsLoadingCameras(false); finishRead("cameras"); }
      }
    }

    void loadCameras();
    return () => {
      active = false;
    };
  }, [parkingLotId, failRead, finishRead, readVersions.cameras, startRead]);

  useEffect(() => {
    let active = true;

    async function loadLanes() {
      startRead("lanes");
      setLaneError("");
      setLoadedLanesFor("");
      if (!parkingLotId) {
        setLanes([]);
        setLaneId("");
        setIsLoadingLanes(false);
        finishRead("lanes");
        return;
      }
      setIsLoadingLanes(true);
      setLanes([]);
      setLaneId("");
      try {
        const nextLanes = await fetchParkingLanes(laneDirection, parkingLotId);
        const operationalLanes = nextLanes.filter((lane) => Boolean(lane.gateId));
        if (!active) return;
        setLanes(operationalLanes);
        setLoadedLanesFor(`${parkingLotId}:${laneDirection}`);
        if (nextLanes.length > 0 && operationalLanes.length === 0) {
          setLaneError("Tất cả làn xe đang thiếu cấu hình cổng/khu vực. Vui lòng cấu hình gate cho lane trước khi vận hành.");
        }
        setLaneId((current) => {
          if (operationalLanes.some((lane) => lane.laneId === current)) return current;
          return operationalLanes[0]?.laneId ?? "";
        });
      } catch (error) {
        if (!active) return;
        setLanes([]);
        setLoadedLanesFor(`${parkingLotId}:${laneDirection}`);
        setLaneId("");
        setLaneError(failRead("lanes", error, "Không tải được danh sách làn xe."));
      } finally {
        if (active) { setIsLoadingLanes(false); finishRead("lanes"); }
      }
    }

    void loadLanes();
    return () => {
      active = false;
    };
  }, [laneDirection, parkingLotId, failRead, finishRead, readVersions.lanes, startRead]);

  useEffect(() => {
    let active = true;

    async function loadCards() {
      startRead("cards");
      setCardError("");
      setCardsLoaded(false);
      if (!parkingLotId) {
        setCards([]);
        setIsLoadingCards(false);
        finishRead("cards");
        return;
      }
      setIsLoadingCards(true);
      try {
        const cardGroups = await Promise.all(
          cardStatuses.map((status) => fetchParkingCards(status, parkingLotId)),
        );
        if (!active) return;
        setCards(cardGroups.flat());
        setCardsLoaded(true);
      } catch (error) {
        if (!active) return;
        setCards([]);
        setCardError(failRead("cards", error, "Không tải được danh sách thẻ."));
      } finally {
        if (active) { setIsLoadingCards(false); finishRead("cards"); }
      }
    }

    void loadCards();
    return () => {
      active = false;
    };
  }, [mode, parkingLotId, failRead, finishRead, readVersions.cards, startRead]);

  useEffect(() => {
    setCardUid("");
    setSubscriptionQrPayload("");
    setReservationQrPayload("");
    setSubscriptionQrLicensePlate("");
    setVehicleTypeId("");
    setLicensePlate("");
    setCommittedLicensePlate("");
    setNote("");
    setLicensePlateImage(null);
    setVehicleImage(null);
    setPersonImage(null);
    clearCheckInPreview();
    setCheckOutPreview(null);
    setParkingSessionResult((current) => restoredPendingCheckoutRef.current && current?.parkingSession.parkingLotId === parkingLotId ? current : null);
    setSubmitError("");
    setValidationShown(false);
    lastAutoCapturedCardRef.current = "";
    resetOcrState();
    ocrRequestSeq.current += 1;
    setCameraResetKey((current) => current + 1);
  }, [clearCheckInPreview, parkingLotId]);

  useEffect(() => {
    if (skipInitialModeResetRef.current) {
      skipInitialModeResetRef.current = false;
      return;
    }
    if (restoredPendingCheckoutRef.current && mode === "check-out") return;
    setCardUid("");
    setSubscriptionQrPayload("");
    setReservationQrPayload("");
    setSubscriptionQrLicensePlate("");
    setVehicleTypeId("");
    setLicensePlate("");
    setCommittedLicensePlate("");
    setNote("");
    setLicensePlateImage(null);
    setVehicleImage(null);
    setPersonImage(null);
    clearCheckInPreview();
    setCheckOutPaymentMethod("CASH");
    setCheckOutPreview(null);
    setParkingSessionResult(null);
    restoredPendingCheckoutRef.current = false;
    setSubmitError("");
    setValidationShown(false);
    lastAutoCapturedCardRef.current = "";
    resetOcrState();
    ocrRequestSeq.current += 1;
    setCameraResetKey((current) => current + 1);
  }, [clearCheckInPreview, mode]);

  useEffect(() => {
    if (mode !== "check-in") return;
    if (selectedLocksVehicleType) {
      setVehicleTypeId(selectedRegisteredVehicleTypeId);
      return;
    }
    if (isQrCheckIn || selectedIsRegisteredCard) {
      setVehicleTypeId("");
      return;
    }
    setVehicleTypeId(automaticCheckInVehicleTypeId);
  }, [automaticCheckInVehicleTypeId, isQrCheckIn, mode, selectedIsRegisteredCard, selectedLocksVehicleType, selectedParkingCard?.cardId, selectedRegisteredVehicleTypeId]);

  useEffect(() => {
    startRead("checkout");
    if (mode !== "check-out") {
      finishRead("checkout");
      setCheckOutPreview(null);
      return;
    }

    if (isQrCheckOut) {
      finishRead("checkout");
      return;
    }

    const uid = selectedParkingCard?.uid;
    if (!uid) {
      finishRead("checkout");
      setCheckOutPreview(null);
      setVehicleTypeId("");
      return;
    }

    const selectedUid = uid;
    let active = true;
    setSubmitError("");
    setCheckOutPreview(null);
    if (!restoredPendingCheckoutRef.current) {
      setParkingSessionResult(null);
    }

    async function loadOpenSession() {
      try {
        const session = await fetchOpenParkingSessionByCardUid(selectedUid);
        if (!active) return;
        setCheckOutPreview({
          ...session,
          previewCheckOutTime: formatCurrentCheckOutTime(),
        });
        setVehicleTypeId(session.parkingSession.vehicleTypeId ?? "");
      } catch (error) {
        if (!active) return;
        setVehicleTypeId("");
        setCheckOutPreview(null);
        setSubmitError(failRead("checkout", error, "Không tải được thông tin phiên gửi xe."));
      } finally {
        if (active) finishRead("checkout");
      }
    }

    void loadOpenSession();
    return () => {
      active = false;
    };
  }, [checkOutRefreshVersion, failRead, finishRead, isQrCheckOut, mode, readVersions.checkout, selectedParkingCard?.uid, validatedAttempt, startRead]);

  useEffect(() => {
    let active = true;
    const zoneId = checkOutSession?.zoneId;
    const parkingSpaceId = checkOutSession?.parkingSpaceId;
    if (!zoneId || !parkingSpaceId) {
      setCheckOutZoneSpaces([]);
      return undefined;
    }

    void getZoneSpaces(zoneId).then((response) => {
      if (active) setCheckOutZoneSpaces(response.data ?? []);
    }).catch(() => {
      if (active) setCheckOutZoneSpaces([]);
    });

    return () => {
      active = false;
    };
  }, [checkOutSession?.parkingSpaceId, checkOutSession?.zoneId]);

  useEffect(() => {
    if (
      checkOutPreview?.customerType === "VISITOR" &&
      typeof checkOutPreview.estimatedTotalPrice === "number" &&
      checkOutPreview.estimatedTotalPrice < VNPAY_MINIMUM_AMOUNT
    ) {
      setCheckOutPaymentMethod((current) => current === "VNPAY" ? "SEPAY" : current);
    }
  }, [checkOutPreview?.customerType, checkOutPreview?.estimatedTotalPrice]);

  useEffect(() => {
    if (!activeSepayCheckout) return;
    const { invoiceId, expiresAt } = activeSepayCheckout;
    let active = true;
    let timer: number | undefined;

    async function checkPayment() {
      try {
        const result = await fetchParkingCheckOutByInvoice(invoiceId);
        if (!active) return;
        setReadFailures((current) => { const next = { ...current }; delete next.payment; return next; });
        if (result.invoice?.status === "PAID" && result.barrierAction === "OPEN") {
          resetCompletedCheckOut(result);
          toast.success("Đã xác nhận thanh toán SePay và hoàn tất lượt xe ra.", "Thanh toán thành công");
          return;
        }
      } catch (error) {
        if (!active) return;
        failRead("payment", error, "Chưa xác nhận được thanh toán. Không thanh toán lại trước khi kiểm tra trạng thái hóa đơn.");
        if (!apiFailure(error, "").retryable) return;
      }
      if (Date.now() >= Date.parse(expiresAt)) {
        setSepayCheckout(null);
        setPendingPaymentError("Mã QR SePay đã hết hạn. Hãy kiểm tra khoản chuyển trước khi chọn thanh toán lại.");
        return;
      }
      timer = window.setTimeout(() => void checkPayment(), 3000);
    }

    void checkPayment();
    return () => {
      active = false;
      window.clearTimeout(timer);
    };
  }, [activeSepayCheckout, failRead, readVersions.payment, toast]);

  useEffect(() => {
    if (restoredPendingCheckoutRef.current) return;
    if ((!isQrOperation && (!validatedAttempt || !cardUid.trim())) || !canCaptureCurrentCard) {
      lastAutoCapturedCardRef.current = "";
      return;
    }

    const matchedCard = selectedParkingCard;
    if (!isQrOperation && !matchedCard) return;

    const captureKey = isQrOperation
      ? `${mode}:qr:${subscriptionQrPayload}`
      : `${mode}:${matchedCard?.uid}:${validatedAttempt}`;
    if (!captureKey || lastAutoCapturedCardRef.current === captureKey) return;

    if (isQrOperation && licensePlateImage) {
      lastAutoCapturedCardRef.current = captureKey;
      return;
    }

    lastAutoCapturedCardRef.current = captureKey;
    if (!isQrOperation) {
      setLicensePlateImage(null);
      setLicensePlate("");
      setCommittedLicensePlate("");
    }
    clearCheckInPreview();
    setSubmitError("");
    setOcrResult(null);
    setOcrStatus("recognizing");
    setOcrMessage(isQrOperation
      ? `Đã xác nhận QR, camera đang tự chụp ba ảnh để đối chiếu khi ${mode === "check-in" ? "xe vào" : "xe ra"}...`
      : "Đã chọn thẻ, camera đang tự chụp ảnh biển số, xe và người/tài xế...");
    setAutoCaptureKey((current) => current + 1);
  }, [canCaptureCurrentCard, cardUid, validatedAttempt, clearCheckInPreview, isQrOperation, licensePlateImage, mode, selectedParkingCard, subscriptionQrPayload]);

  function leaveRestoredCheckout() {
    restoredPendingCheckoutRef.current = false;
    setParkingSessionResult(null);
    setPendingPaymentError("");
    setReadFailures((current) => { const next = { ...current }; delete next.payment; return next; });
  }

  function handleOperationLotChange(value: string) {
    if (value === parkingLotId) return;
    leaveRestoredCheckout();
    setParkingLotId(value);
  }

  function handleOperationModeChange(value: ParkingOperationMode) {
    if (value === mode) return;
    leaveRestoredCheckout();
    setMode(value);
  }

  function resetCardCapture() {
    leaveRestoredCheckout();
    setLicensePlate("");
    setCommittedLicensePlate("");
    setLicensePlateImage(null);
    setVehicleImage(null);
    setPersonImage(null);
    setParkingSessionResult(null);
    setCheckOutPreview(null);
    clearCheckInPreview();
    resetOcrState();
    ocrRequestSeq.current += 1;
    lastAutoCapturedCardRef.current = "";
    setAutoCaptureKey(0);
    setCameraResetKey((current) => current + 1);
  }

  function handleCardUidChange(value: string, immediate = false, source: "manual" | "rfid" = "manual") {
    cardInputSourceRef.current = source;
    setRfidScanFailure(null);
    if (subscriptionQrPayload) {
      setSubscriptionQrPayload("");
      setSubscriptionQrLicensePlate("");
    }
    resetCardCapture();
    if (value !== cardUid) {
      setVehicleTypeId("");
    }
    setCardUid(value.trim());
    checkCard(value, immediate);
    setSubmitError("");
  }

  function handleVehicleTypeChange(value: string) {
    setVehicleTypeId(value);
    clearCheckInPreview();
    setSubmitError("");
  }

  function handleSetDefaultCheckInVehicleType(nextVehicleTypeId: string) {
    if (
      !parkingLotId
      || !laneId
      || !nextVehicleTypeId
      || checkInVehicleTypeDisabled
      || nextVehicleTypeId === validLaneDefaultVehicleTypeId
    ) return;

    if (laneVehicleTypeIds && !laneVehicleTypeIds.includes(nextVehicleTypeId)) {
      toast.warning("Loại xe này không được nhận ở khu của làn đang chọn.", "Không thể đặt mặc định");
      return;
    }

    const selectedVehicleTypeName = vehicleTypes.find(
      (vehicleType) => vehicleType.vehicleTypeId === nextVehicleTypeId,
    )?.name?.trim() || "Loại xe đã chọn";
    const nextDefaults = { ...defaultCheckInVehicleTypesByLane, [`${parkingLotId}:${laneId}`]: nextVehicleTypeId };
    if (!writeDefaultCheckInVehicleTypesByLane(nextDefaults)) {
      toast.error(
        "Trình duyệt không cho phép lưu lựa chọn mặc định. Vui lòng kiểm tra quyền lưu trữ của trình duyệt.",
        "Không thể lưu loại xe mặc định",
      );
      return;
    }

    setDefaultCheckInVehicleTypesByLane(nextDefaults);
    handleVehicleTypeChange(nextVehicleTypeId);
    const laneName = lanes.find((lane) => lane.laneId === laneId)?.code || "đang chọn";
    toast.success(
      `${selectedVehicleTypeName} sẽ được chọn sẵn cho làn ${laneName} trên thiết bị này.`,
      "Đã đặt loại xe mặc định",
    );
  }

  function handleLaneChange(value: string) {
    setLaneId(value);
    clearCheckInPreview();
    setSubmitError("");
  }

  function handleLicensePlateChange(value: string) {
    setLicensePlate(value);
    clearCheckInPreview();
    const editedMatchesSuggestion = false;

    if (editedMatchesSuggestion) {
      if (ocrStatus === "success" || ocrStatus === "review") {
        setOcrStatus("review");
        setOcrMessage("Biển số OCR đang chờ nhân viên kiểm tra.");
      }
      return;
    }

    if (ocrStatus === "success" || ocrStatus === "review") {
      setOcrStatus("review");
      setOcrMessage("Biển số đã được chỉnh sửa thủ công.");
    }
  }

  function handleLicensePlateCommit() {
    const normalizedPlate = licensePlate.trim();
    setCommittedLicensePlate(normalizedPlate);
    if (normalizedPlate !== licensePlate) setLicensePlate(normalizedPlate);
  }

  function handleApplyOcrCandidate(candidate: LicensePlateOcrCandidate) {
    const plate = candidate.formattedLicensePlate || candidate.normalizedLicensePlate || candidate.licensePlate;
    if (!plate) return;
    setLicensePlate(plate);
    setCommittedLicensePlate(plate.trim());
    clearCheckInPreview();
    setOcrStatus("review");
    setOcrMessage("Đã chọn biển số dự đoán, có thể sửa trực tiếp nếu chưa đúng.");
  }

  const handleAutoCaptureFailed = useCallback((missingScenes: Array<"lane" | "vehicle" | "driver">) => {
    if (missingScenes.includes("lane")) {
      setOcrStatus("error");
      setOcrMessage("Không chụp được ảnh biển số. Vui lòng bấm Chụp ảnh hoặc Tải ảnh lên.");
    }
    const otherMissing = missingScenes.filter((scene) => scene !== "lane")
      .map((scene) => scene === "vehicle" ? "ảnh xe" : "ảnh người/tài xế");
    if (otherMissing.length) {
      setSubmitError(`Không tự chụp được ${otherMissing.join(" và ")}. Vui lòng chụp lại trước khi xác nhận.`);
    }
  }, []);

  const handleRequireCapturePrerequisites = useCallback(() => {
    setSubmitError(
      isQrOperation
        ? "Vui lòng kiểm tra lại QR vé trước khi chụp hoặc tải ảnh."
        : cardValidationError || (isValidatingCard
          ? "Đang kiểm tra thẻ. Vui lòng chờ kết quả."
          : !selectedParkingCard
            ? "Vui lòng nhập UUID thẻ hợp lệ để kiểm tra trước khi chụp hoặc tải ảnh."
            : registeredCardAvailabilityError || "Vui lòng kiểm tra lại điều kiện thẻ trước khi chụp hoặc tải ảnh."),
    );
  }, [isQrOperation, registeredCardAvailabilityError, selectedParkingCard, cardValidationError, isValidatingCard]);

  async function handleConfirmSubscriptionQr(
    verification: SubscriptionQrVerification,
    qrPayload: string,
  ) {
    if (verification.status !== "VALID" || !verification.licensePlate) {
      setSubmitError(`QR chưa đủ thông tin hợp lệ để thực hiện ${mode === "check-in" ? "check-in" : "check-out"}.`);
      return;
    }
    let qrCheckOutPreview: ParkingSessionCheckOutPreviewResponse | null = null;
    if (mode === "check-out") {
      qrCheckOutPreview = await fetchOpenParkingSessionBySubscriptionQr(qrPayload, parkingLotId);
      if (qrCheckOutPreview.customerType !== "SUBSCRIPTION") {
        throw new Error("QR không thuộc phiên gửi xe của vé đăng ký.");
      }
    }
    cardInputSourceRef.current = "manual";
    setRfidScanFailure(null);
    clearCardValidation();
    setSubscriptionQrPayload(qrPayload);
    setSubscriptionQrLicensePlate(verification.licensePlate);
    setCardUid("");
    setVehicleTypeId("");
    setParkingSessionResult(null);
    clearCheckInPreview();
    if (qrCheckOutPreview) {
      setCheckOutPreview({
        ...qrCheckOutPreview,
        previewCheckOutTime: formatCurrentCheckOutTime(),
      });
      setVehicleTypeId(qrCheckOutPreview.parkingSession.vehicleTypeId ?? "");
    }
    if (!licensePlate.trim()) {
      const verifiedLicensePlate = verification.licensePlate.trim();
      setLicensePlate(verifiedLicensePlate);
      setCommittedLicensePlate(verifiedLicensePlate);
    }
    setSubmitError("");
    setValidationShown(false);
    setQrScannerOpen(false);
    if (!licensePlateImage) {
      setOcrMessage(`Đã đọc QR vé. Hãy chụp ảnh để đối chiếu biển số trước khi xác nhận ${mode === "check-in" ? "xe vào" : "xe ra"}.`);
    }
    lastAutoCapturedCardRef.current = "";
  }

  function handleConfirmReservationQr(qrPayload: string) {
    setSubscriptionQrPayload("");
    setSubscriptionQrLicensePlate("");
    setReservationQrPayload(qrPayload);
    setParkingSessionResult(null);
    clearCheckInPreview();
    setSubmitError("");
    setQrScannerOpen(false);
    setOcrMessage("Đã đọc QR đặt chỗ. Hãy chọn thẻ vãng lai và đối chiếu biển số thực tế trước khi xác nhận xe vào.");
  }

  function resetOcrState() {
    setOcrStatus("idle");
    setOcrMessage("");
    setOcrResult(null);
  }

  function resetCompletedCheckOut(result: ParkingSessionCheckOutResponse) {
    const completedCardId = result.parkingSession.cardId;
    if (completedCardId) {
      setCards((currentCards) => currentCards.filter((card) => card.cardId !== completedCardId));
    }
    setCardUid("");
    setSubscriptionQrPayload("");
    setReservationQrPayload("");
    setSubscriptionQrLicensePlate("");
    setVehicleTypeId("");
    setLicensePlate("");
    setCommittedLicensePlate("");
    setNote("");
    setLicensePlateImage(null);
    setVehicleImage(null);
    setPersonImage(null);
    setCheckOutPreview(null);
    setParkingSessionResult(null);
    setSepayCheckout(null);
    setPendingPaymentError("");
    setValidationShown(false);
    resetOcrState();
    ocrRequestSeq.current += 1;
    lastAutoCapturedCardRef.current = "";
    setCameraResetKey((current) => current + 1);
  }
  function formatConfidence(value?: number | null) {
    if (typeof value !== "number" || !Number.isFinite(value)) return "";
    return `${Math.round(value * 100)}%`;
  }

  function handleLicensePlateImageChange(file: File | null) {
    setLicensePlateImage(file);
    setSubmitError("");
    setLicensePlate("");
    setCommittedLicensePlate("");
    clearCheckInPreview();

    if (!file) {
      resetOcrState();
      return;
    }

    void recognizeLicensePlateFromImage(file);
  }

  async function recognizeLicensePlateFromImage(file: File) {
    const requestId = ocrRequestSeq.current + 1;
    ocrRequestSeq.current = requestId;
    setOcrStatus("recognizing");
    setOcrMessage("Đang nhận diện biển số...");
    setOcrResult(null);

    try {
      const response = await recognizeLicensePlate(file, { direction: laneDirection, laneId });
      if (ocrRequestSeq.current !== requestId) return;

      const result = response.data;
      const detectedPlate = result.formattedLicensePlate || result.normalizedLicensePlate || result.licensePlate;
      setOcrResult(result);

      if (detectedPlate) {
        setLicensePlate(detectedPlate);
        setCommittedLicensePlate(detectedPlate.trim());
      }
      if (!detectedPlate) {
        setOcrStatus("review");
        setOcrMessage("Chưa nhận diện được biển số, vui lòng nhập thủ công.");
        return;
      }

      setOcrStatus(result.needsReview ? "review" : "success");
      setOcrMessage(
        result.needsReview
          ? `Cần kiểm tra lại biển số (${formatConfidence(result.confidence)}).`
          : `Đã nhận diện biển số (${formatConfidence(result.confidence)}).`,
      );
    } catch (error) {
      if (ocrRequestSeq.current !== requestId) return;
      setOcrStatus("error");
      setOcrResult(null);
      setOcrMessage(error instanceof Error ? error.message : "Không nhận diện được biển số, vui lòng nhập thủ công.");
    }
  }

  function retryOperationRead(key: OperationReadKey) {
    if (operationInFlightRef.current || isCompletingPendingPayment) return;
    const verificationInvoiceId = key === "payment" && !activeSepayCheckout
      ? readPendingVnpayCheckOut()?.invoiceId ?? (parkingSessionResult && "invoice" in parkingSessionResult ? parkingSessionResult.invoice?.invoiceId : null)
      : null;
    if (!verificationInvoiceId) { retryRead(key); return; }
    startRead("payment");
    setPendingPaymentError("");
    void fetchParkingCheckOutByInvoice(verificationInvoiceId).then((result) => {
      setParkingSessionResult(result);
      if (result.invoice?.status === "PAID" && result.barrierAction === "OPEN") clearPendingVnpayCheckOut();
    }).catch((error: unknown) => {
      setPendingPaymentError(failRead("payment", error, "Chưa xác nhận được thanh toán. Không thu tiền lại trước khi đối chiếu hóa đơn."));
    }).finally(() => finishRead("payment"));
  }

  async function handleCompletePendingCashPayment() {
    if (!canRunCurrentOperation || !operationScopeReady || isCompletingPendingPayment || readFailures.payment || readLoading.payment) return;
    const result = parkingSessionResult;
    if (!result || !("invoice" in result)) return;
    const invoice = result.invoice;
    const amount = invoice?.finalAmount;
    if (!invoice || typeof amount !== "number" || !Number.isFinite(amount)) return;

    setPendingPaymentError("");
    setIsCompletingPendingPayment(true);
    let cashRecorded = false;
    try {
      await recordParkingCashPayment(invoice.invoiceId, amount);
      cashRecorded = true;
      const completedResult = await fetchParkingCheckOutByInvoice(invoice.invoiceId);
      setParkingSessionResult(completedResult);
      if (completedResult.invoice?.status !== "PAID" || completedResult.barrierAction !== "OPEN") {
        const message = "Đã gửi xác nhận tiền mặt nhưng chưa xác nhận lượt xe ra hoàn tất. Kiểm tra hóa đơn trước khi thu tiền lại.";
        setPendingPaymentError(failRead("payment", new Error(message), message));
        toast.warning(message, "Cần đối chiếu thanh toán");
        return;
      }
      clearPendingVnpayCheckOut();
      toast.success("Đã chuyển sang và xác nhận thanh toán tiền mặt.", "Thanh toán thành công");
    } catch (error) {
      const uncertain = cashRecorded || isUncertainApiResult(error);
      const fallback = "Chưa xác nhận được thanh toán tiền mặt. Hãy kiểm tra hóa đơn trước khi thu tiền lại.";
      const message = uncertain ? failRead("payment", error, fallback) : apiFailure(error, fallback).description;
      setPendingPaymentError(message);
      if (uncertain) toast.warning(message, "Cần đối chiếu thanh toán");
      else toast.error(message, "Chưa thể xác nhận tiền mặt");
    } finally {
      setIsCompletingPendingPayment(false);
    }
  }

  async function handleRetryPendingVnpayPayment() {
    if (!canRunCurrentOperation || !operationScopeReady || isCompletingPendingPayment || readFailures.payment || readLoading.payment) return;
    const result = parkingSessionResult;
    if (!result || !("invoice" in result)) return;
    const invoice = result.invoice;
    const amount = invoice?.finalAmount;
    if (!invoice || typeof amount !== "number" || !Number.isFinite(amount)) return;
    if (amount < VNPAY_MINIMUM_AMOUNT) {
      setPendingPaymentError("VNPAY Sandbox chỉ áp dụng cho hóa đơn từ 10.000 đồng.");
      return;
    }

    setPendingPaymentError("");
    setIsCompletingPendingPayment(true);
    try {
      const paymentResponse = await createParkingVnpayPayment(invoice.invoiceId);
      storePendingVnpayCheckOut(result);
      window.location.assign(paymentResponse.data.paymentUrl);
    } catch (error) {
      const uncertain = isUncertainApiResult(error);
      const fallback = "Chưa xác nhận được yêu cầu VNPAY. Hãy kiểm tra hóa đơn trước khi tạo giao dịch khác.";
      const message = uncertain ? failRead("payment", error, fallback) : apiFailure(error, fallback).description;
      setPendingPaymentError(message);
      if (uncertain) toast.warning(message, "Cần đối chiếu thanh toán");
      else toast.error(message, "Chưa thể thanh toán VNPAY");
      setIsCompletingPendingPayment(false);
    }
  }

  async function handlePendingSepayPayment() {
    if (!canRunCurrentOperation || !operationScopeReady || isCompletingPendingPayment || readFailures.payment || readLoading.payment) return;
    if (!activeCheckoutInvoiceId || activeSepayCheckout) return;
    setPendingPaymentError("");
    setIsCompletingPendingPayment(true);
    try {
      const response = await createParkingSepayPayment(activeCheckoutInvoiceId);
      setSepayCheckout(response.data);
    } catch (error) {
      const uncertain = isUncertainApiResult(error);
      const fallback = "Chưa xác nhận được yêu cầu SePay. Hãy kiểm tra hóa đơn trước khi tạo giao dịch khác.";
      const message = uncertain ? failRead("payment", error, fallback) : apiFailure(error, fallback).description;
      setPendingPaymentError(message);
      if (uncertain) toast.warning(message, "Cần đối chiếu thanh toán");
      else toast.error(message, "Chưa thể thanh toán SePay");
    } finally {
      setIsCompletingPendingPayment(false);
    }
  }

  async function handleSubmit() {
    if (operationInFlightRef.current || isCompletingPendingPayment || !operationScopeReady || readFailures.payment || readLoading.payment || !canRunCurrentOperation) return;
    setSubmitError("");
    setValidationShown(true);

    if (submitValidation.hasErrors) {
      toast.show({
        durationMs: 9000,
        message: submitValidation.message,
        title: mode === "check-in" ? "Thiếu thông tin xe vào" : "Thiếu thông tin xe ra",
        tone: "error",
      });
      return;
    }

    if (!parkingLotId) {
      setSubmitError("Vui lòng chọn bãi xe đang hoạt động trước khi vận hành.");
      return;
    }

    if (!laneId) {
      setSubmitError("Vui lòng chọn làn xe active từ backend.");
      return;
    }

    if ((!isQrOperation && !cardUid.trim()) || !licensePlate.trim()) {
      setSubmitError("Vui lòng chọn thẻ hoặc QR vé và nhập biển số.");
      return;
    }

    const matchedCard = selectedParkingCard;
    if (!isQrOperation && (!matchedCard || isValidatingCard)) {
      setSubmitError(cardValidationError || "Vui lòng chờ kiểm tra thẻ hợp lệ trước khi xác nhận.");
      return;
    }

    const matchedCardTypeCode = getParkingCardTypeCode(matchedCard);
    const matchedCardIsVisitor =
      mode === "check-in" &&
      Boolean(matchedCard) &&
      (matchedCardTypeCode
        ? matchedCardTypeCode === CARD_TYPE_VISITOR
        : matchedCard?.status === "AVAILABLE");
    const matchedCardIsRegistered =
      mode === "check-in" &&
      Boolean(matchedCard) &&
      (matchedCardTypeCode
        ? matchedCardTypeCode === CARD_TYPE_REGISTERED
        : matchedCard?.status === "ASSIGNED");
    const matchedCardRequiresVehicleType = matchedCardIsVisitor;
    const matchedRegisteredCardError = matchedCardIsRegistered
      ? getRegisteredCardAvailabilityError(matchedCard)
      : "";
    if (!isQrOperation && matchedRegisteredCardError) {
      setSubmitError(matchedRegisteredCardError);
      return;
    }
    if (!isQrOperation && matchedCardRequiresVehicleType && !vehicleTypeId) {
      setSubmitError("Vui lòng chọn loại xe cho thẻ vãng lai.");
      return;
    }

    if (!licensePlateImage || !vehicleImage || !personImage) {
      setSubmitError("Vui lòng chụp hoặc tải lên đủ ảnh biển số, ảnh xe/phương tiện và ảnh người/tài xế.");
      return;
    }

    if (mode === "check-out" && !checkOutPreview) {
      setSubmitError("Chưa tải được thông tin phiên gửi xe. Vui lòng chọn lại thẻ trước khi ghi nhận xe ra.");
      return;
    }

    if (mode === "check-in" && !checkInPreviewReady) {
      setSubmitError(
        previewError
          || (previewStale
            ? "Availability vừa thay đổi. Vui lòng chờ hệ thống kiểm tra lại."
            : "Chưa xác nhận được điều kiện check-in."),
      );
      return;
    }

    operationInFlightRef.current = true;
    setIsSubmitting(true);
    try {
      const commonRequest = {
        laneId,
        licensePlate: licensePlate.trim(),
        note: note.trim() || undefined,
      };

      if (mode === "check-in") {
        const response = await checkInParkingSession(
          {
            ...commonRequest,
            cardUid: isQrCheckIn ? undefined : matchedCard?.uid ?? cardUid.trim(),
            spaceHoldId: requiresCheckInSpaceHold ? checkInSpaceHold?.holdId : undefined,
            subscriptionQrPayload: isQrCheckIn ? subscriptionQrPayload : undefined,
            reservationQrPayload: reservationQrPayload.trim() || undefined,
            vehicleTypeId: !isQrCheckIn && matchedCardRequiresVehicleType ? vehicleTypeId : undefined,
            plateFormatConfirmed: ocrStatus === "review",
          },
          licensePlateImage,
          vehicleImage,
          personImage,
        );
        markCheckInSpaceHoldConsumed();
        const checkedInPlate = response.data.parkingSession?.licensePlateInDisplay
          ?? response.data.parkingSession?.licensePlateIn
          ?? licensePlate.trim();
        const successMessage = response.data.parkingSpaceCode
          ? `Xe ${checkedInPlate} đã được gán vào ô ${response.data.parkingSpaceCode}.`
          : response.message || `Đã ghi nhận xe ${checkedInPlate} vào thành công.`;
        toast.success(
          successMessage,
          "Check-in thành công",
        );
      } else {
        const request = {
          ...commonRequest,
          cardUid: isQrCheckOut ? undefined : matchedCard?.uid ?? cardUid.trim(),
          subscriptionQrPayload: isQrCheckOut ? subscriptionQrPayload : undefined,
        };
        const response =
          checkOutPreview?.customerType === "VISITOR"
            ? await prepareVisitorParkingCheckOut(request, licensePlateImage, vehicleImage, personImage)
            : await checkOutParkingSession(request, licensePlateImage, vehicleImage, personImage);
        const checkOutResult = response.data;
        setParkingSessionResult(checkOutResult);

        if (checkOutResult.customerType === "VISITOR" && checkOutResult.barrierAction !== "OPEN") {
          const invoice = checkOutResult.invoice;
          const amount = invoice?.finalAmount;
          if (!invoice || typeof amount !== "number" || !Number.isFinite(amount)) {
            throw new Error("Máy chủ không trả về hóa đơn hợp lệ để tiếp tục thanh toán khi xe ra.");
          }

          if (checkOutPaymentMethod === "CASH") {
            await recordParkingCashPayment(invoice.invoiceId, amount, note);
            const completedResult = await fetchParkingCheckOutByInvoice(invoice.invoiceId);
            setParkingSessionResult(completedResult);
            toast.success(
              "Đã ghi nhận xe ra và thanh toán tiền mặt thành công.",
              "Thanh toán thành công",
            );
          } else if (checkOutPaymentMethod === "SEPAY") {
            const paymentResponse = await createParkingSepayPayment(invoice.invoiceId);
            setPendingPaymentError("");
            setSepayCheckout(paymentResponse.data);
            toast.success(
              "Mã QR SePay đã sẵn sàng. Phiên gửi xe vẫn đang mở và sẽ chỉ hoàn tất sau khi SePay xác nhận thanh toán.",
              "Đang chờ thanh toán",
            );
            return;
          } else {
            if (amount < VNPAY_MINIMUM_AMOUNT) {
              throw new Error("VNPay yêu cầu hóa đơn từ 10.000 đồng. Vui lòng chọn SePay hoặc tiền mặt.");
            }
            const paymentResponse = await createParkingVnpayPayment(invoice.invoiceId);
            if (!paymentResponse.data.paymentUrl) {
              throw new Error("Máy chủ không trả về đường dẫn thanh toán VNPAY.");
            }
            storePendingVnpayCheckOut(checkOutResult);
            toast.success("Đang chuyển đến cổng thanh toán VNPAY.", "Đã tạo giao dịch");
            window.location.assign(paymentResponse.data.paymentUrl);
          }
        } else {
          toast.success(
            response.message || "Đã ghi nhận xe ra thành công. Không cần thanh toán thêm.",
            "Ghi nhận xe ra thành công",
          );
        }
      }

      setCards((currentCards) => currentCards.filter((card) => card.cardId !== matchedCard?.cardId));
      setCardUid("");
      setSubscriptionQrPayload("");
      setReservationQrPayload("");
      setSubscriptionQrLicensePlate("");
      setVehicleTypeId("");
      setLicensePlate("");
      setCommittedLicensePlate("");
      setNote("");
      setLicensePlateImage(null);
      setVehicleImage(null);
      setPersonImage(null);
      setCheckOutPreview(null);
      clearCheckInPreview();
      setValidationShown(false);
      resetOcrState();
      ocrRequestSeq.current += 1;
      lastAutoCapturedCardRef.current = "";
      setCameraResetKey((current) => current + 1);
    } catch (error) {
      const message = isUncertainApiResult(error)
        ? "Chưa xác nhận được kết quả thao tác. Hãy kiểm tra phiên gửi xe và hóa đơn trước khi ghi nhận hoặc thu tiền lại."
        : apiFailure(error, mode === "check-in" ? "Chưa ghi nhận được xe vào." : "Chưa ghi nhận được xe ra hoặc thanh toán.").description;
      setSubmitError(message);
      if (mode === "check-in" && isApiError(error) && error.status === 409) {
        markCheckInPreviewStale();
        refreshCheckInPreview();
      }
    } finally {
      operationInFlightRef.current = false;
      setIsSubmitting(false);
    }
  }

  const cardChip: ParkingOperationValidationChip = isQrOperation
    ? { icon: "fas fa-qrcode", label: "QR hợp lệ", state: "valid" }
    : !cardUid.trim()
      ? { icon: "fas fa-shield-alt", label: "Chưa nhận thẻ", state: "idle" }
      : isValidatingCard
        ? { icon: "fas fa-shield-alt", label: "Đang kiểm tra thẻ", state: "loading" }
        : !isCompleteCardUuid(cardUid) && !cardValidationError
          ? { icon: "fas fa-shield-alt", label: "Chưa nhập đủ UUID", state: "idle" }
        : selectedParkingCard
          ? { icon: "fas fa-shield-alt", label: "Thẻ hợp lệ", state: "valid" }
          : { icon: "fas fa-shield-alt", label: "Thẻ không hợp lệ", state: "invalid" };
  const selectedLane = lanes.find((lane) => lane.laneId === laneId);
  const laneChip: ParkingOperationValidationChip = !laneId
    ? { icon: mode === "check-in" ? "fas fa-arrow-down" : "fas fa-arrow-up", label: "Chưa chọn làn", state: "idle" }
    : selectedLane?.direction === laneDirection
      ? {
          icon: mode === "check-in" ? "fas fa-arrow-down" : "fas fa-arrow-up",
          label: mode === "check-in" ? "Làn vào hợp lệ" : "Làn ra hợp lệ",
          state: "valid",
        }
      : { icon: "fas fa-road", label: "Làn không phù hợp", state: "invalid" };
  let availabilityChip: ParkingOperationValidationChip;
  if (mode === "check-out") {
    availabilityChip = checkOutPreview
      ? { icon: "fas fa-parking", label: "Đủ điều kiện", state: "valid" }
      : { icon: "fas fa-parking", label: readLoading.checkout ? "Đang kiểm tra phiên gửi" : readFailures.checkout ? "Chưa tải được phiên gửi" : "Chưa kiểm tra", state: readLoading.checkout ? "loading" : readFailures.checkout ? "invalid" : "idle" };
  } else if (isLoadingCheckInPreview || isLoadingCheckInSpaceHold) {
    availabilityChip = { icon: "fas fa-parking", label: "Đang kiểm tra", state: "loading" };
  } else if (previewStale) {
    availabilityChip = { icon: "fas fa-parking", label: "Preview cần cập nhật", state: "stale" };
  } else if (previewError || checkInSpaceHoldError) {
    const availabilityError = previewError || checkInSpaceHoldError;
    const noAvailability = /hết chỗ|không còn ô|không còn sức chứa/i.test(availabilityError);
    availabilityChip = {
      icon: "fas fa-parking",
      label: selectedIsRegisteredCard
        ? "Ô được cấp không khả dụng"
        : noAvailability
          ? "Hết chỗ"
          : "Không hợp lệ",
      state: "invalid",
    };
  } else if (!checkInPreview) {
    availabilityChip = { icon: "fas fa-parking", label: "Chưa kiểm tra", state: "idle" };
  } else if (checkInPreview.trackingMode === "CAPACITY") {
    availabilityChip = checkInAdmissible
      ? { icon: "fas fa-parking", label: "Còn chỗ", state: "valid" }
      : { icon: "fas fa-parking", label: "Hết chỗ", state: "invalid" };
  } else if (checkInPreview.customerType === "SUBSCRIPTION") {
    availabilityChip = assignedSubscriptionSpace
      ? { icon: "fas fa-parking", label: `Ô cố định ${assignedSubscriptionSpace.code}`, state: "valid" }
      : { icon: "fas fa-parking", label: "Chưa xác nhận ô được cấp", state: "invalid" };
  } else {
    availabilityChip = checkInSpaceHold
      ? { icon: "fas fa-parking", label: `Ô ${checkInSpaceHold.parkingSpaceCode} đang giữ`, state: "valid" }
      : { icon: "fas fa-parking", label: "Đang tự động gán ô", state: "loading" };
  }
  const validationChips = [cardChip, laneChip, availabilityChip];
  const checkInSubmitLabel = isLoadingCheckInPreview || isLoadingCheckInSpaceHold
    ? "Đang kiểm tra điều kiện..."
    : previewStale
      ? "Đang cập nhật availability..."
      : requiresCheckInSpaceHold && !checkInSpaceHold
        ? "Đang tự động gán ô đỗ..."
        : undefined;
  const checkInZoneLabel = checkInZone
    ? [checkInZone.code, checkInZone.name].filter(Boolean).join(" — ")
    : checkInPreview?.zoneId;
  const checkInLevelLabel = checkInLevel
    ? [checkInLevel.code, checkInLevel.name].filter(Boolean).join(" — ")
    : undefined;
  const checkOutZoneLabel = checkOutZone
    ? [checkOutZone.code, checkOutZone.name].filter(Boolean).join(" — ")
    : checkOutSession?.zoneId;
  return (
    <main className="tw-min-h-[100dvh] tw-bg-vm-canvas tw-px-4 tw-pb-4 tw-pt-4 lg:tw-px-5">
      <section className="tw-mx-auto tw-grid tw-min-h-[calc(100dvh-32px)] tw-w-full tw-grid-rows-[auto_minmax(0,1fr)] tw-gap-3">
        <header className="tw-grid tw-gap-2">
          <div className="tw-grid tw-grid-cols-[minmax(260px,390px)_minmax(0,1fr)] tw-items-center tw-gap-3 max-[860px]:tw-grid-cols-1">
            <div className="tw-flex tw-min-w-0 tw-flex-wrap tw-items-center tw-gap-x-[1.05rem] tw-gap-y-2">
              <h1 className="tw-m-0 tw-text-[1.36rem] tw-font-black tw-leading-tight tw-text-slate-950">Vận hành vào / ra bãi</h1>
              <UserGuideHelpButton
                aria-label={`Mở hướng dẫn ${mode === "check-in" ? "xe vào" : "xe ra"}`}
                className="tw-inline-flex tw-min-h-0 tw-items-center tw-gap-2 tw-border-0 tw-bg-transparent tw-p-0 tw-text-[0.93rem] tw-font-bold tw-leading-[1.1] tw-text-vm-primary hover:tw-text-vm-primary-hover disabled:tw-cursor-not-allowed disabled:tw-opacity-50"
                enabled={canRunCurrentOperation}
                guideCode={activeGuideCode}
              />
            </div>
            <div className="tw-ml-auto tw-grid tw-w-full tw-min-w-0 tw-max-w-[859px] tw-grid-cols-[372fr_227fr_240fr] tw-gap-2.5 max-[860px]:tw-grid-cols-1">
              <div {...userGuideAnchorProps("PARKING_OPERATION.LOT")}><FilterSelect className="tw-w-full" ariaLabel="Chọn bãi xe vận hành" icon="fas fa-parking" label="Bãi xe" options={parkingLotOptions} value={parkingLotId} onChange={handleOperationLotChange} /></div>
              <div {...userGuideAnchorProps("PARKING_OPERATION.LANE")}><FilterSelect className="tw-w-full" ariaLabel="Chọn làn xe" label="Làn xe" options={laneOptions} value={laneId} onChange={handleLaneChange} /></div>
              <div {...userGuideAnchorProps("PARKING_OPERATION.CAMERA")}>
                <FilterSelect
                  className="tw-w-full"
                  ariaLabel="Chọn camera"
                  icon="fas fa-video"
                  label="Camera"
                  options={cameraOptions}
                  portalViewportPadding={24}
                  selectedOptionAdornment={cameraId ? (
                    <span className="tw-flex-none tw-whitespace-nowrap tw-text-[0.76rem] tw-font-extrabold tw-text-emerald-600">
                      Sẵn sàng
                    </span>
                  ) : null}
                  value={cameraId}
                  onChange={setCameraId}
                />
              </div>
            </div>
          </div>
          <div className="tw-grid tw-grid-cols-[minmax(260px,390px)_minmax(0,1fr)] tw-items-start tw-gap-3 max-[860px]:tw-grid-cols-1">
            <div className="tw-max-w-[390px]" {...userGuideAnchorProps("PARKING_OPERATION.MODE")}>
              <OperationModeTabs mode={mode} onChange={handleOperationModeChange} />
            </div>
            <div className="tw-ml-auto tw-grid tw-w-full tw-min-w-0 tw-max-w-[859px] tw-grid-cols-[372fr_227fr_240fr] tw-items-end tw-gap-2.5 max-[860px]:tw-grid-cols-1">
              <div className="tw-col-span-2 tw-flex tw-min-h-10 tw-min-w-0 tw-flex-wrap tw-items-center tw-justify-end tw-gap-x-3 tw-gap-y-1 max-[860px]:tw-col-span-1 max-[860px]:tw-justify-start">
                <div className="tw-w-52 tw-min-w-0 tw-max-w-full tw-shrink-0">
                <SelectMenu
                  ariaLabel="Mã đầu đọc RFID"
                  disabled={!hardwareScanEnabled || isLoadingReaders || readers.length === 0 || !canUseRfid}
                  options={hardwareReaderOptions}
                  portal
                  portalFitContent
                  truncateTriggerLabel
                  triggerClassName="!tw-min-h-10 !tw-py-0 tw-text-sm"
                  value={hardwareReaderCode}
                  onChange={selectReader}
                />
                </div>
                <label className="tw-mb-0 tw-flex tw-min-h-10 tw-cursor-pointer tw-items-center tw-gap-2 tw-whitespace-nowrap tw-text-sm tw-font-semibold tw-text-slate-700">
                  <input type="checkbox" checked={hardwareScanEnabled} disabled={!parkingLotId || !canUseRfid}
                    onChange={(event) => setHardwareScanEnabled(event.target.checked)} />
                  Nhận quẹt RFID
                </label>
                {hardwareScanEnabled ? (
                  <span role="status" className={cn(
                    "tw-whitespace-nowrap tw-text-xs tw-font-bold",
                    hardwareReaderCode && hardwareRealtimeStatus === "connected" ? "tw-text-emerald-700" : "tw-text-amber-700",
                  )}>
                    {isLoadingReaders ? "RFID: đang tải đầu đọc..."
                      : readerLoadError ? "RFID: lỗi tải đầu đọc"
                      : readers.length === 0 ? "RFID: chưa có đầu đọc hoạt động"
                      : !hardwareReaderCode ? "RFID: chọn đầu đọc để nhận thẻ"
                      : hardwareRealtimeStatus === "connected" ? "RFID: đã kết nối"
                      : hardwareRealtimeStatus === "connecting" ? "RFID: đang kết nối..." : "RFID: mất kết nối"}
                  </span>
                ) : null}
              </div>
              {mode === "check-in" ? (
                <div className="tw-col-start-3 max-[860px]:tw-col-start-auto" {...userGuideAnchorProps("PARKING_OPERATION.VEHICLE_TYPE")}>
                  <CheckInVehicleTypeSelect
                    defaultValue={validLaneDefaultVehicleTypeId}
                    disabled={checkInVehicleTypeDisabled}
                    error={visibleFormValidationErrors.vehicleTypeId}
                    options={formVehicleTypeOptions}
                    value={vehicleTypeId}
                    onChange={handleVehicleTypeChange}
                    onSetDefault={handleSetDefaultCheckInVehicleType}
                  />
                </div>
              ) : null}
            </div>
          </div>
        </header>

        {isLoadingOperationData ? <DataState kind="loading" title="Đang tải dữ liệu vận hành" description="Vui lòng chờ kiểm tra bãi xe, làn và thông tin phiên gửi xe." className="tw-mb-3" /> : null}
        {readLoading.payment ? <DataState kind="loading" title="Đang kiểm tra trạng thái thanh toán" description="Vui lòng chờ đối chiếu hóa đơn trước khi thu tiền lại." className="tw-mb-3" /> : null}
        {readerLoadError ? <div role="alert" className="tw-mb-3 tw-flex tw-flex-wrap tw-items-center tw-justify-between tw-gap-2 tw-rounded-vm-md tw-border tw-border-solid tw-border-red-200 tw-bg-red-50 tw-p-3 tw-text-sm tw-text-red-800">
          <span>{readerLoadError}</span>
          <button className="tw-border-0 tw-bg-transparent tw-font-bold tw-text-red-800 tw-underline" type="button" onClick={reloadReaders}>Thử tải lại đầu đọc RFID</button>
        </div> : null}
        {canUseRfid && parkingLotId && !isLoadingReaders && !readerLoadError && readers.length === 0 ? <p role="status" className="tw-mb-3 tw-text-sm tw-text-slate-600">Bãi xe này chưa có đầu đọc RFID đang hoạt động. Bạn vẫn có thể nhập UUID thẻ trực tiếp.</p> : null}
        {visibleReadFailures.map(([key, failure]) => <ApiErrorState key={key} error={failure.error} fallback={failure.fallback}
          onRetry={() => retryOperationRead(key)} retryLabel={key === "payment" ? "Kiểm tra lại trạng thái" : "Thử lại"} className="tw-mb-3" />)}
        {!readLoading.lots && !readFailures.lots && parkingLots.length === 0 ? <DataState kind="empty" title="Chưa có bãi xe có thể vận hành"
          description="Không có bãi xe đang hoạt động trong phạm vi được cấp. Liên hệ quản lý để kiểm tra phân công và trạng thái bãi." className="tw-mb-3" /> : null}
        {parkingLotId && !isLoadingLanes && !laneError && lanes.length === 0 ? <DataState kind="empty" title="Chưa có làn hoạt động"
          description="Bãi xe cần có làn phù hợp với chiều vào hoặc ra trước khi vận hành." className="tw-mb-3" /> : null}
        {parkingLotId && cardsLoaded && !cardError && eligibleCards.length === 0 && !cardUid.trim() ? <DataState kind="empty" title="Chưa có thẻ phù hợp"
          description="Nhập hoặc quét UUID để kiểm tra thẻ trực tiếp, hoặc dùng mã QR hợp lệ cho phiên gửi xe." className="tw-mb-3" /> : null}
        {operationError && !isReadErrorVisible ? <DataState kind="error" title="Chưa thể hoàn tất thao tác" description={operationError} className="tw-mb-3" /> : null}
        <div className={mode === "check-in" ? "tw-grid tw-min-h-0 tw-grid-cols-[minmax(430px,1.12fr)_minmax(340px,0.88fr)] tw-gap-3 max-[980px]:tw-grid-cols-1" : "tw-grid tw-min-h-0 tw-grid-cols-[minmax(460px,1.2fr)_minmax(350px,0.9fr)_minmax(300px,0.7fr)] tw-gap-3 max-[1380px]:tw-grid-cols-[minmax(390px,1fr)_minmax(330px,0.9fr)] max-[980px]:tw-grid-cols-1"}>
          <div {...userGuideAnchorProps("PARKING_OPERATION.CAPTURE")} className="tw-min-h-0">
          <ParkingCameraPanel
            autoCaptureKey={autoCaptureKey}
            autoStartLaneCamera={mode === "check-in" || mode === "check-out"}
            canCaptureMedia={canCaptureCurrentCard}
            cameraLabel={selectedCamera ? getCameraOptionLabel(selectedCamera) : isLocalCamera(cameraId) ? LOCAL_CAMERA_LABEL : "Chưa chọn camera"}
            cameraStatus={selectedCamera?.status ?? (isLocalCamera(cameraId) ? "ACTIVE" : undefined)}
            licensePlateImageError={visibleCameraValidationErrors.licensePlateImage}
            mode={mode}
            ocrMessage={ocrMessage}
            ocrStatus={ocrStatus}
            personImageError={visibleCameraValidationErrors.personImage}
            vehicleImageError={visibleCameraValidationErrors.vehicleImage}
            resetKey={cameraResetKey}
            onAutoCaptureFailed={handleAutoCaptureFailed}
            onLicensePlateImageChange={handleLicensePlateImageChange}
            onPersonImageChange={setPersonImage}
            onVehicleImageChange={setVehicleImage}
            onRequireCardBeforeCapture={handleRequireCapturePrerequisites}
          />
          </div>
          <ParkingOperationForm
            cardUid={cardUid}
            cardOptions={cardOptions}
            checkOutCustomerType={checkOutPreview?.customerType}
            checkOutPaymentMethod={checkOutPaymentMethod}
            checkInLocationPanel={(
              <div {...userGuideAnchorProps("PARKING_OPERATION.LOCATION_PREVIEW")}><ParkingCheckInLocationPanel
                hold={checkInSpaceHold}
                holdError={checkInSpaceHoldError}
                holdRemainingSeconds={checkInSpaceHoldRemainingSeconds}
                isLoading={isLoadingCheckInPreview || isLoadingCheckInSpaceHold}
                levelLabel={checkInLevelLabel}
                preview={checkInPreview}
                previewError={previewError}
                previewStale={previewStale}
                zoneLabel={checkInZoneLabel}
              /></div>
            )}
            estimatedPaymentAmount={checkOutPreview?.estimatedTotalPrice}
            isLoadingCards={isLoadingCards}
            isSubmitting={isSubmitting}
            laneId={laneId}
            laneOptions={laneOptions}
            licensePlate={licensePlate}
            licensePlateImageReady={Boolean(licensePlateImage)}
            mode={mode}
            note={note}
            ocrConfidence={ocrResult?.confidence ?? undefined}
            ocrMessage={ocrMessage}
            ocrResult={ocrResult}
            ocrStatus={ocrStatus}
            personImageReady={Boolean(personImage)}
            vehicleImageReady={Boolean(vehicleImage)}
            submitDisabled={!operationScopeReady || (!isQrOperation && (!selectedParkingCard || isValidatingCard)) || Boolean(readFailures.payment) || Boolean(readLoading.payment) || (mode === "check-in" ? !checkInPreviewReady : !checkOutPreview)}
            submitLabel={mode === "check-in" ? checkInSubmitLabel : undefined}
            qrScanDisabled={!parkingLotId}
            validationErrors={{ ...visibleFormValidationErrors, cardUid: rfidScanError || cardValidationError || visibleFormValidationErrors.cardUid }}
            isValidatingCard={isValidatingCard}
            validationChips={validationChips}
            onCardUidChange={handleCardUidChange}
            onCardUidComplete={() => handleCardUidChange(cardUid, true)}
            onCheckOutPaymentMethodChange={setCheckOutPaymentMethod}
            onLaneChange={handleLaneChange}
            onApplyOcrCandidate={handleApplyOcrCandidate}
            onLicensePlateChange={handleLicensePlateChange}
            onLicensePlateCommit={handleLicensePlateCommit}
            onNoteChange={setNote}
            onScanSubscriptionQr={() => setQrScannerOpen(true)}
            onSubmit={handleSubmit}
            vehicleTypeDisabled={mode === "check-out" || selectedLocksVehicleType}
            vehicleTypeRequired={mode === "check-in" && selectedRequiresVehicleType}
            vehicleTypeId={vehicleTypeId}
            vehicleTypeOptions={formVehicleTypeOptions}
            showVehicleTypeField={!isQrOperation && mode === "check-out"}
            subscriptionQrLicensePlate={isQrOperation ? subscriptionQrLicensePlate : undefined}
            onVehicleTypeChange={handleVehicleTypeChange}
          />
          {mode === "check-out" ? (
            <div className="tw-grid tw-min-h-0 tw-w-full tw-max-w-[440px] tw-justify-self-end tw-gap-3 max-[1380px]:tw-justify-self-start max-[980px]:tw-max-w-none" {...userGuideAnchorProps("PARKING_OPERATION.CHECKOUT_SUMMARY")}>
              <ParkingSessionSummary
                isPaymentActionLoading={isCompletingPendingPayment}
                paymentActionsDisabled={!canRunCurrentOperation || !operationScopeReady || Boolean(readFailures.payment) || Boolean(readLoading.payment)}
                mode={mode}
                paymentActionError={pendingPaymentError}
                preview={checkOutPreview}
                result={parkingSessionResult}
                parkingSpaceCode={checkOutSession?.parkingSpaceCode ?? checkOutSpace?.code}
                trackingMode={resolvedCheckOutTrackingMode}
                zoneLabel={checkOutZoneLabel}
                onPayCash={handleCompletePendingCashPayment}
                onPaySepay={handlePendingSepayPayment}
                onRetryVnpay={handleRetryPendingVnpayPayment}
                sepayPayment={activeSepayCheckout}
              />
            </div>
          ) : null}
        </div>
      </section>
      <SubscriptionQrScannerModal
        mode={mode}
        onClose={() => setQrScannerOpen(false)}
        onConfirm={handleConfirmSubscriptionQr}
        onConfirmReservation={handleConfirmReservationQr}
        open={qrScannerOpen}
        parkingLotId={parkingLotId}
      />
    </main>
  );
}
