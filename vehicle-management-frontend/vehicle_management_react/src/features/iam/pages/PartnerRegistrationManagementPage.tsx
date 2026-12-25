import { ListExportButton, exportSearch } from "@/shared/export/ListExportButton";
import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode, type RefObject } from "react";

import { Badge, Button, Card, InfoBanner, Modal, SearchInput, SelectMenu, useToast } from "@/components/ui";
import { useAuth } from "@/core/auth/useAuth";
import { getApplicationTimeZone } from "@/shared/time/applicationTime";
import { hasAnyPermission } from "@/shared/auth/permissions";
import { subscribeNotificationReceived } from "@/features/notifications/utils/notificationEvents";
import {
  fetchPartnerRegistrations,
  reviewPartnerRegistration,
  type PartnerRegistration,
  type PartnerRegistrationStatus,
} from "@/features/iam/api/partnerRegistrationApi";
import { cn } from "@/lib/cn";
import { OnboardingApprovalPolicyButton } from "@/features/iam/components/OnboardingApprovalPolicyButton";

type BadgeTone = "primary" | "success" | "warning" | "danger" | "neutral";
type ReviewDecision = "approve" | "reject";

const statusOptions: Array<{ label: string; value: PartnerRegistrationStatus | "all" }> = [
  { label: "Tất cả", value: "all" },
  { label: "Chờ duyệt", value: "PENDING" },
  { label: "Đã duyệt", value: "APPROVED" },
  { label: "Từ chối", value: "REJECTED" },
];

function statusLabel(status: PartnerRegistrationStatus) {
  const labels: Record<PartnerRegistrationStatus, string> = {
    APPROVED: "Đã duyệt",
    CANCELLED: "Đã hủy",
    PENDING: "Chờ duyệt",
    REJECTED: "Từ chối",
  };
  return labels[status];
}

function statusTone(status: PartnerRegistrationStatus): BadgeTone {
  if (status === "APPROVED") return "success";
  if (status === "PENDING") return "warning";
  if (status === "REJECTED" || status === "CANCELLED") return "danger";
  return "neutral";
}

function formatDateTime(value: string) {
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return "-";
  return new Intl.DateTimeFormat("vi-VN", {
    dateStyle: "short",
    timeStyle: "short",
    timeZone: getApplicationTimeZone(),
  }).format(date);
}

function DetailField({ label, value, wide = false }: { label: string; value?: string | number | null; wide?: boolean }) {
  const displayValue = value == null || String(value).trim() === "" ? "-" : value;
  return (
    <div className={cn("tw-min-w-0 tw-rounded-vm-md tw-bg-vm-slate-25 tw-px-3 tw-py-2.5", wide ? "sm:tw-col-span-2" : "")}>
      <p className="tw-m-0 tw-text-[0.7rem] tw-font-black tw-uppercase tw-text-vm-slate-500">{label}</p>
      <strong className="tw-mt-1 tw-block tw-break-words tw-text-[0.88rem] tw-font-bold tw-leading-5 tw-text-vm-slate-900">{displayValue}</strong>
    </div>
  );
}

