import { useEffect, useRef, useState, type ReactNode } from "react";

import type { SelectMenuOption } from "@/components/ui";
import { Button, Card, CardContent, CardHeader, SelectMenu } from "@/components/ui";
import { VNPAY_MINIMUM_AMOUNT } from "@/features/parking/api/parkingPaymentApi";
import { userGuideAnchorProps } from "@/features/user-guide";
import type { LicensePlateOcrCandidate, LicensePlateOcrResponse } from "@/features/parking/api/parkingSessionApi";
import { isCompleteCardUuid } from "@/features/parking/hooks/useParkingCardValidation";
import { cn } from "@/lib/cn";
import type { ParkingOperationMode } from "./OperationModeTabs";

type OcrStatus = "idle" | "recognizing" | "success" | "review" | "error";
export type CheckOutPaymentMethod = "CASH" | "SEPAY" | "VNPAY";
export type ValidationChipState = "idle" | "loading" | "valid" | "invalid" | "stale";

export type ParkingOperationValidationChip = {
  icon: string;
  label: string;
  state: ValidationChipState;
};

export type ParkingOperationValidationErrors = {
  cardUid?: string;
  laneId?: string;
  licensePlate?: string;
  vehicleTypeId?: string;
};

type ParkingOperationFormProps = {
  cardUid: string;
  cardOptions: SelectMenuOption[];
  checkOutCustomerType?: string;
  checkOutPaymentMethod: CheckOutPaymentMethod;
  estimatedPaymentAmount?: number | null;
  checkInLocationPanel?: ReactNode;
  isSubmitting?: boolean;
  isLoadingCards?: boolean;
  laneId: string;
  laneOptions: SelectMenuOption[];
  licensePlate: string;
  licensePlateImageReady?: boolean;
  mode: ParkingOperationMode;
  note: string;
  ocrConfidence?: number;
  ocrMessage?: string;
  ocrResult?: LicensePlateOcrResponse | null;
  ocrStatus?: OcrStatus;
  personImageReady?: boolean;
  vehicleImageReady?: boolean;
  submitDisabled?: boolean;
  submitLabel?: string;
  qrScanDisabled?: boolean;
  showVehicleTypeField?: boolean;
  subscriptionQrLicensePlate?: string;
  validationErrors?: ParkingOperationValidationErrors;
  vehicleTypeDisabled?: boolean;
  vehicleTypeId: string;
  vehicleTypeOptions: SelectMenuOption[];
  vehicleTypeRequired?: boolean;
  validationChips: ParkingOperationValidationChip[];
  onCardUidChange: (value: string) => void;
  onCardUidComplete?: () => void;
  isValidatingCard?: boolean;
  onCheckOutPaymentMethodChange: (value: CheckOutPaymentMethod) => void;
  onLaneChange: (laneId: string) => void;
  onLicensePlateChange: (value: string) => void;
  onLicensePlateCommit?: () => void;
  onNoteChange: (value: string) => void;
  onApplyOcrCandidate?: (candidate: LicensePlateOcrCandidate) => void;
  onScanSubscriptionQr?: () => void;
  onSubmit: () => void;
  onVehicleTypeChange: (value: string) => void;
};

function ValidationChip({ icon, label, state }: ParkingOperationValidationChip) {
  const toneClassName = {
    idle: "tw-border-vm-slate-200 tw-bg-vm-slate-25 tw-text-vm-slate-500",
    loading: "tw-border-blue-200 tw-bg-blue-50 tw-text-vm-primary",
    valid: "tw-border-emerald-200 tw-bg-emerald-50 tw-text-emerald-700",
    invalid: "tw-border-red-200 tw-bg-red-50 tw-text-red-600",
    stale: "tw-border-amber-200 tw-bg-amber-50 tw-text-amber-700",
  }[state];
  return (
    <span className={cn("tw-flex tw-h-9 tw-min-w-0 tw-items-center tw-justify-center tw-gap-1.5 tw-whitespace-nowrap tw-rounded-vm-md tw-border tw-border-solid tw-px-2 tw-text-[0.72rem] tw-font-extrabold", toneClassName)}>
      <i className={cn(state === "loading" ? "fas fa-spinner fa-spin" : icon, "tw-text-[0.9rem]")} />
      {label}
    </span>
  );
}

function FieldError({ message }: { message?: string }) {
  if (!message) return null;

  return (
    <span className="tw-flex tw-items-center tw-gap-1.5 tw-text-[0.76rem] tw-font-bold tw-leading-snug tw-text-red-600">
      <i className="fas fa-exclamation-circle tw-text-[0.72rem]" />
      {message}
    </span>
  );
}

