import { useEffect, useMemo, useRef, useState } from "react";
import { mergeProfileDraft } from "@/shared/utils/mergeProfileDraft";
import { useSearchParams } from "react-router-dom";
import { useAuth } from "@/core/auth/useAuth";
import {
  completeMyAccountProfile,
  deleteMyAccountAvatar,
  getMyAccountProfile,
  getMyAvatarModerationStatus,
  updateMyAccountProfile,
  uploadMyAccountAvatar,
  type AccountProfileStatusResponse,
  type AvatarModerationStatus,
  type UpdateAccountProfileRequest
} from "@/features/iam/api/accountProfileApi";
import { AvatarModerationStatusCard } from "@/features/iam/components/AvatarModerationStatusCard";
import { AccountDeletionPanel } from "@/features/iam/components/AccountDeletionPanel";
import {
  fetchMyOnboardingApproval,
  resubmitMyOnboardingApproval,
  type OnboardingApprovalKind,
  type OnboardingApprovalResponse
} from "@/features/iam/api/onboardingApprovalApi";
import {
  fetchMyPartnerRegistration,
  resubmitMyPartnerRegistration,
  type PartnerRegistration,
} from "@/features/iam/api/partnerRegistrationApi";
import { resendVerificationEmail } from "@/features/auth/api/authApi";
import { Badge, Button, Card, DatePicker, Input, Modal, SelectMenu, VietnamAddressPicker, useToast, type VietnamAddressValue } from "@/components/ui";
import { mergeProfileDetails } from "@/features/iam/utils/accountProfileMapper";
import { useAccountStateSync } from "@/features/notifications/context/useAccountStateSync";
import { DEFAULT_USER_AVATAR_URL, getApprovalStatusValue, getRoleLabel, getStatusMeta, type StatusTone } from "@/shared/utils/accountStatus";
import { resolvePublicMediaUrl } from "@/shared/utils/mediaUrl";
import { todayApplicationIsoDate } from "@/shared/time/applicationTime";

type ProfileFormState = {
  addressDisplay: string;
  structuredAddress: VietnamAddressValue;
  dateOfBirth: string;
  fullName: string;
  gender: string;
  identifyCard: string;
  phoneNumber: string;
};

type OrganizationFormState = {
  organizationCode: string;
  organizationName: string;
  organizationAddress: VietnamAddressValue;
};

const emptyOrganizationAddress: VietnamAddressValue = {
  provinceCode: "",
  districtCode: null,
  wardCode: "",
  addressDetail: "",
};

function isPartnerAdminProfile(profile: AccountProfileStatusResponse) {
  return profile.account?.roleCode === "PARTNER_ADMIN";
}

type PasswordFormState = {
  confirmPassword: string;
  currentPassword: string;
  newPassword: string;
};

type PasswordVisibilityState = {
  confirmPassword: boolean;
  currentPassword: boolean;
  newPassword: boolean;
};

function statusLabel(value?: string) {
  return getStatusMeta(value).label;
}

function approvalStatusValue(profile: AccountProfileStatusResponse) {
  return getApprovalStatusValue({
    accountStatus: profile.account?.accountStatus,
    customerApprovalStatus: profile.customer?.customerApprovalStatus,
    customerStatus: profile.customer?.customerStatus,
    employeeStatus: profile.employee?.employeeStatus,
    onboardingRequired: profile.onboardingRequired,
    role: profile.account?.roleCode as NonNullable<ReturnType<typeof useAuth>["user"]>["role"]
  });
}

type MyOnboardingKind = OnboardingApprovalKind | "partner";

function resolveMyOnboardingKind(profile: AccountProfileStatusResponse): MyOnboardingKind | null {
  const roleCode = profile.account?.roleCode;
  if (roleCode === "CUSTOMER") return "customer";
  if (roleCode === "SYSTEM_ADMIN") return "system-admin";
  if (roleCode === "PARTNER_ADMIN") return "partner";
  if (roleCode === "PARKING_MANAGER" || roleCode === "EMPLOYEE") return "internal-employee";
  return null;
}

function partnerRegistrationAsOnboardingApproval(registration: PartnerRegistration): OnboardingApprovalResponse {
  return {
    request: {
      approvalRequestId: registration.approvalRequestId,
      approvalRequestStatus: registration.status,
      createdAt: registration.submittedAt,
      note: registration.note,
      reviewRevision: registration.reviewRevision,
      updatedAt: registration.updatedAt,
    },
  };
}

function normalizeGender(value?: string) {
  if (value === "Nữ" || value === "FEMALE") return "Nữ";
  if (value === "Nam" || value === "MALE") return "Nam";
  return "";
}

function normalizeProfile(profile: AccountProfileStatusResponse): ProfileFormState {
  return {
    addressDisplay: profile.profile?.addressDisplay ?? "",
    structuredAddress: {
      provinceCode: profile.profile?.provinceCode ?? "",
      districtCode: profile.profile?.districtCode ?? null,
      wardCode: profile.profile?.wardCode ?? "",
      addressDetail: profile.profile?.addressDetail ?? "",
    },
    dateOfBirth: profile.profile?.dateOfBirth ?? "",
    fullName: profile.profile?.fullName ?? "",
    gender: normalizeGender(profile.profile?.gender),
    identifyCard: profile.profile?.identifyCard ?? "",
    phoneNumber: profile.profile?.phoneNumber ?? ""
  };
}

function normalizeOrganization(profile: AccountProfileStatusResponse): OrganizationFormState {
  return {
    organizationCode: profile.organization?.organizationCode ?? "",
    organizationName: profile.organization?.organizationName ?? "",
    organizationAddress: {
      provinceCode: profile.organization?.provinceCode ?? "",
      districtCode: profile.organization?.districtCode ?? null,
      wardCode: profile.organization?.wardCode ?? "",
      addressDetail: profile.organization?.addressDetail ?? "",
    },
  };
}

function buildFallbackProfile(user: ReturnType<typeof useAuth>["user"]): AccountProfileStatusResponse {
  return {
    onboardingRequired: false,
    account: {
      accountId: user?.id ?? "A001",
      accountStatus: "ACTIVE",
      email: "admin@coparking.vn",
      keycloakUserId: "kc-admin-9f21",
      username: user?.username ?? "admin"
    },
    profile: {
      addressDisplay: "12 Nguyễn Văn Linh, Quận 7, TP. Hồ Chí Minh",
      avatarUrl: user?.avatarUrl ?? DEFAULT_USER_AVATAR_URL,
      dateOfBirth: "1994-08-18",
      fullName: user?.fullName ?? "Nguyễn Văn Admin",
      gender: "Nam",
      identifyCard: "079094000123",
      phoneNumber: "0901 234 567",
      userProfileId: "profile-admin-001",
      userProfileStatus: "ACTIVE"
    },
    employee: {
      employeeCode: "EMP-2026-001",
      employeeStatus: "ACTIVE",
      hiredAt: "2025-05-28",
      jobTitle: "Parking Operations Admin"
    }
  };
}

function Field({
  label,
  name,
  onChange,
  placeholder,
  readOnly = false,
  required = false,
  type = "text",
  value
}: {
  label: string;
  name: keyof ProfileFormState;
  onChange: (name: keyof ProfileFormState, value: string) => void;
  placeholder?: string;
  readOnly?: boolean;
  required?: boolean;
  type?: string;
  value: string;
}) {
  return (
    <label data-profile-field={name} className="tw-grid tw-min-w-0 tw-grid-cols-[minmax(0,1fr)] tw-gap-2">
      <span className="tw-text-[0.86rem] tw-font-black tw-text-vm-slate-700">{label}{required ? <RequiredMark /> : null}</span>
      <Input
        className="tw-h-[42px] tw-w-full tw-min-w-0 tw-max-w-full tw-text-[0.95rem]"
        aria-label={label}
        name={name}
        onChange={(event) => onChange(name, event.target.value)}
        placeholder={placeholder}
        readOnly={readOnly}
        required={required}
        type={type}
        value={value}
      />
    </label>
  );
}