function RegistrationModal({
  canDecide,
  error,
  isSaving,
  item,
  note,
  noteError,
  noteRef,
  onClose,
  onNoteChange,
  onReview,
}: {
  canDecide: boolean;
  error: string;
  isSaving: boolean;
  item: PartnerRegistration | null;
  note: string;
  noteError: string;
  noteRef: RefObject<HTMLTextAreaElement | null>;
  onClose: () => void;
  onNoteChange: (value: string) => void;
  onReview: (decision: ReviewDecision) => void;
}) {
  if (!item) return null;
  const canReview = canDecide && item.status === "PENDING";

  return (
    <Modal
      open
      onClose={isSaving ? () => undefined : onClose}
      title="Hồ sơ đăng ký đối tác"
      description="Kiểm tra thông tin đơn vị trước khi kích hoạt tài khoản quản trị đối tác."
      width="lg"
      actions={(
        <div className="tw-flex tw-flex-wrap tw-justify-end tw-gap-3">
          <Button disabled={isSaving} variant="secondary" onClick={onClose}>Đóng</Button>
          {canReview ? (
            <>
              <Button disabled={isSaving} variant="danger" onClick={() => onReview("reject")}>
                <i aria-hidden="true" className="fas fa-times" />
                Từ chối
              </Button>
              <Button loading={isSaving} onClick={() => onReview("approve")}>
                {!isSaving ? <i aria-hidden="true" className="fas fa-check" /> : null}
                Duyệt & kích hoạt
              </Button>
            </>
          ) : null}
        </div>
      )}
    >
      <div className="tw-grid tw-gap-5">
        <div className="tw-flex tw-flex-wrap tw-items-center tw-justify-between tw-gap-3">
          <div>
            <p className="tw-m-0 tw-text-[0.75rem] tw-font-black tw-uppercase tw-text-vm-slate-500">Đơn vị đăng ký</p>
            <h4 className="tw-m-0 tw-mt-1 tw-text-[1.05rem] tw-font-black tw-text-vm-slate-900">{item.organizationName}</h4>
          </div>
          <Badge tone={statusTone(item.status)} className="tw-rounded-full tw-px-3">{statusLabel(item.status)}</Badge>
        </div>

        <section>
          <h5 className="tw-m-0 tw-mb-3 tw-text-[0.8rem] tw-font-black tw-uppercase tw-text-vm-slate-700">Thông tin đơn vị</h5>
          <div className="tw-grid tw-grid-cols-2 tw-gap-3 max-[560px]:tw-grid-cols-1">
            <DetailField label="Mã đơn vị" value={item.organizationCode} />
            <DetailField label="Tên đơn vị" value={item.organizationName} />
            <DetailField label="Địa chỉ đơn vị" value={item.organizationAddressDisplay} wide />
          </div>
        </section>

        <section>
          <h5 className="tw-m-0 tw-mb-3 tw-text-[0.8rem] tw-font-black tw-uppercase tw-text-vm-slate-700">Người đăng ký</h5>
          <div className="tw-grid tw-grid-cols-2 tw-gap-3 max-[560px]:tw-grid-cols-1">
            <DetailField label="Họ và tên" value={item.applicantFullName} />
            <DetailField label="Số điện thoại" value={item.applicantPhoneNumber} />
            <DetailField label="Email tài khoản" value={item.applicantEmail} wide />
            <DetailField label="Thời điểm gửi yêu cầu" value={formatDateTime(item.submittedAt)} wide />
          </div>
        </section>

        <label className="tw-grid tw-gap-1.5">
          <span className="tw-text-[0.75rem] tw-font-black tw-uppercase tw-text-vm-slate-700">Ghi chú xét duyệt{canReview ? <span className="tw-ml-1 tw-text-red-600">* (bắt buộc khi từ chối)</span> : null}</span>
          <textarea
            ref={noteRef}
            aria-label="Ghi chú xét duyệt"
            aria-invalid={Boolean(noteError)}
            aria-describedby={noteError ? "partner-review-note-error" : undefined}
            className={cn("tw-min-h-[88px] tw-resize-none tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-px-3 tw-py-2 tw-text-[0.9rem] tw-font-semibold tw-text-vm-slate-900 tw-outline-none focus:tw-border-brand-200 focus:tw-shadow-[0_0_0_4px_rgba(37,99,235,0.08)] disabled:tw-bg-vm-slate-25", noteError ? "!tw-border-red-500" : "")}
            disabled={isSaving || !canReview}
            maxLength={255}
            onChange={(event) => onNoteChange(event.target.value)}
            placeholder={canReview ? "Ghi chú nội bộ hoặc lý do từ chối..." : "Không có ghi chú."}
            value={canReview ? note : item.note ?? ""}
          />
          {noteError ? <span id="partner-review-note-error" role="alert" className="tw-text-sm tw-font-semibold tw-text-red-600">{noteError}</span> : null}
        </label>
        {error ? <InfoBanner tone="warning" title="Không thể cập nhật hồ sơ" description={error} icon={<i className="fas fa-exclamation-circle" />} /> : null}
      </div>
    </Modal>
  );
}