function FieldShell({
  actionIcon,
  error,
  icon,
  label,
  onChange,
  placeholder,
  value,
  onCommit,
}: {
  actionIcon?: string;
  error?: string;
  icon: string;
  label: string;
  onChange: (value: string) => void;
  onCommit?: () => void;
  placeholder: string;
  value: string;
}) {
  return (
    <label className="tw-m-0 tw-grid tw-gap-2">
      <span className={cn("tw-text-[0.8rem] tw-font-bold", error ? "tw-text-red-600" : "tw-text-vm-slate-700")}>{label}</span>
      <span className={cn(
        "tw-flex tw-h-[42px] tw-items-center tw-gap-3 tw-rounded-vm-md tw-border tw-border-solid tw-bg-white tw-px-3.5 tw-text-[0.92rem] tw-font-bold tw-text-vm-slate-900",
        error ? "tw-border-red-300 tw-shadow-[0_0_0_3px_rgba(239,68,68,0.12)]" : "tw-border-vm-slate-100",
      )}>
        <i className={cn(icon, "tw-w-5 tw-text-center", error ? "tw-text-red-500" : "tw-text-vm-slate-500")} />
        <input
          className="tw-min-w-0 tw-flex-1 tw-border-0 tw-bg-transparent tw-p-0 tw-text-[0.92rem] tw-font-bold tw-text-vm-slate-900 tw-outline-none placeholder:tw-text-vm-slate-500"
          value={value}
          placeholder={placeholder}
          onChange={(event) => onChange(event.target.value)}
          onBlur={onCommit}
          onKeyDown={(event) => {
            if (event.key === "Enter") {
              event.preventDefault();
              onCommit?.();
            }
          }}
        />
        {actionIcon ? <i className={cn(actionIcon, "tw-text-vm-primary")} /> : null}
      </span>
      <FieldError message={error} />
    </label>
  );
}

function formatPercent(value?: number | null) {
  if (typeof value !== "number" || !Number.isFinite(value)) return "";
  return `${Math.round(value * 100)}%`;
}

function candidatePlate(candidate: LicensePlateOcrCandidate) {
  return candidate.formattedLicensePlate || candidate.normalizedLicensePlate || candidate.licensePlate;
}

function reviewReasonLabel(reason: string) {
  const labels: Record<string, string> = {
    below_backend_confidence_threshold: "Độ tin cậy thấp hơn mức yêu cầu",
    below_confidence_threshold: "Độ tin cậy nhận dạng thấp",
    invalid_plate_format: "Sai định dạng biển số",
    low_detector_confidence: "Chưa xác định rõ vùng biển số",
    low_ocr_confidence: "Chưa đọc rõ ký tự biển số",
    no_candidate: "Không có kết quả phù hợp",
    non_production_model_stage: "Biển số dự đoán",
  };

  return labels[reason] ?? "Cần kiểm tra lại biển số";
}