function RequiredMark() {
  return <span className="tw-ml-1 tw-text-red-600" aria-hidden="true">*</span>;
}

function StatusPill({ tone = "green", children }: { children: string; tone?: StatusTone }) {
  const badgeTone = tone === "blue" ? "primary" : tone === "orange" ? "warning" : tone === "green" ? "success" : tone === "red" ? "danger" : "neutral";
  return <Badge tone={badgeTone}>{children}</Badge>;
}

function IdentityCard({
  avatarUrl,
  displayName,
  onAvatarChange,
  onAvatarDelete,
  profile,
  avatarModeration,
  latestApproval,
}: {
  avatarUrl: string;
  displayName: string;
  onAvatarChange: (file: File) => void;
  onAvatarDelete: () => void;
  profile: AccountProfileStatusResponse;
  avatarModeration: AvatarModerationStatus | null;
  latestApproval: OnboardingApprovalResponse | null;
}) {
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const approvalStatus = latestApproval?.request?.approvalRequestStatus ?? approvalStatusValue(profile);
  const approvalMeta = profile.onboardingRequired && !latestApproval
    ? { ...getStatusMeta(undefined), label: "Chưa gửi hồ sơ", tone: "orange" as const }
    : getStatusMeta(approvalStatus);

  return (
    <Card className="tw-grid tw-w-full tw-min-w-0 tw-grid-cols-[minmax(0,1fr)] tw-justify-items-center tw-rounded-vm-lg [overflow-wrap:anywhere] tw-border tw-border-solid !tw-border-vm-slate-100 tw-p-[1.05rem] tw-text-center tw-shadow-[0_14px_36px_rgba(15,23,42,0.05)]">
      <div className="tw-relative tw-h-28 tw-w-28">
        <img
          src={avatarUrl}
          alt={displayName}
          className="tw-h-28 tw-w-28 tw-rounded-full tw-border-[3px] tw-border-brand-100 tw-object-cover tw-shadow-[0_14px_24px_rgba(37,99,235,0.14)]"
        />
        <button
          className="tw-absolute tw-bottom-[0.15rem] tw-right-0 tw-inline-flex tw-h-[34px] tw-w-[34px] tw-items-center tw-justify-center tw-rounded-vm-lg tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-text-vm-primary tw-shadow-[0_10px_20px_rgba(15,23,42,0.14)] tw-transition hover:tw-border-vm-slate-200 hover:tw-bg-vm-slate-25"
          type="button"
          onClick={() => fileInputRef.current?.click()}
        >
          <i className="fas fa-camera" />
        </button>
        <input
          ref={fileInputRef}
          className="tw-hidden"
          type="file"
          accept="image/*"
          onChange={(event) => {
            const file = event.target.files?.[0];
            if (file) onAvatarChange(file);
            event.target.value = "";
          }}
        />
      </div>

      <h3 className="tw-mb-1 tw-mt-3.5 tw-w-full tw-min-w-0 tw-max-w-full [overflow-wrap:anywhere] tw-text-[1.14rem] tw-font-black tw-leading-tight tw-text-vm-slate-900">{displayName}</h3>
      <p className="tw-mb-[0.7rem] tw-w-full tw-min-w-0 tw-max-w-full [overflow-wrap:anywhere] tw-text-[0.9rem] tw-font-bold tw-text-vm-slate-500">{profile.account?.email ?? "Chưa có email"}</p>
      <div className="tw-flex tw-flex-wrap tw-justify-center tw-gap-2">
        <StatusPill tone={getStatusMeta(profile.account?.accountStatus).tone}>{statusLabel(profile.account?.accountStatus)}</StatusPill>
        <StatusPill tone={approvalMeta.tone}>{approvalMeta.label}</StatusPill>
      </div>

      <div className="tw-mt-4 tw-grid tw-w-full tw-min-w-0 tw-grid-cols-[minmax(0,1fr)]">
        <Button className="tw-w-full tw-min-w-0 tw-max-w-full" variant="danger" type="button" onClick={onAvatarDelete}>
          <i className="far fa-trash-alt" />
          <span>Xóa</span>
        </Button>
      </div>

      <AvatarModerationStatusCard status={avatarModeration} />

      <dl className="tw-mt-4 tw-grid tw-w-full tw-min-w-0 tw-grid-cols-[minmax(0,1fr)] tw-gap-[0.7rem]">
        <div className="tw-grid tw-grid-cols-[minmax(86px,0.72fr)_minmax(0,1fr)] tw-items-start tw-gap-3 tw-border-0 tw-border-t tw-border-solid tw-border-vm-slate-100 tw-pt-3 tw-text-left">
          <dt className="tw-text-[0.8rem] tw-font-extrabold tw-text-vm-slate-500">Mã nhân viên</dt>
          <dd className="tw-m-0 tw-min-w-0 [overflow-wrap:anywhere] tw-text-[0.88rem] tw-font-extrabold tw-text-vm-slate-900">{profile.employee?.employeeCode ?? "-"}</dd>
        </div>
        <div className="tw-grid tw-grid-cols-[minmax(86px,0.72fr)_minmax(0,1fr)] tw-items-start tw-gap-3 tw-border-0 tw-border-t tw-border-solid tw-border-vm-slate-100 tw-pt-3 tw-text-left">
          <dt className="tw-text-[0.8rem] tw-font-extrabold tw-text-vm-slate-500">Chức danh</dt>
          <dd className="tw-m-0 tw-min-w-0 [overflow-wrap:anywhere] tw-text-[0.88rem] tw-font-extrabold tw-text-vm-slate-900">{profile.employee?.jobTitle ?? getRoleLabel()}</dd>
        </div>
        <div className="tw-grid tw-grid-cols-[minmax(86px,0.72fr)_minmax(0,1fr)] tw-items-start tw-gap-3 tw-border-0 tw-border-t tw-border-solid tw-border-vm-slate-100 tw-pt-3 tw-text-left">
          <dt className="tw-text-[0.8rem] tw-font-extrabold tw-text-vm-slate-500">Ngày vào làm</dt>
          <dd className="tw-m-0 tw-min-w-0 [overflow-wrap:anywhere] tw-text-[0.88rem] tw-font-extrabold tw-text-vm-slate-900">{profile.employee?.hiredAt ?? "-"}</dd>
        </div>
      </dl>
    </Card>
  );
}