type PartnerRegistrationManagementPageProps = {
  /** Renders inside the System Admin account workspace instead of as a standalone page. */
  embedded?: boolean;
  /** The shared Account workspace renders the main onboarding heading. */
  hideHeading?: boolean;
  /** The shared Account workspace renders the selected category tab. */
  hideCategoryFilter?: boolean;
  /** Optional shared category tabs, rendered above the Partner filters. */
  categoryTabs?: ReactNode;
  /** Keeps the Account → Onboarding badge in sync with pending Partner registrations. */
  onPendingCountChange?: (count: number) => void;
};

export function PartnerRegistrationManagementPage({
  embedded = false,
  hideHeading = false,
  hideCategoryFilter = false,
  categoryTabs,
  onPendingCountChange,
}: PartnerRegistrationManagementPageProps = {}) {
  const toast = useToast();
  const { invalidateAndRefreshAccess, user } = useAuth();
  // The same permission protects the API. Do not infer this from a role name.
  const canDecide = hasAnyPermission(user, ["ORGANIZATION_REGISTRATION_REVIEW_ALL"]);
  const [registrations, setRegistrations] = useState<PartnerRegistration[]>([]);
  const [status, setStatus] = useState<PartnerRegistrationStatus | "all">("PENDING");
  const [keyword, setKeyword] = useState("");
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState("");
  const [selectedRegistration, setSelectedRegistration] = useState<PartnerRegistration | null>(null);
  const [reviewNote, setReviewNote] = useState("");
  const [noteError, setNoteError] = useState("");
  const noteRef = useRef<HTMLTextAreaElement>(null);
  const [reviewError, setReviewError] = useState("");
  const [isReviewSaving, setIsReviewSaving] = useState(false);

  const loadRegistrations = useCallback(async () => {
    setIsLoading(true);
    setError("");
    try {
      setRegistrations(await fetchPartnerRegistrations(status === "all" ? undefined : status));
    } catch (requestError) {
      setRegistrations([]);
      setError(requestError instanceof Error ? requestError.message : "Không thể tải danh sách đăng ký đối tác.");
    } finally {
      setIsLoading(false);
    }
  }, [status]);

  useEffect(() => {
    void loadRegistrations();
  }, [loadRegistrations]);

  useEffect(() => subscribeNotificationReceived((notification) => {
    const isPartnerRegistrationEvent = notification.relatedSchema === "operations"
      && notification.relatedTable === "approval_requests"
      && ["ACCOUNT_PROFILE_SUBMITTED", "ACCOUNT_STATUS_CHANGED", "SYSTEM_NOTICE"].includes(notification.notificationType);
    if (!isPartnerRegistrationEvent) return;
    const relatedId = notification.relatedId;
    void fetchPartnerRegistrations(status === "all" ? undefined : status)
      .then((fresh) => {
        setRegistrations(fresh);
        setSelectedRegistration((current) => {
          if (!current) return current;
          const updated = fresh.find((item) => item.approvalRequestId === current.approvalRequestId);
          if (!updated) return current;
          if (updated.approvalRequestId === relatedId && updated.status !== "PENDING") {
            toast.info("Hồ sơ này vừa được reviewer khác xử lý. Vui lòng kiểm tra trạng thái mới.");
          }
          return updated;
        });
        if (!relatedId && notification.notificationType !== "ACCOUNT_PROFILE_SUBMITTED") {
          toast.info("Danh sách hồ sơ đối tác đã được làm mới.");
        }
      })
      .catch(() => undefined);
  }), [status, toast]);

  const visibleRegistrations = useMemo(() => {
    const normalizedKeyword = keyword.trim().toLocaleLowerCase("vi-VN");
    if (!normalizedKeyword) return registrations;
    return registrations.filter((item) => [
      item.organizationCode,
      item.organizationName,
      item.applicantFullName,
      item.applicantEmail,
      item.applicantPhoneNumber,
    ].some((value) => (value ?? "").toLocaleLowerCase("vi-VN").includes(normalizedKeyword)));
  }, [keyword, registrations]);

  const metrics = useMemo(() => ({
    total: registrations.length,
    pending: registrations.filter((item) => item.status === "PENDING").length,
    approved: registrations.filter((item) => item.status === "APPROVED").length,
    rejected: registrations.filter((item) => item.status === "REJECTED").length,
  }), [registrations]);

  useEffect(() => {
    onPendingCountChange?.(metrics.pending);
  }, [metrics.pending, onPendingCountChange]);

  function openRegistration(item: PartnerRegistration) {
    setSelectedRegistration(item);
    setReviewNote("");
    setNoteError("");
    setReviewError("");
  }

  async function handleReview(decision: ReviewDecision) {
    if (!selectedRegistration || selectedRegistration.status !== "PENDING" || isReviewSaving) return;
    if (!canDecide) {
      setReviewError("Bạn không có quyền duyệt hoặc từ chối hồ sơ đối tác.");
      return;
    }
    if (decision === "reject" && !reviewNote.trim()) {
      const message = "Vui lòng nhập lý do từ chối để đối tác biết cách xử lý tiếp theo.";
      setReviewError("");
      setNoteError(message);
      toast.error(message, "Không thể từ chối hồ sơ");
      noteRef.current?.scrollIntoView({ block: "center", behavior: "smooth" });
      noteRef.current?.focus({ preventScroll: true });
      return;
    }

    setIsReviewSaving(true);
    setReviewError("");
    setNoteError("");
    try {
      await reviewPartnerRegistration(selectedRegistration.approvalRequestId, decision, reviewNote, selectedRegistration.reviewRevision ?? 0);
      await invalidateAndRefreshAccess("partner-registration-transition");
      toast.success(
        decision === "approve" ? "Đã tạo đơn vị và kích hoạt tài khoản quản trị viên đối tác." : "Đã từ chối yêu cầu đăng ký đối tác.",
        decision === "approve" ? "Duyệt thành công" : "Đã từ chối",
      );
      setSelectedRegistration(null);
      setReviewNote("");
      await loadRegistrations();
    } catch (requestError) {
      setReviewError(requestError instanceof Error ? requestError.message : "Không thể cập nhật hồ sơ đối tác.");
    } finally {
      setIsReviewSaving(false);
    }
  }

  return (
    <div className={embedded ? "" : "tw-px-4 tw-py-4 lg:tw-px-5"}>
      <section className={cn(
        "tw-bg-white",
        embedded
          ? "tw-grid tw-gap-4"
          : "tw-mx-auto tw-min-h-[calc(100vh-104px)] tw-w-[min(100%,1500px)] tw-rounded-vm-lg tw-border tw-border-solid tw-border-vm-slate-100 tw-p-5 tw-shadow-vm-card",
      )}>
        <div className="tw-flex tw-items-start tw-justify-between tw-gap-4 max-[760px]:tw-flex-col max-[760px]:tw-items-stretch">
          {!hideHeading ? (
            <div>
              {!embedded ? <p className="tw-m-0 tw-text-[0.74rem] tw-font-black tw-uppercase tw-tracking-[0.12em] tw-text-vm-primary">Nền tảng CoParking</p> : null}
              <h1 className={cn("tw-m-0 tw-text-vm-slate-900", embedded ? "tw-text-[1.1rem] tw-font-black" : "tw-mt-1 tw-text-vm-page-title")}>Duyệt onboarding</h1>
          <ListExportButton source={{ dataset: "partner-registrations", pageKeys: visibleRegistrations.map(row => row.approvalRequestId), query: { status: status === "all" ? undefined : status }, filters: [...exportSearch(["organizationName", "applicantFullName", "applicantEmail", "applicantPhoneNumber"], keyword)] }} />
              <p className="tw-m-0 tw-mt-2 tw-text-[0.9rem] tw-font-semibold tw-text-vm-slate-500">Xét duyệt đơn vị vận hành trước khi kích hoạt quyền quản trị đối tác.</p>
            </div>
          ) : <span />}
          <div className="tw-flex tw-flex-wrap tw-items-center tw-gap-3">
            <OnboardingApprovalPolicyButton scope="partner" />
            <Button variant="secondary" disabled={isLoading} onClick={() => void loadRegistrations()}>
              <i className="fas fa-sync-alt" />
              Làm mới
            </Button>
          </div>
        </div>

        <div className="tw-mt-5 tw-grid tw-grid-cols-4 tw-gap-4 max-[1100px]:tw-grid-cols-2 max-[580px]:tw-grid-cols-1">
          {[
            ["fas fa-layer-group", "Tổng hồ sơ", metrics.total, "tw-bg-brand-50 tw-text-vm-primary"],
            ["far fa-clock", "Chờ duyệt", metrics.pending, "tw-bg-amber-50 tw-text-amber-600"],
            ["fas fa-check-circle", "Đã duyệt", metrics.approved, "tw-bg-emerald-50 tw-text-emerald-600"],
            ["fas fa-times-circle", "Từ chối", metrics.rejected, "tw-bg-red-50 tw-text-red-600"],
          ].map(([icon, label, value, colorClass]) => (
            <Card key={String(label)} className="tw-min-h-[82px] tw-p-4">
              <div className="tw-flex tw-items-center tw-gap-3">
                <span className={cn("tw-inline-flex tw-h-11 tw-w-11 tw-items-center tw-justify-center tw-rounded-vm-md", String(colorClass))}><i className={String(icon)} /></span>
                <div>
                  <p className="tw-m-0 tw-text-[0.78rem] tw-font-extrabold tw-text-vm-slate-500">{label}</p>
                  <strong className="tw-mt-1 tw-block tw-text-[1.55rem] tw-font-black tw-leading-none tw-text-vm-slate-900">{value}</strong>
                </div>
              </div>
            </Card>
          ))}
        </div>

        <Card className="tw-mt-5 tw-p-4">
          {!hideCategoryFilter ? (
            <div className="tw-flex tw-flex-wrap tw-gap-2">
              <span className="tw-inline-flex tw-min-h-10 tw-items-center tw-gap-2 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-primary tw-bg-brand-50 tw-px-3 tw-text-[0.84rem] tw-font-extrabold tw-text-vm-primary">
                <i className="fas fa-handshake" />
                Đối tác
              </span>
            </div>
          ) : categoryTabs}
          <div className={cn("tw-grid tw-items-end tw-grid-cols-[minmax(260px,1fr)_220px_auto] tw-gap-3 max-[780px]:tw-grid-cols-1", !hideCategoryFilter || categoryTabs ? "tw-mt-4" : "")}>
            <SearchInput
              aria-label="Tìm hồ sơ đối tác"
              containerClassName="tw-h-[42px]"
              onChange={setKeyword}
              placeholder="Tìm mã, tên đơn vị, tên/email/SĐT người đăng ký..."
              value={keyword}
            />
            <SelectMenu ariaLabel="Trạng thái hồ sơ" label="Trạng thái hồ sơ" value={status} options={statusOptions} onChange={(value) => setStatus(value as PartnerRegistrationStatus | "all")} />
            <Button className="tw-h-[42px]" variant="secondary" onClick={() => { setKeyword(""); setStatus("PENDING"); }}>
              <i className="fas fa-undo" />
              Đặt lại
            </Button>
          </div>
        </Card>

        <Card className="tw-mt-4 tw-overflow-hidden">
          <div className="tw-grid tw-grid-cols-[minmax(230px,1.1fr)_minmax(220px,1fr)_135px_110px] tw-gap-3 tw-border-0 tw-border-b tw-border-solid tw-border-vm-slate-100 tw-bg-vm-slate-25 tw-px-4 tw-py-3 tw-text-[0.72rem] tw-font-extrabold tw-uppercase tw-text-vm-slate-500 max-[1080px]:tw-hidden">
            <span>Đơn vị đối tác</span>
            <span>Người đăng ký</span>
            <span>Trạng thái</span>
            <span className="tw-text-right">Thao tác</span>
          </div>
          {isLoading ? <div className="tw-p-4"><InfoBanner tone="info" title="Đang tải hồ sơ" description="Vui lòng chờ trong giây lát." icon={<i className="fas fa-spinner fa-spin" />} /></div> : null}
          {!isLoading && error ? <div className="tw-p-4"><InfoBanner tone="warning" title="Không thể tải hồ sơ" description={error} icon={<i className="fas fa-exclamation-circle" />} /></div> : null}
          {!isLoading && !error && visibleRegistrations.length === 0 ? <div className="tw-p-4"><InfoBanner tone="success" title="Không có hồ sơ phù hợp" description="Không có đăng ký đối tác nào theo bộ lọc hiện tại." icon={<i className="fas fa-check-circle" />} /></div> : null}
          {!isLoading && !error ? visibleRegistrations.map((item) => (
            <article key={item.approvalRequestId} className="tw-grid tw-grid-cols-[minmax(230px,1.1fr)_minmax(220px,1fr)_135px_110px] tw-items-center tw-gap-3 tw-border-0 tw-border-b tw-border-solid tw-border-vm-slate-100 tw-px-4 tw-py-3 last:tw-border-b-0 max-[1080px]:tw-grid-cols-1">
              <div className="tw-min-w-0">
                <div className="tw-flex tw-flex-wrap tw-items-center tw-gap-2"><strong className="tw-truncate tw-text-[0.92rem] tw-font-black tw-text-vm-slate-900">{item.organizationName}</strong><Badge tone="neutral" className="tw-rounded-full tw-px-2.5">{item.organizationCode}</Badge></div>
                <p className="tw-m-0 tw-mt-1 tw-truncate tw-text-[0.77rem] tw-font-semibold tw-text-vm-slate-500">Gửi lúc {formatDateTime(item.submittedAt)}</p>
              </div>
              <div className="tw-min-w-0"><strong className="tw-block tw-truncate tw-text-[0.88rem] tw-font-bold tw-text-vm-slate-900">{item.applicantFullName}</strong><p className="tw-m-0 tw-mt-1 tw-truncate tw-text-[0.77rem] tw-font-semibold tw-text-vm-slate-500">{item.applicantEmail} · {item.applicantPhoneNumber}</p></div>
              <Badge tone={statusTone(item.status)} className="tw-w-fit tw-rounded-full tw-px-3">{statusLabel(item.status)}</Badge>
              <div className="tw-justify-self-end max-[1080px]:tw-justify-self-start"><Button className="tw-w-[104px] tw-gap-1.5 tw-px-2 tw-text-[0.78rem]" size="sm" variant={canDecide && item.status === "PENDING" ? "primary" : "secondary"} onClick={() => openRegistration(item)}><i aria-hidden="true" className="fas fa-eye" />{item.status === "PENDING" ? canDecide ? "Xét duyệt" : "Chỉ xem" : "Chi tiết"}</Button></div>
            </article>
          )) : null}
        </Card>
      </section>

      <RegistrationModal
        canDecide={canDecide}
        error={reviewError}
        isSaving={isReviewSaving}
        item={selectedRegistration}
        note={reviewNote}
        onClose={() => { if (!isReviewSaving) setSelectedRegistration(null); }}
        noteError={noteError}
        noteRef={noteRef}
        onNoteChange={(value) => {
          setReviewNote(value);
          if (value.trim()) setNoteError("");
        }}
        onReview={(decision) => void handleReview(decision)}
      />
    </div>
  );
}