function OcrStatusMessage({
  confidence,
  message,
  ocrResult,
  status,
  onApplyCandidate,
}: {
  confidence?: number;
  message?: string;
  ocrResult?: LicensePlateOcrResponse | null;
  status: OcrStatus;
  onApplyCandidate?: (candidate: LicensePlateOcrCandidate) => void;
}) {
  if (status === "idle" && !ocrResult) return null;

  const toneClassName =
    status === "success"
      ? "tw-border-emerald-100 tw-bg-emerald-50 tw-text-emerald-700"
      : status === "recognizing"
        ? "tw-border-brand-100 tw-bg-brand-50 tw-text-vm-primary"
        : status === "review"
          ? "tw-border-amber-100 tw-bg-amber-50 tw-text-amber-700"
          : "tw-border-red-100 tw-bg-red-50 tw-text-red-600";
  const icon =
    status === "success"
      ? "fas fa-check-circle"
      : status === "recognizing"
        ? "fas fa-spinner fa-spin"
        : status === "review"
          ? "fas fa-exclamation-triangle"
          : "fas fa-info-circle";
  const candidates = ocrResult?.candidates ?? [];
  const reviewReasons = ocrResult?.reviewReasons ?? [];
  const percent = formatPercent(confidence);

  return (
    <div className={cn("tw-grid tw-gap-2 tw-rounded-vm-md tw-border tw-border-solid tw-px-3 tw-py-2 tw-text-[0.8rem] tw-font-bold", toneClassName)}>
      <div className="tw-flex tw-min-h-6 tw-items-center tw-gap-2">
        <i className={cn(icon, "tw-w-4 tw-text-center")} />
        <span className="tw-min-w-0 tw-flex-1">{message}</span>
        {percent ? <span className="tw-rounded-full tw-bg-white/70 tw-px-2 tw-py-0.5">{percent}</span> : null}
      </div>

      {reviewReasons.length ? (
        <div className="tw-flex tw-flex-wrap tw-gap-1.5">
          {reviewReasons.map((reason) => (
            <span className="tw-rounded-full tw-bg-white/75 tw-px-2 tw-py-0.5 tw-text-[0.72rem] tw-font-extrabold" key={reason}>
              {reviewReasonLabel(reason)}
            </span>
          ))}
        </div>
      ) : null}

      {candidates.length ? (
        <div className="tw-flex tw-flex-wrap tw-gap-1.5">
          {candidates.slice(0, 4).map((candidate, index) => (
            <button
              className="tw-h-7 tw-rounded-vm-sm tw-border tw-border-solid tw-border-white/70 tw-bg-white/80 tw-px-2 tw-text-[0.74rem] tw-font-extrabold tw-text-vm-slate-800 tw-transition hover:tw-bg-white focus-visible:tw-outline-none focus-visible:tw-shadow-vm-focus"
              key={`${candidatePlate(candidate)}-${index}`}
              type="button"
              onClick={() => onApplyCandidate?.(candidate)}
            >
              {candidatePlate(candidate)}
              {formatPercent(candidate.confidence) ? ` ${formatPercent(candidate.confidence)}` : ""}
            </button>
          ))}
        </div>
      ) : null}

    </div>
  );
}