function ChangePasswordModal({
  onClose,
  onSubmit,
  open
}: {
  onClose: () => void;
  onSubmit: (form: PasswordFormState) => void;
  open: boolean;
}) {
  const [form, setForm] = useState<PasswordFormState>({
    confirmPassword: "",
    currentPassword: "",
    newPassword: ""
  });
  const [visible, setVisible] = useState<PasswordVisibilityState>({
    confirmPassword: false,
    currentPassword: false,
    newPassword: false
  });
  const canSubmit = form.currentPassword.length > 0 && form.newPassword.length >= 8 && form.newPassword === form.confirmPassword;

  useEffect(() => {
    if (!open) {
      setForm({ confirmPassword: "", currentPassword: "", newPassword: "" });
      setVisible({ confirmPassword: false, currentPassword: false, newPassword: false });
    }
  }, [open]);

  const update = (name: keyof PasswordFormState, value: string) => {
    setForm((current) => ({ ...current, [name]: value }));
  };

  const toggleVisible = (name: keyof PasswordVisibilityState) => {
    setVisible((current) => ({ ...current, [name]: !current[name] }));
  };

  return (
    <Modal
      open={open}
      title="Đổi mật khẩu"
      description="Cập nhật mật khẩu đăng nhập nội bộ."
      onClose={onClose}
      actions={
        <div className="tw-flex tw-justify-end tw-gap-3">
          <Button variant="secondary" type="button" onClick={onClose}>
            Hủy
          </Button>
          <Button disabled={!canSubmit} type="button" onClick={() => onSubmit(form)}>
            Lưu mật khẩu
          </Button>
        </div>
      }
    >
      <div className="tw-grid tw-gap-3.5">
        <label className="tw-grid tw-min-w-0 tw-grid-cols-[minmax(0,1fr)] tw-gap-2">
          <span className="tw-text-[0.86rem] tw-font-black tw-text-vm-slate-700">Mật khẩu hiện tại</span>
          <span className="tw-relative tw-block tw-h-[42px]">
            <Input
              className="tw-h-[42px] tw-pr-11"
              type={visible.currentPassword ? "text" : "password"}
              value={form.currentPassword}
              onChange={(event) => update("currentPassword", event.target.value)}
            />
            <button
              className="tw-absolute tw-inset-y-[5px] tw-right-2 tw-inline-flex tw-w-8 tw-items-center tw-justify-center tw-rounded-vm-md tw-border-0 tw-bg-transparent tw-text-vm-slate-500 tw-transition hover:tw-bg-vm-slate-100 hover:tw-text-vm-slate-800 focus-visible:tw-outline-none focus-visible:tw-shadow-vm-focus"
              type="button"
              aria-label={visible.currentPassword ? "Ẩn mật khẩu hiện tại" : "Hiện mật khẩu hiện tại"}
              onClick={() => toggleVisible("currentPassword")}
            >
              <i className={visible.currentPassword ? "far fa-eye-slash" : "far fa-eye"} />
            </button>
          </span>
        </label>
        <label className="tw-grid tw-min-w-0 tw-grid-cols-[minmax(0,1fr)] tw-gap-2">
          <span className="tw-text-[0.86rem] tw-font-black tw-text-vm-slate-700">Mật khẩu mới</span>
          <span className="tw-relative tw-block tw-h-[42px]">
            <Input className="tw-h-[42px] tw-pr-11" type={visible.newPassword ? "text" : "password"} value={form.newPassword} onChange={(event) => update("newPassword", event.target.value)} />
            <button
              className="tw-absolute tw-inset-y-[5px] tw-right-2 tw-inline-flex tw-w-8 tw-items-center tw-justify-center tw-rounded-vm-md tw-border-0 tw-bg-transparent tw-text-vm-slate-500 tw-transition hover:tw-bg-vm-slate-100 hover:tw-text-vm-slate-800 focus-visible:tw-outline-none focus-visible:tw-shadow-vm-focus"
              type="button"
              aria-label={visible.newPassword ? "Ẩn mật khẩu mới" : "Hiện mật khẩu mới"}
              onClick={() => toggleVisible("newPassword")}
            >
              <i className={visible.newPassword ? "far fa-eye-slash" : "far fa-eye"} />
            </button>
          </span>
        </label>
        <label className="tw-grid tw-min-w-0 tw-grid-cols-[minmax(0,1fr)] tw-gap-2">
          <span className="tw-text-[0.86rem] tw-font-black tw-text-vm-slate-700">Nhập lại mật khẩu mới</span>
          <span className="tw-relative tw-block tw-h-[42px]">
            <Input
              className="tw-h-[42px] tw-pr-11"
              type={visible.confirmPassword ? "text" : "password"}
              value={form.confirmPassword}
              onChange={(event) => update("confirmPassword", event.target.value)}
            />
            <button
              className="tw-absolute tw-inset-y-[5px] tw-right-2 tw-inline-flex tw-w-8 tw-items-center tw-justify-center tw-rounded-vm-md tw-border-0 tw-bg-transparent tw-text-vm-slate-500 tw-transition hover:tw-bg-vm-slate-100 hover:tw-text-vm-slate-800 focus-visible:tw-outline-none focus-visible:tw-shadow-vm-focus"
              type="button"
              aria-label={visible.confirmPassword ? "Ẩn nhập lại mật khẩu" : "Hiện nhập lại mật khẩu"}
              onClick={() => toggleVisible("confirmPassword")}
            >
              <i className={visible.confirmPassword ? "far fa-eye-slash" : "far fa-eye"} />
            </button>
          </span>
        </label>
        <div className="tw-flex tw-flex-wrap tw-gap-2">
          <Badge tone={form.newPassword.length >= 8 ? "success" : "neutral"}>Tối thiểu 8 ký tự</Badge>
          <Badge tone={form.confirmPassword && form.newPassword === form.confirmPassword ? "success" : "neutral"}>Nhập lại trùng khớp</Badge>
        </div>
      </div>
    </Modal>
  );
}

function ProfileReadinessBanner({
  dirty,
  latestApproval,
  onComplete,
  onResubmit,
  profile,
  resubmitting,
  saving
}: {
  dirty: boolean;
  latestApproval: OnboardingApprovalResponse | null;
  onComplete: () => void;
  onResubmit: () => void;
  profile: AccountProfileStatusResponse;
  resubmitting: boolean;
  saving: boolean;
}) {
  const isRequired = profile.onboardingRequired;
  const approvalStatus = latestApproval?.request?.approvalRequestStatus ?? approvalStatusValue(profile);
  const isPending = approvalStatus === "PENDING" && Boolean(profile.pendingReview?.approvalRequestId || latestApproval?.request?.approvalRequestId);
  const isRejected = approvalStatus === "REJECTED";
  const rejectionNote = latestApproval?.request?.note?.trim();

  return (
    <section
      className={`tw-grid tw-min-h-[82px] tw-grid-cols-[28px_minmax(0,1fr)] tw-items-start tw-gap-3 tw-rounded-vm-lg tw-border tw-border-solid tw-px-5 tw-py-4 ${
        isRejected || isRequired || isPending ? "tw-border-amber-200 tw-bg-amber-50/70 tw-text-amber-700" : "tw-border-green-100 tw-bg-green-50/80 tw-text-green-700"
      }`}
    >
      <i className={`${isRejected || isRequired ? "fas fa-exclamation-circle" : isPending ? "fas fa-clock" : "fas fa-check-circle"} tw-mt-1 tw-text-[1.15rem]`} />
      <div className="tw-grid tw-min-w-0 tw-gap-3 min-[760px]:tw-grid-cols-[minmax(0,1fr)_auto] min-[760px]:tw-items-center">
        <div className="tw-min-w-0">
        <strong className="tw-block tw-text-[0.98rem] tw-font-black tw-text-vm-slate-900">
          {isRejected ? "Hồ sơ cần bổ sung" : isRequired ? "Cần hoàn tất hồ sơ" : isPending ? "Hồ sơ đang chờ duyệt" : "Hồ sơ đã sẵn sàng"}
        </strong>
        {isRejected || isRequired || isPending ? (
          <p className="tw-mb-0 tw-mt-1.5 tw-text-[0.84rem] tw-font-semibold tw-leading-6 tw-text-vm-slate-700">
            {isRejected ? "Cập nhật thông tin theo góp ý rồi gửi lại để chờ duyệt." : isRequired ? "Vui lòng bổ sung thông tin để hoàn tất hồ sơ." : "Thông tin đã được gửi và đang chờ người phụ trách duyệt."}
          </p>
        ) : null}
        {isRejected && rejectionNote ? <p className="tw-mb-0 tw-mt-1 tw-text-[0.84rem] tw-font-bold tw-leading-6 tw-text-amber-800">Lý do: {rejectionNote}</p> : null}
        </div>
        {isRejected ? (
          <Button className="tw-min-h-10 tw-whitespace-nowrap tw-font-extrabold" type="button" disabled={saving || resubmitting} loading={resubmitting} onClick={onResubmit}>
            {!resubmitting ? <i className="fas fa-paper-plane" /> : null}
            <span>{resubmitting ? "Đang gửi..." : dirty ? "Lưu và gửi duyệt lại" : "Gửi duyệt lại"}</span>
          </Button>
        ) : isRequired && !isPending ? (
          <Button className="tw-min-h-10 tw-whitespace-nowrap tw-font-extrabold" type="button" disabled={saving || resubmitting} loading={saving} onClick={onComplete}>
            {!saving ? <i className="fas fa-paper-plane" /> : null}
            <span>{saving ? "Đang gửi..." : "Gửi hồ sơ"}</span>
          </Button>
        ) : null}
      </div>
    </section>
  );
}