function CardUidField({
  cardOptions,
  cardUid,
  helperText,
  isLoadingCards,
  onCardUidChange,
  onCardUidComplete,
  isValidatingCard = false,
  error,
}: {
  cardOptions: SelectMenuOption[];
  cardUid: string;
  error?: string;
  helperText?: string;
  isLoadingCards: boolean;
  onCardUidChange: (value: string) => void;
  onCardUidComplete?: () => void;
  isValidatingCard?: boolean;
}) {
  const [open, setOpen] = useState(false);
  const [searchTerm, setSearchTerm] = useState("");
  const rootRef = useRef<HTMLDivElement | null>(null);
  const inputRef = useRef<HTMLInputElement | null>(null);
  useEffect(() => {
    if (isCompleteCardUuid(cardUid) && document.activeElement === inputRef.current) inputRef.current?.select();
  }, [cardUid]);
  const cardList = cardOptions.filter((option) => option.value);
  const normalizedSearchTerm = searchTerm.trim().toLowerCase();
  const visibleCards = normalizedSearchTerm
    ? cardList.filter((option) =>
        [option.label, option.value].some((text) => text.toLowerCase().includes(normalizedSearchTerm)),
      )
    : cardList;
  const dropdownLabel = isLoadingCards ? "Đang tải thẻ..." : "Chưa có thẻ phù hợp";

  useEffect(() => {
    if (!open) return undefined;

    const handlePointerDown = (event: MouseEvent) => {
      if (!rootRef.current?.contains(event.target as Node)) {
        setOpen(false);
      }
    };

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        setOpen(false);
      }
    };

    window.addEventListener("mousedown", handlePointerDown);
    window.addEventListener("keydown", handleKeyDown);

    return () => {
      window.removeEventListener("mousedown", handlePointerDown);
      window.removeEventListener("keydown", handleKeyDown);
    };
  }, [open]);

  useEffect(() => {
    if (!open) setSearchTerm("");
  }, [open]);

  return (
    <div className="tw-m-0 tw-grid tw-gap-2" ref={rootRef}>
      <span className={cn("tw-text-[0.8rem] tw-font-bold", error ? "tw-text-red-600" : "tw-text-vm-slate-700")}>Thẻ xe / RFID</span>
      <div className="tw-relative">
        <div className={cn(
          "tw-flex tw-h-[42px] tw-items-center tw-overflow-hidden tw-rounded-vm-md tw-border tw-border-solid tw-bg-white tw-text-[0.92rem] tw-font-bold tw-text-vm-slate-900 focus-within:tw-border-brand-200 focus-within:tw-shadow-vm-focus",
          error ? "tw-border-red-300 tw-shadow-[0_0_0_3px_rgba(239,68,68,0.12)]" : "tw-border-vm-slate-100",
        )}>
          <i className={cn("far fa-id-badge tw-ml-3.5 tw-mr-3 tw-w-5 tw-flex-shrink-0 tw-text-center", error ? "tw-text-red-500" : "tw-text-vm-slate-500")} />
          <input
            ref={inputRef}
            className="tw-min-w-0 tw-flex-1 tw-border-0 tw-bg-transparent tw-p-0 tw-text-[0.92rem] tw-font-bold tw-text-vm-slate-900 tw-outline-none placeholder:tw-text-vm-slate-500"
            value={cardUid}
            placeholder="Quẹt hoặc nhập UID thẻ"
            autoComplete="off"
            onFocus={(event) => event.currentTarget.select()}
            onKeyDown={(event) => {
              if (event.key !== "Enter") return;
              event.preventDefault();
              onCardUidComplete?.();
            }}
            onPaste={(event) => {
              const pasted = event.clipboardData.getData("text").trim();
              if (!isCompleteCardUuid(pasted)) return;
              event.preventDefault();
              onCardUidChange(pasted);
            }}
            onChange={(event) => onCardUidChange(event.target.value)}
          />
          <button
            aria-expanded={open}
            aria-label="Chọn thẻ có sẵn"
            className="tw-ml-3 tw-inline-flex tw-h-full tw-w-11 tw-flex-shrink-0 tw-items-center tw-justify-center tw-rounded-none tw-border-0 tw-bg-vm-primary tw-text-white tw-transition hover:tw-bg-vm-primary-hover focus-visible:tw-outline-none focus-visible:tw-shadow-vm-focus"
            type="button"
            title="Chọn thẻ từ danh sách"
            onClick={() => setOpen((current) => !current)}
          >
            <i className={cn(isLoadingCards ? "fas fa-spinner fa-spin" : "fas fa-credit-card", "tw-text-[0.92rem]")} />
          </button>
        </div>

        {open ? (
          <div className="tw-absolute tw-left-0 tw-right-0 tw-top-[calc(100%+6px)] tw-z-[85] tw-overflow-hidden tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-shadow-[0_12px_28px_rgba(15,23,42,0.16)]">
            <div className="tw-border-0 tw-border-b tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-p-2">
              <label className="tw-flex tw-h-9 tw-items-center tw-gap-2 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-vm-slate-25 tw-px-2.5">
                <i className="fas fa-search tw-text-[0.78rem] tw-text-vm-slate-500" />
                <input
                  autoFocus
                  aria-label="Tìm kiếm thẻ xe"
                  className="tw-min-w-0 tw-flex-1 tw-border-0 tw-bg-transparent tw-text-[0.84rem] tw-font-semibold tw-text-vm-slate-900 tw-outline-none placeholder:tw-text-vm-slate-400"
                  placeholder="Tìm theo số thẻ hoặc UID..."
                  value={searchTerm}
                  onChange={(event) => setSearchTerm(event.target.value)}
                />
              </label>
            </div>

            <div className="tw-max-h-52 tw-overflow-y-auto tw-py-1 tw-[scrollbar-width:none] tw-[-ms-overflow-style:none] [&::-webkit-scrollbar]:tw-hidden">
              {visibleCards.length ? (
                visibleCards.map((option) => (
                  <button
                    className={cn(
                      "tw-flex tw-min-h-[38px] tw-w-full tw-items-center tw-gap-2.5 tw-border-0 tw-bg-transparent tw-px-3 tw-py-2 tw-text-left tw-text-[0.84rem] tw-font-bold tw-text-vm-slate-700 tw-transition hover:tw-bg-brand-50 hover:tw-text-vm-primary",
                      option.value === cardUid ? "tw-bg-brand-50 tw-text-vm-primary" : "",
                    )}
                    key={option.value}
                    type="button"
                    onClick={() => {
                      onCardUidChange(option.value);
                      setOpen(false);
                    }}
                  >
                    <i className="fas fa-credit-card tw-w-4 tw-text-center tw-text-vm-slate-500" />
                    <span className="tw-min-w-0 tw-flex-1 tw-truncate">{option.label}</span>
                  </button>
                ))
              ) : (
                <div className="tw-px-3 tw-py-3 tw-text-center tw-text-[0.84rem] tw-font-bold tw-text-vm-slate-500">
                  {cardList.length ? "Không có thẻ phù hợp" : dropdownLabel}
                </div>
              )}
            </div>
          </div>
        ) : null}
      </div>
      {helperText ? (
        <span className="tw-text-[0.72rem] tw-font-semibold tw-leading-snug tw-text-vm-slate-500">{helperText}</span>
      ) : null}
      {isValidatingCard ? <span role="status" className="tw-text-xs tw-font-semibold tw-text-blue-600">Đang kiểm tra thẻ tại bãi xe đang chọn...</span> : null}
      <FieldError message={error} />
    </div>
  );
}