function StatusPanel({ latestApproval, onChangePassword, profile }: { latestApproval: OnboardingApprovalResponse | null; onChangePassword: () => void; profile: AccountProfileStatusResponse }) {
  const approvalStatus = latestApproval?.request?.approvalRequestStatus ?? approvalStatusValue(profile);
  const approvalLabel = profile.onboardingRequired && !latestApproval ? "Chưa gửi hồ sơ" : statusLabel(approvalStatus);

  return (
    <Card className="tw-w-full tw-min-w-0 tw-rounded-vm-lg [overflow-wrap:anywhere] tw-border tw-border-solid !tw-border-vm-slate-100 tw-p-4 tw-shadow-[0_14px_36px_rgba(15,23,42,0.05)]">
      <h3 className="tw-m-0 tw-text-vm-section-title tw-font-black tw-text-vm-slate-900">Trạng thái hệ thống</h3>

      <div className="tw-mt-4 tw-grid tw-grid-cols-1 tw-gap-3">
        <article className="tw-grid tw-min-h-[74px] tw-grid-cols-[48px_minmax(0,1fr)] tw-items-center tw-gap-3.5 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-p-3">
          <i className="fas fa-user-check tw-inline-flex tw-h-12 tw-w-12 tw-items-center tw-justify-center tw-rounded-vm-lg tw-bg-brand-50 tw-text-[1.2rem] tw-text-vm-primary" />
          <div>
            <span className="tw-text-[0.78rem] tw-font-extrabold tw-text-vm-slate-500">Phê duyệt</span>
            <strong className="tw-mt-1 tw-block tw-text-[0.94rem] tw-font-black tw-text-vm-slate-900">{approvalLabel}</strong>
          </div>
        </article>
        <article className="tw-grid tw-min-h-[74px] tw-grid-cols-[48px_minmax(0,1fr)] tw-items-center tw-gap-3.5 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-p-3">
          <i className="fas fa-user-shield tw-inline-flex tw-h-12 tw-w-12 tw-items-center tw-justify-center tw-rounded-vm-lg tw-bg-brand-50 tw-text-[1.2rem] tw-text-vm-primary" />
          <div>
            <span className="tw-text-[0.78rem] tw-font-extrabold tw-text-vm-slate-500">Tài khoản</span>
            <strong className="tw-mt-1 tw-block tw-text-[0.94rem] tw-font-black tw-text-vm-slate-900">{statusLabel(profile.account?.accountStatus)}</strong>
          </div>
        </article>
        <article className="tw-grid tw-min-h-[74px] tw-grid-cols-[48px_minmax(0,1fr)] tw-items-center tw-gap-3.5 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-p-3">
          <i className="fas fa-id-badge tw-inline-flex tw-h-12 tw-w-12 tw-items-center tw-justify-center tw-rounded-vm-lg tw-bg-brand-50 tw-text-[1.2rem] tw-text-vm-primary" />
          <div>
            <span className="tw-text-[0.78rem] tw-font-extrabold tw-text-vm-slate-500">Hồ sơ</span>
            <strong className="tw-mt-1 tw-block tw-text-[0.94rem] tw-font-black tw-text-vm-slate-900">{statusLabel(profile.profile?.userProfileStatus)}</strong>
          </div>
        </article>
        <article className="tw-grid tw-min-h-[74px] tw-grid-cols-[48px_minmax(0,1fr)] tw-items-center tw-gap-3.5 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-p-3">
          <i className="fas fa-briefcase tw-inline-flex tw-h-12 tw-w-12 tw-items-center tw-justify-center tw-rounded-vm-lg tw-bg-brand-50 tw-text-[1.2rem] tw-text-vm-primary" />
          <div>
            <span className="tw-text-[0.78rem] tw-font-extrabold tw-text-vm-slate-500">Nhân sự</span>
            <strong className="tw-mt-1 tw-block tw-text-[0.94rem] tw-font-black tw-text-vm-slate-900">{statusLabel(profile.employee?.employeeStatus)}</strong>
          </div>
        </article>
      </div>

      <div className="tw-mt-4 tw-border-0 tw-border-t tw-border-solid tw-border-vm-slate-100 tw-pt-4">
        <div className="tw-flex tw-min-w-0 tw-flex-wrap tw-items-center tw-justify-between tw-gap-3">
          <h4 className="tw-m-0 tw-text-[1rem] tw-font-black tw-text-vm-slate-900">Bảo mật đăng nhập</h4>
          <Button className="tw-h-9 tw-flex-shrink-0 tw-whitespace-nowrap tw-px-3.5 tw-text-[0.84rem]" variant="secondary" type="button" onClick={onChangePassword}>
            <i className="fas fa-key" />
            <span>Đổi mật khẩu</span>
          </Button>
        </div>
        <dl className="tw-mt-4 tw-grid tw-w-full tw-min-w-0 tw-grid-cols-[minmax(0,1fr)] tw-gap-3">
          <div className="tw-grid tw-grid-cols-[minmax(86px,0.72fr)_minmax(0,1fr)] tw-items-start tw-gap-3 tw-border-0 tw-border-t tw-border-solid tw-border-vm-slate-100 tw-pt-3">
            <dt className="tw-text-[0.8rem] tw-font-extrabold tw-text-vm-slate-500">Username</dt>
            <dd className="tw-m-0 tw-min-w-0 [overflow-wrap:anywhere] tw-text-[0.88rem] tw-font-extrabold tw-text-vm-slate-900">{profile.account?.username ?? "-"}</dd>
          </div>
          <div className="tw-grid tw-grid-cols-[minmax(86px,0.72fr)_minmax(0,1fr)] tw-items-start tw-gap-3 tw-border-0 tw-border-t tw-border-solid tw-border-vm-slate-100 tw-pt-3">
            <dt className="tw-text-[0.8rem] tw-font-extrabold tw-text-vm-slate-500">Keycloak ID</dt>
            <dd className="tw-m-0 tw-min-w-0 [overflow-wrap:anywhere] tw-text-[0.88rem] tw-font-extrabold tw-text-vm-slate-900">{profile.account?.keycloakUserId ?? "-"}</dd>
          </div>
        </dl>
      </div>

    </Card>
  );
}