export function ParkingOperationForm({
  cardUid,
  cardOptions,
  checkOutCustomerType,
  checkOutPaymentMethod,
  estimatedPaymentAmount,
  checkInLocationPanel,
  isLoadingCards = false,
  isSubmitting = false,
  laneId,
  laneOptions,
  licensePlate,
  licensePlateImageReady = true,
  mode,
  note,
  ocrConfidence,
  ocrMessage,
  ocrResult,
  ocrStatus = "idle",
  personImageReady = true,
  vehicleImageReady = true,
  submitDisabled = false,
  submitLabel,
  qrScanDisabled = false,
  showVehicleTypeField = true,
  subscriptionQrLicensePlate,
  validationErrors = {},
  vehicleTypeDisabled = false,
  vehicleTypeId,
  vehicleTypeOptions,
  vehicleTypeRequired = true,
  validationChips,
  onCardUidChange,
  onCardUidComplete,
  isValidatingCard = false,
  onCheckOutPaymentMethodChange,
  onLaneChange,
  onLicensePlateChange,
  onLicensePlateCommit,
  onNoteChange,
  onApplyOcrCandidate,
  onScanSubscriptionQr,
  onSubmit,
  onVehicleTypeChange,
}: ParkingOperationFormProps) {
  const isCheckIn = mode === "check-in";
  const checkOutPreviewReady = isCheckIn || Boolean(checkOutCustomerType);
  const missingRequirements = [
    !subscriptionQrLicensePlate && !cardUid.trim() ? "thẻ/RFID hoặc QR vé" : "",
    !laneId ? "làn xe" : "",
    isCheckIn && vehicleTypeRequired && !vehicleTypeId ? "loại xe" : "",
    !licensePlate.trim() ? "biển số" : "",
    !licensePlateImageReady ? "ảnh biển số" : "",
    !vehicleImageReady ? "ảnh xe/phương tiện" : "",
    !personImageReady ? "ảnh người/tài xế" : "",
    !checkOutPreviewReady ? "phiên gửi xe" : "",
    ocrStatus === "recognizing" ? "OCR đang xử lý" : "",
  ].filter(Boolean);
  const canSubmit = missingRequirements.length === 0 && !isSubmitting && !submitDisabled;
  const requiresPayment = !isCheckIn && checkOutCustomerType === "VISITOR";
  const isSubscription = !isCheckIn && checkOutCustomerType === "SUBSCRIPTION";
  const vnpayUnavailable =
    requiresPayment &&
    typeof estimatedPaymentAmount === "number" &&
    estimatedPaymentAmount < VNPAY_MINIMUM_AMOUNT;
  const formattedAmount =
    typeof estimatedPaymentAmount === "number" && Number.isFinite(estimatedPaymentAmount)
      ? new Intl.NumberFormat("vi-VN", {
          currency: "VND",
          maximumFractionDigits: 0,
          style: "currency",
        }).format(estimatedPaymentAmount)
      : "--";
  const selectedVehicleTypeLabel = vehicleTypeId
    ? vehicleTypeOptions.find((option) => option.value === vehicleTypeId)?.label ?? "Loại xe trong phiên gửi"
    : "--";

  return (
    <Card className="tw-flex tw-min-h-0 tw-flex-col tw-overflow-hidden">
      <CardHeader className="tw-flex tw-min-h-[58px] tw-items-center tw-justify-between tw-gap-3 tw-px-4 tw-py-2">
        <h2 className="tw-m-0 tw-text-[1rem] tw-font-extrabold tw-text-slate-900">Thông tin xử lý</h2>
        {onScanSubscriptionQr ? (
          <button
            className="tw-flex tw-h-9 tw-flex-shrink-0 tw-items-center tw-justify-center tw-gap-2 tw-rounded-vm-md tw-border tw-border-solid tw-border-blue-200 tw-bg-blue-50 tw-px-3 tw-text-[0.8rem] tw-font-extrabold tw-text-blue-700 tw-transition hover:tw-bg-blue-100 disabled:tw-cursor-not-allowed disabled:tw-opacity-50"
            disabled={qrScanDisabled}
            type="button"
            onClick={onScanSubscriptionQr}
          >
            <i className="fas fa-qrcode" />
            Quét QR {isCheckIn ? "check-in" : "check-out"}
          </button>
        ) : null}
      </CardHeader>

      <CardContent className="tw-flex tw-min-h-0 tw-flex-1 tw-flex-col tw-gap-3 tw-p-4">
        <div className="tw-grid tw-grid-cols-3 tw-gap-2">
          {validationChips.map((chip, index) => (
            <ValidationChip key={`${chip.label}-${index}`} {...chip} />
          ))}
        </div>

        <div {...userGuideAnchorProps("PARKING_OPERATION.CARD_OR_QR")}>
        {subscriptionQrLicensePlate ? (
          <div className="tw-flex tw-min-h-[58px] tw-items-center tw-gap-3 tw-rounded-vm-md tw-border tw-border-solid tw-border-emerald-200 tw-bg-emerald-50 tw-px-3.5 tw-text-emerald-800">
            <i className="fas fa-qrcode tw-text-lg" />
            <div className="tw-min-w-0 tw-flex-1">
              <strong className="tw-block tw-text-[0.82rem]">Đã xác nhận QR vé đăng ký</strong>
              <span className="tw-block tw-text-[0.76rem]">Phương tiện: {subscriptionQrLicensePlate}</span>
            </div>
            <button className="tw-border-0 tw-bg-transparent tw-text-xs tw-font-extrabold tw-text-emerald-700" type="button" onClick={() => onCardUidChange("")}>{isCheckIn ? "Check-in" : "Check-out"} bằng thẻ vật lý</button>
          </div>
        ) : (
          <CardUidField
            cardOptions={cardOptions}
            cardUid={cardUid}
            error={validationErrors.cardUid}
            isLoadingCards={isLoadingCards}
            onCardUidChange={onCardUidChange}
            onCardUidComplete={onCardUidComplete}
            isValidatingCard={isValidatingCard}
          />
        )}
        </div>

        {showVehicleTypeField ? (
          <label className="tw-m-0 tw-grid tw-gap-2">
            <span className={cn("tw-text-[0.8rem] tw-font-bold", validationErrors.vehicleTypeId ? "tw-text-red-600" : "tw-text-vm-slate-700")}>Loại xe</span>
            <div className={cn(
              "tw-flex tw-h-[42px] tw-items-center tw-gap-3 tw-rounded-vm-md tw-border tw-border-solid tw-bg-white tw-px-3.5",
              validationErrors.vehicleTypeId ? "tw-border-red-300 tw-shadow-[0_0_0_3px_rgba(239,68,68,0.12)]" : "tw-border-vm-slate-100",
            )}>
              <span className={cn("tw-inline-flex tw-w-5 tw-flex-shrink-0 tw-items-center tw-justify-center", validationErrors.vehicleTypeId ? "tw-text-red-500" : "tw-text-vm-slate-700")}>
                <i className="fas fa-car" />
              </span>
              {!isCheckIn ? (
                <input
                  aria-label="Loại xe check-out"
                  className="tw-h-10 tw-min-w-0 tw-flex-1 tw-border-0 tw-bg-transparent tw-p-0 tw-text-[0.92rem] tw-font-bold tw-text-slate-900 tw-outline-none"
                  readOnly
                  value={selectedVehicleTypeLabel}
                />
              ) : (
                <SelectMenu
                  className="tw-min-w-0 tw-flex-1"
                  ariaLabel="Chọn loại xe"
                  options={vehicleTypeOptions.length ? vehicleTypeOptions : [{ label: "Chưa có loại xe active", value: "" }]}
                  value={vehicleTypeId}
                  clearValue=""
                  disabled={vehicleTypeDisabled}
                  onChange={onVehicleTypeChange}
                  menuClassName="tw-min-w-[240px]"
                    triggerClassName="!tw-h-10 !tw-min-h-0 !tw-border-0 !tw-bg-transparent !tw-px-0 !tw-py-0 !tw-shadow-none tw-text-[0.92rem] tw-font-bold"
                />
              )}
            </div>
            <FieldError message={validationErrors.vehicleTypeId} />
          </label>
        ) : null}

        <div {...userGuideAnchorProps("PARKING_OPERATION.OCR_RESULT")}><FieldShell
          actionIcon="fas fa-car"
          icon="fas fa-car-side"
          label="Biển số"
          value={licensePlate}
          placeholder="VD: 30A-123.45"
          onChange={onLicensePlateChange}
          onCommit={onLicensePlateCommit}
          error={validationErrors.licensePlate}
        /></div>
        <OcrStatusMessage
          confidence={ocrConfidence}
          message={ocrMessage}
          ocrResult={ocrResult}
          status={ocrStatus}
          onApplyCandidate={onApplyOcrCandidate}
        />

        <label className="tw-m-0 tw-grid tw-gap-2">
          <span className={cn("tw-text-[0.8rem] tw-font-bold", validationErrors.laneId ? "tw-text-red-600" : "tw-text-vm-slate-700")}>Làn xe</span>
          <div className={cn(
            "tw-flex tw-h-[42px] tw-items-center tw-gap-3 tw-rounded-vm-md tw-border tw-border-solid tw-bg-white tw-px-3.5",
            validationErrors.laneId ? "tw-border-red-300 tw-shadow-[0_0_0_3px_rgba(239,68,68,0.12)]" : "tw-border-vm-slate-100",
          )}>
            <span className={cn("tw-inline-flex tw-w-5 tw-flex-shrink-0 tw-items-center tw-justify-center", validationErrors.laneId ? "tw-text-red-500" : "tw-text-vm-slate-700")}>
              <i className="fas fa-road" />
            </span>
            <SelectMenu
              className="tw-min-w-0 tw-flex-1"
              ariaLabel="Chọn làn xe"
              options={laneOptions.length ? laneOptions : [{ label: "Chưa có làn active", value: "" }]}
              value={laneId}
              clearValue={laneOptions[0]?.value ?? ""}
              onChange={onLaneChange}
                triggerClassName="!tw-h-10 !tw-min-h-0 !tw-border-0 !tw-bg-transparent !tw-px-0 !tw-py-0 !tw-shadow-none tw-text-[0.92rem] tw-font-bold"
            />
          </div>
          <FieldError message={validationErrors.laneId} />
        </label>

        {isCheckIn ? checkInLocationPanel : null}

        {!isCheckIn ? (
          <div className="tw-grid tw-gap-2" {...userGuideAnchorProps("PARKING_OPERATION.PAYMENT_METHOD")}>
            <div className="tw-flex tw-items-center tw-justify-between tw-gap-3">
              <span className="tw-text-[0.8rem] tw-font-bold tw-text-vm-slate-700">Hình thức thanh toán</span>
              {requiresPayment ? (
                <strong className="tw-text-[0.82rem] tw-font-extrabold tw-text-vm-primary">{formattedAmount}</strong>
              ) : null}
            </div>

            {requiresPayment ? (
              <div className="tw-grid tw-grid-cols-2 tw-gap-2" role="radiogroup" aria-label="Hình thức thanh toán khi checkout">
                {([
                  {
                    description: "Xác nhận sau khi đã thu tiền",
                    icon: "fas fa-money-bill-wave",
                    label: "Tiền mặt",
                    value: "CASH" as const,
                  },
                  {
                    description: "Quét QR để chuyển khoản",
                    icon: "fas fa-qrcode",
                    label: "SePay",
                    value: "SEPAY" as const,
                  },
                  {
                    description: "Thanh toán qua cổng VNPAY",
                    icon: "fas fa-qrcode",
                    label: "VNPAY",
                    value: "VNPAY" as const,
                  },
                ]).map((option) => {
                  const selected = checkOutPaymentMethod === option.value;
                  const disabled = option.value === "VNPAY" && vnpayUnavailable;
                  return (
                    <button
                      aria-checked={selected}
                      aria-disabled={disabled}
                      className={cn(
                        "tw-grid tw-min-h-[78px] tw-grid-cols-[34px_minmax(0,1fr)] tw-items-center tw-gap-2.5 tw-rounded-vm-md tw-border tw-border-solid tw-p-3 tw-text-left tw-transition focus-visible:tw-outline-none focus-visible:tw-shadow-vm-focus",
                        disabled
                          ? "tw-cursor-not-allowed tw-border-vm-slate-100 tw-bg-vm-slate-25 tw-text-vm-slate-400 tw-opacity-70"
                          : selected
                          ? "tw-border-brand-300 tw-bg-brand-50 tw-text-vm-primary tw-shadow-[0_6px_16px_rgba(37,99,235,0.1)]"
                          : "tw-border-vm-slate-100 tw-bg-white tw-text-vm-slate-700 hover:tw-border-brand-200 hover:tw-bg-vm-slate-25",
                      )}
                      disabled={disabled}
                      key={option.value}
                      role="radio"
                      type="button"
                      onClick={() => onCheckOutPaymentMethodChange(option.value)}
                    >
                      <span
                        className={cn(
                          "tw-inline-flex tw-h-8 tw-w-8 tw-items-center tw-justify-center tw-rounded-vm-sm",
                          selected ? "tw-bg-vm-primary tw-text-white" : "tw-bg-vm-slate-50 tw-text-vm-slate-500",
                        )}
                      >
                        <i className={option.icon} />
                      </span>
                      <span className="tw-grid tw-min-w-0 tw-gap-0.5">
                        <strong className="tw-text-[0.82rem] tw-font-extrabold">{option.label}</strong>
                        <span className="tw-text-[0.68rem] tw-font-semibold tw-leading-snug tw-text-vm-slate-500">
                          {option.description}
                        </span>
                      </span>
                    </button>
                  );
                })}
              </div>
            ) : isSubscription ? (
              <div className="tw-flex tw-items-center tw-gap-2.5 tw-rounded-vm-md tw-border tw-border-solid tw-border-emerald-200 tw-bg-emerald-50 tw-px-3 tw-py-2.5 tw-text-[0.8rem] tw-font-bold tw-text-emerald-700">
                <i className="fas fa-check-circle" />
                Vé đăng ký còn hiệu lực, không phát sinh thanh toán khi checkout.
              </div>
            ) : (
              <div className="tw-flex tw-items-center tw-gap-2.5 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-vm-slate-25 tw-px-3 tw-py-2.5 tw-text-[0.8rem] tw-font-bold tw-text-vm-slate-500">
                <i className="fas fa-info-circle" />
                Chọn thẻ xe để hệ thống xác định hình thức thanh toán.
              </div>
            )}
            {vnpayUnavailable ? (
              <div className="tw-flex tw-items-start tw-gap-2 tw-rounded-vm-md tw-border tw-border-solid tw-border-amber-200 tw-bg-amber-50 tw-px-3 tw-py-2 tw-text-[0.74rem] tw-font-bold tw-leading-snug tw-text-amber-700">
                <i className="fas fa-info-circle tw-mt-0.5" />
                VNPay chỉ áp dụng cho hóa đơn từ 10.000 đồng. Bạn có thể dùng SePay hoặc tiền mặt.
              </div>
            ) : null}
          </div>
        ) : null}

        <label className="tw-m-0 tw-grid tw-gap-1.5">
          <span className="tw-text-[0.8rem] tw-font-bold tw-text-vm-slate-700">Ghi chú (tùy chọn)</span>
          <span className="tw-relative tw-flex">
            <textarea
              className="tw-h-[110px] tw-w-full tw-resize-none tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-px-4 tw-py-4 tw-text-[0.9rem] tw-font-semibold tw-text-vm-slate-900 tw-outline-none placeholder:tw-text-vm-slate-500 focus:tw-border-brand-200 focus:tw-shadow-vm-focus"
              maxLength={200}
              placeholder="Nhập ghi chú nếu có..."
              value={note}
              onChange={(event) => onNoteChange(event.target.value)}
            />
            <span className="tw-absolute tw-bottom-3 tw-right-4 tw-text-[0.78rem] tw-font-bold tw-text-vm-slate-500">{note.length} / 200</span>
          </span>
        </label>

        <Button
          {...userGuideAnchorProps(mode === "check-in" ? "PARKING_OPERATION.CONFIRM" : "PARKING_OPERATION.CHECKOUT_CONFIRM")}
          className={cn(
            "tw-h-[48px] tw-w-full tw-text-[0.96rem] tw-font-extrabold",
            !canSubmit && !isSubmitting ? "tw-border-red-500 tw-bg-red-500 hover:tw-bg-red-600" : "",
          )}
          size="lg"
          disabled={!canSubmit}
          loading={isSubmitting}
          onClick={onSubmit}
        >
          {!isSubmitting ? <i className="far fa-check-circle tw-text-[1.18rem]" /> : null}
          {isSubmitting
            ? "Đang xử lý..."
            : submitLabel
              ? submitLabel
            : isCheckIn
              ? "Xác nhận check-in"
              : requiresPayment && checkOutPaymentMethod === "VNPAY"
                ? "Tiếp tục thanh toán qua VNPAY"
                : requiresPayment && checkOutPaymentMethod === "SEPAY"
                  ? "Tạo QR thanh toán SePay"
                : requiresPayment
                  ? "Xác nhận tiền mặt và checkout"
                  : "Xác nhận check-out"}
        </Button>
      </CardContent>
    </Card>
  );
}