export function InternalProfilePage() {
  const { invalidateAndRefreshAccess, user, setUser } = useAuth();
  const { profileInvalidationVersion } = useAccountStateSync();
  const toast = useToast();
  const [searchParams, setSearchParams] = useSearchParams();
  const [profile, setProfile] = useState<AccountProfileStatusResponse>(() => buildFallbackProfile(user));
  const [avatarModeration, setAvatarModeration] = useState<AvatarModerationStatus | null>(null);
  const [latestApproval, setLatestApproval] = useState<OnboardingApprovalResponse | null>(null);
  const [form, setForm] = useState<ProfileFormState>(() => normalizeProfile(buildFallbackProfile(user)));
  const [orgForm, setOrgForm] = useState<OrganizationFormState>(() => normalizeOrganization(buildFallbackProfile(user)));
  const profileBaseline = useRef({ accountId: user?.id, form: normalizeProfile(buildFallbackProfile(user)), org: normalizeOrganization(buildFallbackProfile(user)) });
  const currentDraft = useRef({ form, org: orgForm });
  currentDraft.current = { form, org: orgForm };
  const pendingDraftVersion = useRef<AccountProfileStatusResponse["pendingReview"]>(undefined);
  const hasLoadedProfile = useRef(false);
  const [avatarPreviewUrl, setAvatarPreviewUrl] = useState("");
  const [avatarUploading, setAvatarUploading] = useState(false);
  const avatarInFlight = useRef(false);
  const isPartner = isPartnerAdminProfile(profile);
  const waitingForParkingAssignment = user?.accessState === "ORGANIZATION_ACCESS_REQUIRED"
    && (user.role === "PARKING_MANAGER" || user.role === "EMPLOYEE");
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [resubmitting, setResubmitting] = useState(false);
  const [resending, setResending] = useState(false);
  const [passwordOpen, setPasswordOpen] = useState(() => searchParams.get("action") === "change-password");
  const [notice, setNotice] = useState<string | null>(null);
  // Keep API validation failures visible where the onboarding form is submitted.
  // A failed request must never be presented as an optimistic profile update.
  const [submissionError, setSubmissionError] = useState<string | null>(null);
  const profileFormRef = useRef<HTMLDivElement>(null);
  const missingPartnerFields = useMemo(() => {
    if (!isPartner) return [];
    const missing: string[] = [];
    if (!form.fullName.trim()) missing.push("Họ và tên");
    if (!form.phoneNumber.trim()) missing.push("Số điện thoại");
    if (!form.dateOfBirth) missing.push("Ngày sinh");
    if (!form.gender) missing.push("Giới tính");
    if (!form.identifyCard.trim()) missing.push("CCCD/CMND");
    if (!form.structuredAddress.provinceCode || !form.structuredAddress.wardCode || !form.structuredAddress.addressDetail.trim()) {
      missing.push("Địa chỉ liên hệ cá nhân");
    }
    if (!orgForm.organizationName.trim()) {
      missing.push("Thông tin đơn vị (tên đơn vị)");
    }
    if (!orgForm.organizationCode.trim()) missing.push("Mã đơn vị");
    if (!orgForm.organizationAddress.provinceCode || !orgForm.organizationAddress.wardCode || !orgForm.organizationAddress.addressDetail.trim()) {
      missing.push("Địa chỉ đơn vị");
    }
    return missing;
  }, [isPartner, form, orgForm]);

  async function handleResendVerificationEmail() {
    const email = profile.account?.email;
    if (!email || resending) return;
    setResending(true);
    try {
      const response = await resendVerificationEmail({ email });
      setNotice(response.message || "Đã gửi lại email xác thực.");
    } catch (cause) {
      setNotice(cause instanceof Error ? cause.message : "Không thể gửi lại email xác thực.");
    } finally {
      setResending(false);
    }
  }

  const displayName = form.fullName || profile.profile?.fullName || user?.fullName || "Nguyễn Văn Admin";
  const avatarUrl = avatarPreviewUrl || resolvePublicMediaUrl(profile.profile?.avatarUrl) || resolvePublicMediaUrl(user?.avatarUrl) || DEFAULT_USER_AVATAR_URL;
  const dirty = useMemo(() => JSON.stringify(form) !== JSON.stringify(normalizeProfile(profile))
    || (isPartner && JSON.stringify(orgForm) !== JSON.stringify(normalizeOrganization(profile))), [form, orgForm, isPartner, profile]);
  const currentApprovalStatus = profile.pendingReview ? "PENDING" : latestApproval?.request?.approvalRequestStatus ?? approvalStatusValue(profile);
  const profileReady = !profile.onboardingRequired && currentApprovalStatus !== "PENDING" && currentApprovalStatus !== "REJECTED";
  const pendingReview = currentApprovalStatus === "PENDING" && Boolean(profile.pendingReview?.approvalRequestId || latestApproval?.request?.approvalRequestId);
  const showSaveProfileButton = currentApprovalStatus === "APPROVED" || pendingReview;

  const refreshLatestApproval = async (nextProfile: AccountProfileStatusResponse) => {
    const kind = resolveMyOnboardingKind(nextProfile);
    if (!kind) {
      setLatestApproval(null);
      return;
    }

    try {
      const approval = kind === "partner"
        ? partnerRegistrationAsOnboardingApproval(await fetchMyPartnerRegistration())
        : await fetchMyOnboardingApproval(kind);
      setLatestApproval(approval);
    } catch {
      setLatestApproval(null);
    }
  };

  useEffect(() => {
    let mounted = true;

    getMyAccountProfile()
      .then(async (response) => {
        if (!mounted) return;
        applyProfileResponse(response.data);
        hasLoadedProfile.current = true;
        setNotice(null);
        await refreshLatestApproval(response.data);
      })
      .catch(() => {
        if (!mounted) return;
        const fallback = buildFallbackProfile(user);
        if (!hasLoadedProfile.current) {
          applyProfileResponse(fallback);
          setLatestApproval(null);
        }
        setNotice("Chưa tải được hồ sơ mới nhất. Đang hiển thị thông tin tạm thời.");
      })
      .finally(() => {
        if (mounted) setLoading(false);
      });

    void getMyAvatarModerationStatus().then((response) => {
      if (mounted) setAvatarModeration(response.data);
    }).catch(() => {
      if (mounted) setAvatarModeration(null);
    });

    return () => {
      mounted = false;
    };
  }, [profileInvalidationVersion, setUser, user?.id]);

  useEffect(() => {
    if (searchParams.get("action") === "change-password") {
      setPasswordOpen(true);
    }
  }, [searchParams]);

  const updateField = (name: keyof ProfileFormState, value: string) => {
    setSubmissionError(null);
    setForm((current) => ({ ...current, [name]: value }));
  };

  const applyProfileResponse = (nextProfile: AccountProfileStatusResponse, submitted?: { form: ProfileFormState; org: OrganizationFormState }) => {
    const previous = profileBaseline.current;
    const next = { accountId: nextProfile.account?.accountId, form: normalizeProfile(nextProfile), org: normalizeOrganization(nextProfile) };
    const sameAccount = previous.accountId === next.accountId;
    const hasDraft = JSON.stringify(currentDraft.current) !== JSON.stringify({ form: previous.form, org: previous.org });
    if (!sameAccount || submitted || !hasDraft || !pendingDraftVersion.current) {
      pendingDraftVersion.current = nextProfile.pendingReview;
    }
    setForm((current) => sameAccount ? mergeProfileDraft(current, submitted?.form ?? previous.form, next.form) : next.form);
    setOrgForm((current) => sameAccount ? mergeProfileDraft(current, submitted?.org ?? previous.org, next.org) : next.org);
    profileBaseline.current = next;
    setProfile(nextProfile);
    setUser((currentUser) => currentUser && currentUser.id === nextProfile.account?.accountId ? mergeProfileDetails(currentUser, nextProfile) : currentUser);
  };

  const buildProfilePayload = (): UpdateAccountProfileRequest => ({
      structuredAddress: form.structuredAddress.provinceCode
        && form.structuredAddress.wardCode
        && form.structuredAddress.addressDetail.trim()
        ? form.structuredAddress
        : undefined,
      dateOfBirth: form.dateOfBirth || undefined,
      fullName: form.fullName,
      gender: form.gender || undefined,
      identifyCard: form.identifyCard || undefined,
      phoneNumber: form.phoneNumber,
      ...(isPartner ? {
        organizationCode: orgForm.organizationCode || undefined,
        organizationName: orgForm.organizationName || undefined,
        organizationAddress: orgForm.organizationAddress.provinceCode
          && orgForm.organizationAddress.wardCode
          && orgForm.organizationAddress.addressDetail.trim()
          ? orgForm.organizationAddress
          : undefined,
      } : {}),
  });

  const saveProfileChanges = async () => {
    const submitted = { form, org: orgForm };
    const payload = { ...buildProfilePayload(), ...(pendingReview ? {
      approvalRequestId: pendingDraftVersion.current?.approvalRequestId ?? latestApproval?.request?.approvalRequestId,
      expectedReviewRevision: pendingDraftVersion.current?.reviewRevision ?? latestApproval?.request?.reviewRevision ?? 0,
    } : {}) };
    const hasSubmittedApproval = pendingReview || currentApprovalStatus === "REJECTED";
    const shouldCompleteOnboarding = !hasSubmittedApproval && (profile.onboardingRequired || !profile.profile?.userProfileId);
    const response = shouldCompleteOnboarding
      ? await completeMyAccountProfile(payload)
      : await updateMyAccountProfile(payload);
    applyProfileResponse(response.data, submitted);
    await invalidateAndRefreshAccess(shouldCompleteOnboarding ? "profile-completed" : "profile-updated");
    return {
      profile: response.data,
      shouldCompleteOnboarding
    };
  };

  const handleSave = async () => {
    if (saving || resubmitting || avatarInFlight.current || (pendingReview && !(profile.pendingReview?.approvalRequestId || latestApproval?.request?.approvalRequestId))) return;
    if (!validateProfileSubmission()) return;
    setSaving(true);
    setNotice(null);
    setSubmissionError(null);

    try {
      const result = await saveProfileChanges();
      await refreshLatestApproval(result.profile);
      setNotice(result.shouldCompleteOnboarding ? "Đã gửi hồ sơ để chờ phê duyệt." : pendingReview ? "Đã cập nhật hồ sơ chờ duyệt." : "Đã lưu hồ sơ cá nhân thành công.");
    } catch (cause) {
      setSubmissionError(
        cause instanceof Error
          ? cause.message
          : "Không thể gửi hồ sơ. Vui lòng kiểm tra lại thông tin và thử lại.",
      );
    } finally {
      setSaving(false);
    }
  };

  const handleResubmitApproval = async () => {
    if (saving || resubmitting || avatarInFlight.current || !validateProfileSubmission()) return;
    const kind = resolveMyOnboardingKind(profile);
    if (!kind) {
      setNotice("Tài khoản hiện tại chưa có luồng duyệt lại phù hợp.");
      return;
    }

    setResubmitting(true);
    setNotice(null);
    setSubmissionError(null);

    try {
      let nextProfile = profile;
      if (dirty) {
        const result = await saveProfileChanges();
        nextProfile = result.profile;
      }
      const approval = kind === "partner"
        ? partnerRegistrationAsOnboardingApproval(await resubmitMyPartnerRegistration())
        : await resubmitMyOnboardingApproval(kind);
      await invalidateAndRefreshAccess("onboarding-resubmitted");
      const response = await getMyAccountProfile();
      setLatestApproval(approval);
      applyProfileResponse(response.data);
      void refreshLatestApproval(response.data ?? nextProfile);
      setNotice("Đã gửi lại hồ sơ để chờ phê duyệt.");
    } catch (cause) {
      setSubmissionError(
        cause instanceof Error
          ? cause.message
          : "Không thể gửi lại hồ sơ để duyệt. Vui lòng kiểm tra thông tin và thử lại.",
      );
    } finally {
      setResubmitting(false);
    }
  };

  function validateProfileSubmission() {
    const missing = isPartner ? missingPartnerFields : [
      ...(!form.fullName.trim() ? ["Họ và tên"] : []),
      ...(!form.phoneNumber.trim() ? ["Số điện thoại"] : []),
    ];
    if (missing.length === 0) return true;
    setNotice(null);
    setSubmissionError(`Vui lòng bổ sung: ${missing.join(", ")}.`);
    const fieldByLabel: Record<string, string> = {
      "Họ và tên": "fullName", "Số điện thoại": "phoneNumber", "Ngày sinh": "dateOfBirth",
      "Giới tính": "gender", "CCCD/CMND": "identifyCard", "Địa chỉ liên hệ cá nhân": "structuredAddress",
      "Thông tin đơn vị (tên đơn vị)": "organizationName", "Mã đơn vị": "organizationCode", "Địa chỉ đơn vị": "organizationAddress",
    };
    const target = profileFormRef.current?.querySelector<HTMLElement>(`[data-profile-field="${fieldByLabel[missing[0]]}"]`);
    target?.scrollIntoView({ block: "center", behavior: "smooth" });
    target?.querySelector<HTMLElement>("input, button, select")?.focus({ preventScroll: true });
    return false;
  }

  const handleAvatarChange = async (file: File) => {
    if (avatarInFlight.current) return;
    if (!file.type.startsWith("image/") || file.size > 5 * 1024 * 1024) {
      setSubmissionError("Vui lòng chọn ảnh hợp lệ, không vượt quá 5 MB.");
      return;
    }
    avatarInFlight.current = true;
    setAvatarUploading(true);
    const previewUrl = URL.createObjectURL(file);
    setAvatarPreviewUrl(previewUrl);
    setSubmissionError(null);
    try {
      const response = await uploadMyAccountAvatar(file);
      applyProfileResponse(response.data);
      const moderation = await getMyAvatarModerationStatus().catch(() => null);
      setAvatarModeration(moderation?.data ?? null);
      setNotice(moderation?.data?.approvalStatus === "APPROVED" ? "Ảnh đại diện đã được tự động duyệt." : "Ảnh đại diện đã được gửi duyệt.");
    } catch (cause) {
      setSubmissionError(cause instanceof Error ? cause.message : "Không thể tải ảnh đại diện. Vui lòng thử lại.");
    } finally {
      URL.revokeObjectURL(previewUrl);
      setAvatarPreviewUrl("");
      setAvatarUploading(false);
      avatarInFlight.current = false;
    }
  };

  const handleAvatarDelete = async () => {
    if (avatarInFlight.current) return;
    try {
      const response = await deleteMyAccountAvatar();
      applyProfileResponse(response.data);
      setAvatarModeration(null);
      setNotice("Đã xóa ảnh đại diện.");
    } catch (cause) {
      setSubmissionError(cause instanceof Error ? cause.message : "Không thể xóa ảnh đại diện. Vui lòng thử lại.");
    }
  };

  const closePasswordModal = () => {
    setPasswordOpen(false);
    if (searchParams.get("action")) {
      setSearchParams({});
    }
  };

  const handleChangePassword = () => {
    closePasswordModal();
    setNotice("Yêu cầu đổi mật khẩu đã được ghi nhận.");
  };

  return (
    <div className="content-header tw-px-0 tw-pb-4 tw-pt-3">
      <section className="content tw-pb-8">
        <div className="container-fluid tw-max-w-[1480px]">
          {waitingForParkingAssignment ? (
            <div role="status" className="tw-mb-4 tw-flex tw-items-start tw-gap-3 tw-rounded-vm-md tw-border tw-border-solid tw-border-amber-200 tw-bg-amber-50 tw-px-4 tw-py-3 tw-text-[0.86rem] tw-font-semibold tw-text-amber-800">
              <i className="fas fa-exclamation-circle tw-mt-0.5" aria-hidden="true" />
              <span>Bạn chưa được phân công vào bãi xe. Vui lòng chờ quản trị viên phân công để sử dụng các chức năng.</span>
            </div>
          ) : null}
          <div className="tw-grid tw-min-w-0 tw-grid-cols-[minmax(0,1fr)] tw-gap-4 tw-rounded-vm-lg tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-p-4 tw-shadow-[0_16px_34px_rgba(15,23,42,0.04)]">
            <header className="tw-flex tw-items-center tw-justify-between tw-gap-4 tw-px-1 tw-pb-[0.65rem] tw-pt-[0.3rem] max-[900px]:tw-flex-col max-[900px]:tw-items-stretch">
              <div className="tw-flex tw-flex-wrap tw-items-center tw-gap-3">
                <h2 className="tw-m-0 tw-text-vm-page-title tw-font-extrabold tw-leading-none tw-text-[#111827]">Thông tin tài khoản</h2>
                {profileReady ? (
                  <span className="tw-inline-flex tw-min-h-8 tw-items-center tw-gap-2 tw-rounded-full tw-bg-green-50 tw-px-3 tw-text-[0.82rem] tw-font-extrabold tw-text-green-700">
                    <i className="fas fa-check-circle" />
                    Hồ sơ đã sẵn sàng
                  </span>
                ) : null}
              </div>
              <div className="tw-flex tw-items-center tw-gap-3 max-[900px]:tw-flex-col max-[900px]:tw-items-stretch">
                <Button className="tw-min-h-11 tw-font-extrabold" variant="secondary" disabled={!dirty || saving || resubmitting} type="button" onClick={() => { setForm(normalizeProfile(profile)); setOrgForm(normalizeOrganization(profile)); }}>
                  <i className="fas fa-undo" />
                  <span>Hoàn tác</span>
                </Button>
                {showSaveProfileButton ? (
                  <Button className="tw-min-h-11 tw-font-extrabold" disabled={loading || resubmitting || avatarUploading || (pendingReview && (!dirty || !(profile.pendingReview?.approvalRequestId || latestApproval?.request?.approvalRequestId)))} loading={saving} type="button" onClick={handleSave}>
                    {!saving ? <i className="far fa-save" /> : null}
                    <span>{saving ? "Đang lưu..." : pendingReview ? "Cập nhật hồ sơ chờ duyệt" : "Lưu hồ sơ"}</span>
                  </Button>
                ) : null}
              </div>
            </header>

            {!profileReady ? (
              <ProfileReadinessBanner dirty={dirty} latestApproval={latestApproval} onComplete={handleSave} onResubmit={handleResubmitApproval} profile={profile} resubmitting={resubmitting} saving={saving} />
            ) : null}

            {notice ? (
              <div className="tw-flex tw-min-h-11 tw-items-center tw-gap-3 tw-rounded-vm-md tw-border tw-border-brand-100 tw-bg-brand-50 tw-px-4 tw-text-[0.86rem] tw-font-bold tw-text-blue-900">
                <i className="fas fa-info-circle" />
                <span>{notice}</span>
              </div>
            ) : null}

            {submissionError ? (
              <div className="tw-flex tw-min-h-11 tw-items-start tw-gap-3 tw-rounded-vm-md tw-border tw-border-red-200 tw-bg-red-50 tw-px-4 tw-py-3 tw-text-[0.86rem] tw-font-bold tw-text-red-800" role="alert">
                <i className="fas fa-exclamation-circle tw-mt-0.5" />
                <div>
                  <strong className="tw-block">Không thể gửi hồ sơ</strong>
                  <span className="tw-mt-0.5 tw-block tw-font-semibold">{submissionError}</span>
                </div>
              </div>
            ) : null}

            {isPartner && profile.account?.emailVerified === false ? (
              <div className="tw-flex tw-min-h-11 tw-flex-wrap tw-items-center tw-gap-3 tw-rounded-vm-md tw-border tw-border-solid tw-border-amber-200 tw-bg-amber-50 tw-px-4 tw-py-3 tw-text-[0.86rem] tw-font-bold tw-text-amber-800">
                <i className="fas fa-envelope-open-text" />
                <span className="tw-min-w-0 tw-flex-1">Email chưa được xác minh. Hồ sơ chỉ có thể hoàn tất sau khi xác minh email.</span>
                <Button loading={resending} size="sm" type="button" variant="secondary" onClick={() => void handleResendVerificationEmail()}>Gửi lại email xác thực</Button>
              </div>
            ) : null}

            {isPartner && missingPartnerFields.length > 0 ? (
              <div className="tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-vm-slate-25 tw-p-4">
                <strong className="tw-text-sm tw-font-black tw-text-vm-slate-900">Thiếu thông tin:</strong>
                <ul className="tw-mb-0 tw-mt-2 tw-ml-4 tw-list-disc tw-space-y-1 tw-text-sm tw-text-vm-slate-700">
                  {missingPartnerFields.map((field) => <li key={field}>{field}</li>)}
                </ul>
              </div>
            ) : null}

            <div className="tw-grid tw-grid-cols-[minmax(250px,290px)_minmax(0,1fr)] tw-items-start tw-gap-[0.9rem] max-[900px]:tw-grid-cols-1">
              <div className="tw-grid tw-min-w-0 tw-gap-[0.9rem]">
                <IdentityCard avatarModeration={avatarModeration} avatarUrl={avatarUrl} displayName={displayName} latestApproval={latestApproval} onAvatarChange={handleAvatarChange} onAvatarDelete={handleAvatarDelete} profile={profile} />
                <StatusPanel latestApproval={latestApproval} profile={profile} onChangePassword={() => setPasswordOpen(true)} />
              </div>

              <div ref={profileFormRef} className="tw-grid tw-min-w-0 tw-gap-[0.9rem]">
              <Card className="tw-w-full tw-min-w-0 tw-rounded-vm-lg [overflow-wrap:anywhere] tw-border tw-border-solid !tw-border-vm-slate-100 tw-p-4 tw-shadow-[0_14px_36px_rgba(15,23,42,0.05)]">
                <div className="tw-mb-4 tw-flex tw-items-center tw-justify-between tw-gap-4 max-[900px]:tw-flex-col max-[900px]:tw-items-stretch">
                  <div>
                    <h3 className="tw-m-0 tw-text-vm-section-title tw-font-black tw-text-[#111827]">Hồ sơ cá nhân</h3>
                    <p id="profile-required-hint" className="tw-mb-0 tw-mt-1.5 tw-text-[0.88rem] tw-font-semibold tw-text-vm-slate-500">Các trường có dấu <span className="tw-text-red-600">*</span> là bắt buộc.{isPartner ? " Vui lòng hoàn tất thông tin cá nhân và đơn vị trước khi gửi xét duyệt." : " Họ tên và số điện thoại không được bỏ trống."}</p>
                  </div>
                  <StatusPill tone="blue">{getRoleLabel(user?.role, user?.roleLabel)}</StatusPill>
                </div>

                <div className="tw-grid tw-grid-cols-2 tw-gap-3.5 max-[900px]:tw-grid-cols-1">
                  <Field required label="Họ và tên" name="fullName" value={form.fullName} placeholder="Nhập họ tên" onChange={updateField} />
                  <Field required label="Số điện thoại" name="phoneNumber" type="tel" value={form.phoneNumber} placeholder="Nhập số điện thoại" onChange={updateField} />
                  <label data-profile-field="dateOfBirth" className="tw-grid tw-min-w-0 tw-grid-cols-[minmax(0,1fr)] tw-gap-2">
                    <span className="tw-text-[0.86rem] tw-font-black tw-text-vm-slate-700">Ngày sinh{isPartner ? <RequiredMark /> : null}</span>
                    <DatePicker
                      ariaLabel="Chọn ngày sinh"
                      max={todayApplicationIsoDate()}
                      value={form.dateOfBirth}
                      onChange={(value) => updateField("dateOfBirth", value)}
                    />
                  </label>
                  <label data-profile-field="gender" className="tw-grid tw-min-w-0 tw-grid-cols-[minmax(0,1fr)] tw-gap-2">
                    <span className="tw-text-[0.86rem] tw-font-black tw-text-vm-slate-700">Giới tính{isPartner ? <RequiredMark /> : null}</span>
                    <SelectMenu
                      ariaLabel="Giới tính"
                      clearValue=""
                      value={form.gender}
                      onChange={(value) => updateField("gender", value)}
                      options={[
                        { label: "Chọn giới tính", value: "" },
                        { label: "Nam", value: "Nam" },
                        { label: "Nữ", value: "Nữ" }
                      ]}
                    />
                  </label>
                  <Field required={isPartner} label="CCCD/CMND" name="identifyCard" value={form.identifyCard} placeholder="Nhập mã định danh" onChange={updateField} />
                  <label className="tw-grid tw-min-w-0 tw-grid-cols-[minmax(0,1fr)] tw-gap-2">
                    <span className="tw-text-[0.86rem] tw-font-black tw-text-vm-slate-700">Email đăng nhập</span>
                    <Input className="tw-h-[42px] tw-bg-vm-slate-25 tw-text-[0.95rem] tw-text-vm-slate-500" readOnly value={profile.account?.email ?? ""} />
                  </label>
                  <div data-profile-field="structuredAddress" className="tw-col-span-full tw-grid tw-gap-2">
                    <VietnamAddressPicker
                      label="Địa chỉ liên hệ"
                      required={isPartner}
                      mode="auto"
                      value={form.structuredAddress}
                      onChange={(structuredAddress) => {
                        setSubmissionError(null);
                        setForm((current) => ({ ...current, structuredAddress }));
                      }}
                    />
                    {form.addressDisplay && !form.structuredAddress.provinceCode ? (
                      <span className="tw-text-xs tw-font-semibold tw-text-amber-700">
                        Địa chỉ chưa chuẩn hóa: {form.addressDisplay}. Vui lòng chọn lại theo danh mục địa giới.
                      </span>
                    ) : null}
                  </div>
                </div>
              </Card>

              {isPartner ? (
              <Card className="tw-w-full tw-min-w-0 tw-rounded-vm-lg [overflow-wrap:anywhere] tw-border tw-border-solid !tw-border-vm-slate-100 tw-p-4 tw-shadow-[0_14px_36px_rgba(15,23,42,0.05)]">
                <div className="tw-mb-4 tw-flex tw-items-center tw-justify-between tw-gap-4 max-[900px]:tw-flex-col max-[900px]:tw-items-stretch">
                  <div>
                    <h3 className="tw-m-0 tw-text-vm-section-title tw-font-black tw-text-[#111827]">Thông tin doanh nghiệp</h3>
                    <p className="tw-mb-0 tw-mt-1.5 tw-text-[0.88rem] tw-font-semibold tw-text-vm-slate-500">Thông tin đơn vị dùng để xét duyệt hồ sơ đối tác. Mã đơn vị không thể thay đổi sau khi đăng ký.</p>
                  </div>
                  {profile.partnerApplication?.approvalStatus ? (
                    <StatusPill tone={profile.partnerApplication.approvalStatus === "APPROVED" ? "green" : profile.partnerApplication.approvalStatus === "REJECTED" ? "red" : "blue"}>
                      {profile.partnerApplication.approvalStatus === "APPROVED" ? "Đã phê duyệt" : profile.partnerApplication.approvalStatus === "REJECTED" ? "Bị từ chối" : "Chờ phê duyệt"}
                    </StatusPill>
                  ) : null}
                </div>

                {profile.partnerApplication?.reviewNote ? (
                  <div className="tw-mb-4 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-vm-slate-25 tw-p-3">
                    <strong className="tw-text-sm tw-font-black tw-text-vm-slate-900">Phản hồi của reviewer</strong>
                    <p className="tw-m-0 tw-mt-1 tw-whitespace-pre-wrap tw-text-[0.84rem] tw-leading-6 tw-text-vm-slate-700">{profile.partnerApplication.reviewNote}</p>
                  </div>
                ) : null}

                <div className="tw-grid tw-grid-cols-2 tw-gap-3.5 max-[900px]:tw-grid-cols-1">
                  <label data-profile-field="organizationCode" className="tw-grid tw-min-w-0 tw-grid-cols-[minmax(0,1fr)] tw-gap-2">
                    <span className="tw-text-[0.86rem] tw-font-black tw-text-vm-slate-700">Mã đơn vị<RequiredMark /></span>
                    <Input
                      required
                      aria-label="Mã đơn vị"
                      className="tw-h-[42px] tw-w-full tw-min-w-0 tw-max-w-full tw-text-[0.95rem]"
                      value={orgForm.organizationCode}
                      placeholder="Nhập mã đơn vị"
                      readOnly={!!profile.organization?.organizationCode}
                      onChange={(event) => {
                        setSubmissionError(null);
                        setOrgForm((current) => ({ ...current, organizationCode: event.target.value.toUpperCase() }));
                      }}
                    />
                  </label>
                  <label data-profile-field="organizationName" className="tw-grid tw-min-w-0 tw-grid-cols-[minmax(0,1fr)] tw-gap-2">
                    <span className="tw-text-[0.86rem] tw-font-black tw-text-vm-slate-700">Tên đơn vị<RequiredMark /></span>
                    <Input
                      required
                      aria-label="Tên đơn vị"
                      className="tw-h-[42px] tw-w-full tw-min-w-0 tw-max-w-full tw-text-[0.95rem]"
                      value={orgForm.organizationName}
                      placeholder="Nhập tên đơn vị"
                      onChange={(event) => {
                        setSubmissionError(null);
                        setOrgForm((current) => ({ ...current, organizationName: event.target.value }));
                      }}
                    />
                  </label>
                  <div data-profile-field="organizationAddress" className="tw-col-span-full tw-grid tw-gap-2">
                    <VietnamAddressPicker
                      label="Địa chỉ đơn vị"
                      required
                      mode="auto"
                      value={orgForm.organizationAddress}
                      onChange={(organizationAddress) => {
                        setSubmissionError(null);
                        setOrgForm((current) => ({ ...current, organizationAddress }));
                      }}
                    />
                    {profile.organization?.addressDisplay && !orgForm.organizationAddress.provinceCode ? (
                      <span className="tw-text-xs tw-font-semibold tw-text-amber-700">
                        Địa chỉ chưa chuẩn hóa: {profile.organization.addressDisplay}. Vui lòng chọn lại theo danh mục địa giới.
                      </span>
                    ) : null}
                  </div>
                </div>
              </Card>
              ) : null}
              <section aria-label="Thao tác hồ sơ" className="tw-grid tw-gap-3 tw-rounded-vm-lg tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-p-4">
                {submissionError ? <p role="alert" className="tw-m-0 tw-text-sm tw-font-semibold tw-text-red-700">{submissionError}</p> : null}
                {notice ? <p role="status" className="tw-m-0 tw-text-sm tw-font-semibold tw-text-blue-900">{notice}</p> : null}
                <div className="tw-flex tw-flex-wrap tw-items-center tw-justify-end tw-gap-3 max-[560px]:tw-flex-col max-[560px]:tw-items-stretch">
                  <Button type="button" variant="secondary" disabled={!dirty || saving || resubmitting || avatarUploading} onClick={() => { setForm(normalizeProfile(profile)); setOrgForm(normalizeOrganization(profile)); setSubmissionError(null); }}>
                    <i className="fas fa-undo" aria-hidden="true" />Hoàn tác
                  </Button>
                  <Button type="button" loading={saving || resubmitting} disabled={loading || saving || resubmitting || avatarUploading || (pendingReview && (!dirty || !(profile.pendingReview?.approvalRequestId || latestApproval?.request?.approvalRequestId)))} onClick={currentApprovalStatus === "REJECTED" ? handleResubmitApproval : handleSave}>
                    <i className={profileReady || pendingReview ? "far fa-save" : "fas fa-paper-plane"} aria-hidden="true" />
                    {saving || resubmitting ? "Đang xử lý..." : currentApprovalStatus === "REJECTED" ? "Gửi duyệt lại" : pendingReview ? "Cập nhật hồ sơ chờ duyệt" : profileReady ? "Cập nhật hồ sơ" : "Gửi hồ sơ"}
                  </Button>
                </div>
              </section>
              </div>
            </div>

            <AccountDeletionPanel />
            <ChangePasswordModal open={passwordOpen} onClose={closePasswordModal} onSubmit={handleChangePassword} />
          </div>
        </div>
      </section>
    </div>
  );
}
