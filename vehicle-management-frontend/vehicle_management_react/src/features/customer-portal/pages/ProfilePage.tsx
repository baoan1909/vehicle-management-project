import { useEffect, useMemo, useRef, useState, type ChangeEvent } from "react";
import { Link } from "react-router-dom";
import { mergeProfileDraft } from "@/shared/utils/mergeProfileDraft";
import { isApiError } from "@/core/api/apiError";

import {
  getCustomerPortalLookups,
  getCustomerPortalProfile,
  getMyCustomerVehicles,
  getMySubscriptions,
  updateCustomerPortalProfile,
  type CustomerPortalProfile,
  type CustomerPortalSubscription,
  type CustomerPortalTicketType,
  type CustomerPortalVehicle,
  type CustomerPortalVehicleType,
} from "@/features/customer-portal/api/customerPortalApi";
import { PortalTicketFrame } from "@/features/customer-portal/components/PortalTicketFrame";
import { VehicleVisual } from "@/features/customer-portal/components/VehicleVisual";
import { parsePortalDate } from "@/features/customer-portal/utils/portalDate";
import { requestPasswordReset } from "@/features/auth/api/authApi";
import { useAuth } from "@/core/auth/useAuth";
import { logoutCurrentUser } from "@/core/auth/logout";
import { markAccountDeletionFreshLoginRequired } from "@/core/auth/accountSessionTermination";
import {
  cancelCurrentAccountDeletion,
  getAccountDeletionBlockers,
  getAccountDeletionRemediationPath,
  getCurrentAccountDeletionImpact,
  getCurrentAccountDeletionRequest,
  requestCurrentAccountDeletion,
  type AccountDeletionBlocker,
  type AccountDeletionImpact,
  type AccountDeletionRequest,
} from "@/features/iam/api/accountDeletionApi";
import { completeMyAccountProfile, getMyAvatarModerationStatus, uploadMyAccountAvatar, type AvatarModerationStatus, type UpdateAccountProfileRequest } from "@/features/iam/api/accountProfileApi";
import { AvatarModerationStatusCard } from "@/features/iam/components/AvatarModerationStatusCard";
import { mergeProfileDetails } from "@/features/iam/utils/accountProfileMapper";
import { useAccountStateSync } from "@/features/notifications/context/useAccountStateSync";
import {
  fetchMyOnboardingApproval,
  resubmitMyOnboardingApproval,
  type OnboardingApprovalResponse,
} from "@/features/iam/api/onboardingApprovalApi";
import { Modal } from "@/shared/components/ui/Modal";
import { Button, SelectMenu, VietnamAddressPicker, useToast, type VietnamAddressValue } from "@/components/ui";
import { formatInApplicationTime } from "@/shared/time/applicationTime";
import { UserGuideHelpButton } from "@/features/user-guide/components/UserGuideHelpButton";
import { useUserGuideActivation } from "@/features/user-guide/hooks/useUserGuideActivation";

import { CustomerPortalLayout } from "./PortalShared";

type ProfileForm = {
  addressDisplay: string;
  structuredAddress: VietnamAddressValue;
  dateOfBirth: string;
  fullName: string;
  gender: string;
  identifyCard: string;
  phoneNumber: string;
};

const emptyForm: ProfileForm = {
  addressDisplay: "",
  structuredAddress: { provinceCode: "", districtCode: null, wardCode: "", addressDetail: "" },
  dateOfBirth: "",
  fullName: "",
  gender: "",
  identifyCard: "",
  phoneNumber: "",
};

const requiredProfileLabels = {
  fullName: "Họ và tên", phoneNumber: "Số điện thoại", dateOfBirth: "Ngày sinh",
  gender: "Giới tính", identifyCard: "CMND/CCCD", structuredAddress: "Địa chỉ liên hệ",
} as const;
type ProfileFieldName = keyof typeof requiredProfileLabels;
type ProfileFieldErrors = Partial<Record<ProfileFieldName, string>>;

function RequiredMark() {
  return <span className="tw-ml-1 tw-text-red-600" aria-hidden="true">*</span>;
}

function ProfileFieldError({ field, message }: { field: ProfileFieldName; message?: string }) {
  return message ? <span id={`customer-${field}-error`} role="alert" className="tw-text-sm tw-font-semibold tw-text-red-600">{message}</span> : null;
}

function ProfileField({ field, value, error, type = "text", onChange }: {
  field: Exclude<ProfileFieldName, "structuredAddress" | "gender">; value: string; error?: string;
  type?: string; onChange: (field: Exclude<ProfileFieldName, "structuredAddress">, value: string) => void;
}) {
  return <label data-profile-field={field} className="tw-grid tw-content-start tw-gap-1.5 tw-text-[0.76rem] tw-font-semibold tw-text-[#334a6e]">
    <span>{requiredProfileLabels[field]}<RequiredMark /></span>
    <input required aria-label={requiredProfileLabels[field]} aria-invalid={Boolean(error)} aria-describedby={error ? `customer-${field}-error` : undefined}
      className={`tw-h-9 tw-w-full tw-rounded-md tw-border tw-border-solid tw-px-3 tw-text-[0.86rem] tw-font-semibold tw-text-[#223554] ${error ? "tw-border-red-500" : "tw-border-[#dce4ef]"}`}
      type={type} value={value} onChange={(event) => onChange(field, event.target.value)} />
    <ProfileFieldError field={field} message={error} />
  </label>;
}

function initials(name?: string | null) {
  const words = name?.trim().split(/\s+/).filter(Boolean) ?? [];
  if (words.length === 0) return "KH";
  return words.slice(-2).map((word) => word[0]).join("").toUpperCase();
}

function formatDate(value?: string | null) {
  if (!value) return "--";
  const date = parsePortalDate(value);
  if (!date) return "--";
  return formatInApplicationTime(date, "vi-VN", { day: "2-digit", month: "2-digit", year: "numeric" });
}

function compactCode(value?: string | null) {
  if (!value) return "--";
  return value.length > 18 ? `${value.slice(0, 8)}...${value.slice(-6)}` : value;
}

function formatCountdown(target?: string | null, now = Date.now()) {
  if (!target) return "";
  const remaining = new Date(target).getTime() - now;
  if (!Number.isFinite(remaining) || remaining <= 0) return "Đã đến hạn xử lý";
  const totalMinutes = Math.ceil(remaining / 60_000);
  const days = Math.floor(totalMinutes / 1_440);
  const hours = Math.floor((totalMinutes % 1_440) / 60);
  const minutes = totalMinutes % 60;
  return `${days} ngày ${hours} giờ ${minutes} phút`;
}

function accountStatusLabel(status?: string | null) {
  if (status === "ACTIVE") return "Đang hoạt động";
  if (status === "INACTIVE") return "Ngừng hoạt động";
  if (status === "SUSPENDED") return "Tạm khóa";
  if (status === "LOCKED") return "Đã khóa";
  if (status === "DISABLED") return "Đã vô hiệu hóa";
  if (status === "PENDING") return "Chờ kích hoạt";
  return status ? "Chưa xác định" : "--";
}

function approvalStatusLabel(status?: string | null) {
  if (status === "APPROVED") return "Đã phê duyệt";
  if (status === "PENDING") return "Chờ phê duyệt";
  if (status === "REJECTED") return "Cần bổ sung";
  if (status === "SUSPENDED") return "Tạm ngưng";
  return status ? "Chưa xác định" : "--";
}

function profileStatusLabel(status?: string | null) {
  if (status === "ACTIVE") return "Đã kích hoạt";
  if (status === "INACTIVE") return "Ngừng hoạt động";
  if (status === "SUSPENDED") return "Tạm khóa";
  if (status === "LOCKED") return "Đã khóa";
  if (status === "DISABLED") return "Đã vô hiệu hóa";
  if (status === "PENDING") return "Chờ kích hoạt";
  return status ? "Chưa xác định" : "--";
}

function profileToForm(profile: CustomerPortalProfile): ProfileForm {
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
    gender: ["NAM", "MALE"].includes(profile.profile?.gender?.toUpperCase() ?? "") ? "Nam"
      : ["NỮ", "FEMALE"].includes(profile.profile?.gender?.toUpperCase() ?? "") ? "Nữ"
        : ["KHÁC", "OTHER"].includes(profile.profile?.gender?.toUpperCase() ?? "") ? "Khác" : "",
    identifyCard: profile.profile?.identifyCard ?? "",
    phoneNumber: profile.profile?.phoneNumber ?? "",
  };
}

function buildProfilePayload(form: ProfileForm): UpdateAccountProfileRequest {
  return {
    structuredAddress: form.structuredAddress.provinceCode
      && form.structuredAddress.wardCode
      && form.structuredAddress.addressDetail.trim()
      ? form.structuredAddress
      : undefined,
    dateOfBirth: form.dateOfBirth || undefined,
    fullName: form.fullName.trim() || undefined,
    gender: form.gender.trim() || undefined,
    identifyCard: form.identifyCard.trim() || undefined,
    phoneNumber: form.phoneNumber.trim() || undefined,
  };
}

export function ProfilePage() {
  const toast = useToast();
  const { invalidateAndRefreshAccess, setUser, user } = useAuth();
  const { profileInvalidationVersion } = useAccountStateSync();
  const [profile, setProfile] = useState<CustomerPortalProfile | null>(null);
  const [vehicles, setVehicles] = useState<CustomerPortalVehicle[]>([]);
  const [subscriptions, setSubscriptions] = useState<CustomerPortalSubscription[]>([]);
  const [ticketTypes, setTicketTypes] = useState<CustomerPortalTicketType[]>([]);
  const [vehicleTypes, setVehicleTypes] = useState<CustomerPortalVehicleType[]>([]);
  const [latestApproval, setLatestApproval] = useState<OnboardingApprovalResponse | null>(null);
  const [avatarModeration, setAvatarModeration] = useState<AvatarModerationStatus | null>(null);
  const [form, setForm] = useState<ProfileForm>(emptyForm);
  const profileBaseline = useRef({ accountId: user?.id, form: emptyForm });
  const currentDraft = useRef(form);
  currentDraft.current = form;
  const pendingDraftVersion = useRef<CustomerPortalProfile["pendingReview"]>(undefined);
  const [passwordOpen, setPasswordOpen] = useState(false);
  const [deletionOpen, setDeletionOpen] = useState(false);
  const [deletionRequest, setDeletionRequest] = useState<AccountDeletionRequest | null>(null);
  const [deletionBlockers, setDeletionBlockers] = useState<AccountDeletionBlocker[]>([]);
  const [deletionImpact, setDeletionImpact] = useState<AccountDeletionImpact | null>(null);
  const [confirmNoRefundTermination, setConfirmNoRefundTermination] = useState(false);
  const [deletionSubmitting, setDeletionSubmitting] = useState(false);
  const [countdownNow, setCountdownNow] = useState(Date.now());
  const [passwordSending, setPasswordSending] = useState(false);
  const [passwordError, setPasswordError] = useState("");
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [resubmitting, setResubmitting] = useState(false);
  const [avatarUploading, setAvatarUploading] = useState(false);
  const [avatarPreviewUrl, setAvatarPreviewUrl] = useState("");
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [fieldErrors, setFieldErrors] = useState<ProfileFieldErrors>({});
  const formRef = useRef<HTMLElement>(null);
  const avatarInputRef = useRef<HTMLInputElement>(null);
  const verificationRef = useRef<HTMLElement>(null);

  useEffect(() => {
    let ignore = false;
    const showInitialLoading = profile === null;

    async function loadProfile() {
      if (showInitialLoading) setLoading(true);
      setError("");
      try {
        const nextProfile = await getCustomerPortalProfile();
        if (ignore) return;
        applyProfile(nextProfile);
        if (nextProfile.customer?.customerId) {
          const [nextVehicles, nextSubscriptions, lookups] = await Promise.all([
            getMyCustomerVehicles(),
            getMySubscriptions(),
            getCustomerPortalLookups(),
          ]);
          if (ignore) return;
          setVehicles(nextVehicles);
          setSubscriptions(nextSubscriptions);
          setTicketTypes(lookups.ticketTypes);
          setVehicleTypes(lookups.vehicleTypes);
        }
        try {
          const approval = await fetchMyOnboardingApproval("customer");
          if (!ignore) setLatestApproval(approval);
        } catch {
          if (!ignore) setLatestApproval(null);
        }
        try {
          const moderation = await getMyAvatarModerationStatus();
          if (!ignore) setAvatarModeration(moderation.data);
        } catch {
          if (!ignore) setAvatarModeration(null);
        }
        if (nextProfile.account?.permissionCodes?.includes("ACCOUNT_DELETION_READ_SELF")) {
          try {
            const currentDeletion = await getCurrentAccountDeletionRequest();
            if (!ignore) {
              setDeletionRequest(currentDeletion);
              if (!currentDeletion && sessionStorage.getItem("vm_account_deletion_requested") === "1") {
                sessionStorage.removeItem("vm_account_deletion_requested");
                setNotice("Yêu cầu xóa tài khoản đã được tự động hủy khi bạn đăng nhập lại.");
              }
            }
          } catch {
            if (!ignore) setDeletionRequest(null);
          }
        }
      } catch (requestError) {
        if (!ignore) setError(requestError instanceof Error ? requestError.message : "Không thể tải hồ sơ khách hàng.");
      } finally {
        if (!ignore && showInitialLoading) setLoading(false);
      }
    }

    void loadProfile();
    return () => {
      ignore = true;
    };
  }, [profileInvalidationVersion, setUser]);

  useEffect(() => {
    if (!deletionRequest?.scheduledDeletionAt) return undefined;
    const timer = window.setInterval(() => setCountdownNow(Date.now()), 60_000);
    return () => window.clearInterval(timer);
  }, [deletionRequest?.scheduledDeletionAt]);

  const displayName = form.fullName || profile?.account?.username || "Khách hàng";
  const avatarUrl = profile?.profile?.avatarUrl?.trim();
  const avatarApprovalStatus = avatarModeration?.approvalStatus;
  const avatarApproved = avatarApprovalStatus === "APPROVED" || (!avatarModeration && Boolean(avatarUrl));
  const email = profile?.account?.email ?? "--";
  const customerCode = profile?.customer?.customerCode ?? "--";
  const displayCustomerCode = compactCode(customerCode);
  const customerStatus = profile?.customer?.customerStatus ?? "--";
  // The customer record is updated atomically by the approval workflow, while the
  // latest request is informational and can be stale after a resubmission.
  const customerApprovalStatus = profile?.customer?.customerApprovalStatus;
  const approvalStatus = customerApprovalStatus ?? "--";
  const accountStatus = profile?.account?.accountStatus ?? "--";
  const isOnboardingRequired = Boolean(profile?.onboardingRequired || (profile && !profile.profile?.userProfileId));
  const profileStatus = profile?.profile?.userProfileStatus ?? "--";
  const isApproved = approvalStatus === "APPROVED";
  const formChanged = useMemo(() => {
    if (!profile) return false;
    return JSON.stringify(form) !== JSON.stringify(profileToForm(profile));
  }, [form, profile]);
  const approvalRequestStatus = latestApproval?.request?.approvalRequestStatus;
  const effectiveApprovalStatus = customerApprovalStatus ?? approvalRequestStatus;
  const isPending = effectiveApprovalStatus === "PENDING" && Boolean(profile?.pendingReview?.approvalRequestId || latestApproval?.request?.approvalRequestId);
  const isRejected = effectiveApprovalStatus === "REJECTED";
  const rejectionNote = latestApproval?.request?.note?.trim();
  const saveButtonDisabled = saving || resubmitting || avatarUploading || !profile || (isPending && !(profile.pendingReview?.approvalRequestId || latestApproval?.request?.approvalRequestId)) || (!isRejected && (!isOnboardingRequired || isPending) && !formChanged);
  const canRequestDeletion = profile?.account?.permissionCodes?.includes("ACCOUNT_DELETION_REQUEST_SELF") ?? false;
  const canCancelDeletion = profile?.account?.permissionCodes?.includes("ACCOUNT_DELETION_CANCEL_SELF") ?? false;
  const deletionCountdown = formatCountdown(deletionRequest?.scheduledDeletionAt, countdownNow);
  const saveButtonLabel = saving || resubmitting ? "Đang xử lý..." : isRejected ? "Gửi duyệt lại" : isOnboardingRequired && !isPending ? "Gửi hồ sơ" : "Cập nhật hồ sơ";
  const activeSubscription = subscriptions.find((subscription) => subscription.status === "ACTIVE");
  const ticketEndDate = parsePortalDate(activeSubscription?.effectiveTo);
  const ticketDaysRemaining = ticketEndDate ? Math.max(0, Math.ceil((ticketEndDate.getTime() - Date.now()) / 86_400_000)) : null;
  const pendingSubscriptionCount = subscriptions.filter((subscription) => subscription.status.startsWith("PENDING")).length;
  const defaultVehicle = vehicles.find((vehicle) => vehicle.isDefault);
  const vehicleTypeById = useMemo(() => new Map(vehicleTypes.map((type) => [type.vehicleTypeId, type])), [vehicleTypes]);
  const defaultVehicleTypeName = defaultVehicle?.vehicleTypeId ? vehicleTypeById.get(defaultVehicle.vehicleTypeId)?.name : undefined;
  const ticketName = activeSubscription ? ticketTypes.find((item) => item.ticketTypeId === activeSubscription.ticketTypeId)?.name ?? "Vé tháng CoParking" : "Chưa có vé tháng";
  const panelClass = "tw-overflow-hidden tw-rounded-xl tw-border tw-border-solid tw-border-[#e0e8f3] tw-bg-white tw-p-3.5 tw-shadow-[0_4px_12px_rgba(15,23,42,0.04)]";
  const panelTitleClass = "tw-m-0 tw-mb-2 tw-flex tw-items-center tw-gap-3 tw-text-base tw-font-bold tw-text-[#14213d] [&>i]:tw-text-[#0d62de]";
  const profileGuideAutoEnabled = !loading
    && profile?.account?.roleCode === "CUSTOMER"
    && Boolean(profile)
    && (isOnboardingRequired || effectiveApprovalStatus === "REJECTED");

  useUserGuideActivation("CUSTOMER_PROFILE_ONBOARDING", profileGuideAutoEnabled);

  useEffect(() => {
    const verification = verificationRef.current;
    if (!verification) return;
    verification.dataset.userGuideAnchor = "CUSTOMER.PROFILE.VERIFICATION";
    const heading = verification.querySelector<HTMLElement>("h2");
    if (heading) {
      if (isRejected) delete heading.dataset.userGuideAnchor;
      else heading.dataset.userGuideAnchor = "CUSTOMER.PROFILE.RESUBMIT";
    }
  }, [isRejected, profile]);

  const applyProfile = (nextProfile: CustomerPortalProfile, submitted?: ProfileForm) => {
    const previous = profileBaseline.current;
    const next = { accountId: nextProfile.account?.accountId, form: profileToForm(nextProfile) };
    const hasDraft = JSON.stringify(currentDraft.current) !== JSON.stringify(previous.form);
    if (previous.accountId !== next.accountId || submitted || !hasDraft || !pendingDraftVersion.current) {
      pendingDraftVersion.current = nextProfile.pendingReview;
    }
    setForm((current) => previous.accountId === next.accountId ? mergeProfileDraft(current, submitted ?? previous.form, next.form) : next.form);
    profileBaseline.current = next;
    setProfile(nextProfile);
    setUser((currentUser) => (currentUser && currentUser.id === nextProfile.account?.accountId ? mergeProfileDetails(currentUser, nextProfile) : currentUser));
  };

  const handleAvatarChange = async (event: ChangeEvent<HTMLInputElement>) => {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file) return;
    if (!file.type.startsWith("image/")) {
      toast.error("Vui lòng chọn tệp hình ảnh hợp lệ.", "Không thể tải ảnh đại diện");
      return;
    }
    if (file.size > 5 * 1024 * 1024) {
      toast.error("Ảnh đại diện không được vượt quá 5 MB.", "Không thể tải ảnh đại diện");
      return;
    }

    const previewUrl = URL.createObjectURL(file);
    setAvatarPreviewUrl(previewUrl);
    setAvatarUploading(true);
    setError("");
    setNotice("");
    try {
      const response = await uploadMyAccountAvatar(file);
      // Updating the avatar must preserve any unsaved personal information.
      applyProfile(response.data);
      const moderation = await getMyAvatarModerationStatus();
      setAvatarModeration(moderation.data);
      toast.success(moderation.data?.approvalStatus === "APPROVED" ? "Ảnh đại diện đã được tự động duyệt." : "Ảnh đại diện đã được gửi duyệt.", "Thành công");
    } catch (requestError) {
      toast.error(requestError instanceof Error ? requestError.message : "Không thể cập nhật ảnh đại diện.", "Không thể tải ảnh đại diện");
    } finally {
      URL.revokeObjectURL(previewUrl);
      setAvatarPreviewUrl("");
      setAvatarUploading(false);
    }
  };

  const saveProfileChanges = async () => {
    const submitted = form;
    const payload = { ...buildProfilePayload(form), ...(isPending ? {
      approvalRequestId: pendingDraftVersion.current?.approvalRequestId ?? latestApproval?.request?.approvalRequestId,
      expectedReviewRevision: pendingDraftVersion.current?.reviewRevision ?? latestApproval?.request?.reviewRevision ?? 0,
    } : {}) };
    const shouldCompleteOnboarding = !isPending && !isRejected && Boolean(profile?.onboardingRequired || !profile?.profile?.userProfileId);
    const updatedProfile = shouldCompleteOnboarding
      ? (await completeMyAccountProfile(payload)).data
      : await updateCustomerPortalProfile(payload);
    applyProfile(updatedProfile, submitted);
    await invalidateAndRefreshAccess(shouldCompleteOnboarding ? "profile-completed" : "profile-updated");
    return {
      profile: updatedProfile,
      shouldCompleteOnboarding,
    };
  };

  function clearFieldError(field: ProfileFieldName) {
    setFieldErrors((current) => { const next = { ...current }; delete next[field]; return next; });
  }

  function updateField(field: Exclude<ProfileFieldName, "structuredAddress">, value: string) {
    clearFieldError(field);
    setForm((current) => ({ ...current, [field]: value }));
  }

  function showProfileError(message: string, errors: ProfileFieldErrors) {
    setError("");
    setNotice("");
    setFieldErrors(errors);
    toast.error(message, "Không thể gửi hồ sơ");
    const target = formRef.current?.querySelector<HTMLElement>(`[data-profile-field="${Object.keys(errors)[0]}"]`);
    target?.scrollIntoView({ behavior: "smooth", block: "center" });
    target?.querySelector<HTMLElement>("input, button, select")?.focus({ preventScroll: true });
  }

  function validateProfileSubmission() {
    const errors: ProfileFieldErrors = {};
    for (const [field, label] of Object.entries(requiredProfileLabels)) {
      const name = field as ProfileFieldName;
      const missing = name === "structuredAddress"
        ? !form.structuredAddress.provinceCode || !form.structuredAddress.wardCode || !form.structuredAddress.addressDetail.trim()
        : !form[name].trim();
      if (missing) errors[name] = `Vui lòng bổ sung ${label.toLocaleLowerCase("vi-VN")}.`;
    }
    if (!errors.phoneNumber && (!/^\+?\d+$/.test(form.phoneNumber.trim()) || form.phoneNumber.trim().length > 20)) {
      errors.phoneNumber = "Số điện thoại chỉ được gồm chữ số, có thể bắt đầu bằng + và tối đa 20 ký tự.";
    }
    if (!errors.identifyCard && (!/^[a-zA-Z0-9]+$/.test(form.identifyCard.trim()) || form.identifyCard.trim().length > 50)) {
      errors.identifyCard = "CMND/CCCD chỉ được gồm chữ cái, chữ số và tối đa 50 ký tự.";
    }
    if (Object.keys(errors).length) {
      showProfileError(Object.values(errors).join(" "), errors);
      return false;
    }
    setFieldErrors({});
    return true;
  }

  function reportProfileError(cause: unknown) {
    const message = cause instanceof Error ? cause.message : "Không thể gửi hồ sơ. Vui lòng thử lại.";
    const data = isApiError(cause) && cause.data && typeof cause.data === "object" ? cause.data : null;
    const field = data && "field" in data ? data.field : null;
    showProfileError(message, typeof field === "string" && Object.hasOwn(requiredProfileLabels, field) ? { [field]: message } : {});
  }

  const handleSave = async () => {
    if (saveButtonDisabled || !validateProfileSubmission()) return;
    setSaving(true);
    setError("");
    setNotice("");
    try {
      const result = await saveProfileChanges();
      if (result.shouldCompleteOnboarding || isPending) {
        try {
          const approval = await fetchMyOnboardingApproval("customer");
          setLatestApproval(approval);
        } catch {
          setLatestApproval(null);
        }
      }
      toast.success(result.shouldCompleteOnboarding ? "Đã gửi hồ sơ để chờ duyệt." : isPending ? "Đã cập nhật hồ sơ chờ duyệt." : "Đã cập nhật hồ sơ.", "Thành công");
    } catch (requestError) {
      reportProfileError(requestError);
    } finally {
      setSaving(false);
    }
  };

  const handleResubmitApproval = async () => {
    if (saving || resubmitting || avatarUploading || !profile || !validateProfileSubmission()) return;
    setResubmitting(true);
    setError("");
    setNotice("");
    try {
      if (formChanged) {
        await saveProfileChanges();
      }
      const approval = await resubmitMyOnboardingApproval("customer");
      await invalidateAndRefreshAccess("onboarding-resubmitted");
      const nextProfile = await getCustomerPortalProfile();
      setLatestApproval(approval);
      applyProfile(nextProfile);
      toast.success("Đã gửi lại hồ sơ để chờ duyệt.", "Thành công");
    } catch (requestError) {
      reportProfileError(requestError);
    } finally {
      setResubmitting(false);
    }
  };

  const closePasswordModal = () => {
    setPasswordOpen(false);
    setPasswordError("");
  };

  const handleSendPasswordReset = async () => {
    if (!profile?.account?.email) {
      setPasswordError("Tài khoản hiện tại chưa có email để gửi liên kết đổi mật khẩu.");
      return;
    }

    setPasswordSending(true);
    setPasswordError("");
    try {
      await requestPasswordReset({ email: profile.account.email });
      closePasswordModal();
      setNotice("Đã gửi liên kết đổi mật khẩu đến email đăng nhập.");
    } catch (requestError) {
      setPasswordError(requestError instanceof Error ? requestError.message : "Không thể gửi liên kết đổi mật khẩu.");
    } finally {
      setPasswordSending(false);
    }
  };

  const handleRequestDeletion = async () => {
    setDeletionSubmitting(true);
    setError("");
    setDeletionBlockers([]);
    try {
      const created = await requestCurrentAccountDeletion(false, confirmNoRefundTermination);
      setDeletionRequest(created);
      setDeletionOpen(false);
      sessionStorage.setItem("vm_account_deletion_requested", "1");
      markAccountDeletionFreshLoginRequired();
      logoutCurrentUser(setUser);
    } catch (requestError) {
      const blockers = getAccountDeletionBlockers(requestError);
      setDeletionBlockers(blockers);
      if (blockers.length === 0) {
        setError(requestError instanceof Error ? requestError.message : "Không thể tạo yêu cầu xóa tài khoản.");
      }
    } finally {
      setDeletionSubmitting(false);
    }
  };

  const openDeletionImpact = async () => {
    setDeletionSubmitting(true);
    setDeletionBlockers([]);
    try {
      const impact = await getCurrentAccountDeletionImpact();
      setDeletionImpact(impact);
      setConfirmNoRefundTermination(false);
      setDeletionBlockers([...(impact.accountBlockers ?? []), ...(impact.organizationBlockers ?? [])]);
      setDeletionOpen(true);
    } catch (impactError) {
      setError(impactError instanceof Error ? impactError.message : "Không thể phân tích tác động xóa tài khoản.");
    } finally {
      setDeletionSubmitting(false);
    }
  };

  const handleCancelDeletion = async () => {
    setDeletionSubmitting(true);
    setError("");
    try {
      const cancelled = await cancelCurrentAccountDeletion("ACCOUNT_OWNER_CANCELLED_FROM_PROFILE");
      setDeletionRequest(cancelled.status === "CANCELLED" ? null : cancelled);
      setNotice("Đã hủy yêu cầu xóa tài khoản.");
    } catch (requestError) {
      setError(requestError instanceof Error ? requestError.message : "Không thể hủy yêu cầu xóa tài khoản.");
    } finally {
      setDeletionSubmitting(false);
    }
  };

  return (
    <CustomerPortalLayout>
      {error ? <div className="vm-info-note tw-bg-red-50 tw-text-red-600"><i className="fas fa-exclamation-circle" /> {error}</div> : null}
      {notice ? <div className="vm-info-note tw-bg-green-50 tw-text-green-700"><i className="fas fa-check-circle" /> {notice}</div> : null}
      {isRejected ? (
        <div className="vm-info-note tw-items-start tw-justify-between tw-gap-4 tw-bg-amber-50 tw-text-amber-800">
          <div className="tw-flex tw-min-w-0 tw-gap-3">
            <i className="fas fa-exclamation-circle tw-mt-1" />
            <div>
              <strong className="tw-block tw-text-vm-slate-900">Hồ sơ cần bổ sung</strong>
              <span className="tw-mt-1 tw-block">Cập nhật thông tin theo góp ý rồi gửi lại để chờ duyệt.</span>
              {rejectionNote ? <span className="tw-mt-1 tw-block tw-font-semibold">Lý do: {rejectionNote}</span> : null}
            </div>
          </div>

        </div>
      ) : null}

      <section data-user-guide-anchor="CUSTOMER.PROFILE.SUMMARY" aria-label="Thông tin hồ sơ" className="tw-relative tw-isolate tw-overflow-hidden tw-rounded-[10px] tw-border tw-border-solid tw-border-[#28416b] tw-bg-[#03143b] tw-px-7 tw-py-4 tw-text-white tw-shadow-sm max-[1100px]:tw-px-5">
        <div aria-hidden="true" className="tw-pointer-events-none tw-absolute tw-inset-y-0 tw-left-[37%] tw-right-[23%] tw-overflow-hidden max-[1000px]:tw-left-[32%] max-[760px]:tw-left-0 max-[760px]:tw-right-0 max-[760px]:tw-opacity-30">
          <img alt="" className="tw-h-full tw-w-full tw-object-cover tw-object-center [transform:scale(1.18)] [mask-image:linear-gradient(90deg,transparent,black_12%,black_88%,transparent)]" src="/assets/customer/portal/profile-parking-banner-v1.png" />
        </div>
        <div className="vm-profile-hero-grid tw-relative tw-grid tw-grid-cols-[132px_minmax(0,1fr)_280px] tw-items-center tw-gap-7 max-[1100px]:tw-grid-cols-[112px_minmax(0,1fr)_256px] max-[1100px]:tw-gap-5 max-[760px]:tw-grid-cols-[88px_minmax(0,1fr)] max-[760px]:tw-gap-4">
          <input ref={avatarInputRef} className="tw-sr-only" accept="image/png,image/jpeg,image/webp" type="file" onChange={handleAvatarChange} />
          <button
            data-user-guide-anchor="CUSTOMER.PROFILE.AVATAR"
            aria-label={avatarUploading ? "Đang cập nhật ảnh đại diện" : "Đổi ảnh đại diện"}
            className="vm-profile-hero-avatar tw-relative tw-grid tw-h-[132px] tw-w-[132px] tw-place-items-center tw-overflow-hidden tw-rounded-full tw-border-[3px] tw-border-solid tw-border-white/95 tw-bg-[#dceafe] tw-p-0 tw-text-3xl tw-font-bold tw-text-[#0759d8] tw-shadow-lg focus-visible:tw-outline focus-visible:tw-outline-2 focus-visible:tw-outline-offset-4 focus-visible:tw-outline-white disabled:tw-cursor-wait max-[1100px]:tw-h-[112px] max-[1100px]:tw-w-[112px] max-[760px]:tw-h-[88px] max-[760px]:tw-w-[88px]"
            disabled={avatarUploading || saving || resubmitting || loading || !profile}
            title="Đổi ảnh đại diện"
            type="button"
            onClick={() => avatarInputRef.current?.click()}
          >
            {avatarPreviewUrl || avatarUrl ? <img alt="Ảnh đại diện" className="tw-h-full tw-w-full tw-object-cover" src={avatarPreviewUrl || avatarUrl} /> : initials(displayName)}
          </button>
          <div data-user-guide-anchor="CUSTOMER.PROFILE.IDENTITY" className="vm-profile-hero-identity tw-min-w-0 tw-self-center">
            <div className="tw-flex tw-flex-wrap tw-items-center tw-gap-x-4 tw-gap-y-2">
              <h1 className="tw-m-0 !tw-font-[Cambria,Georgia,serif] tw-text-[1.5rem] tw-font-bold tw-leading-tight tw-text-white">{loading ? "Đang tải..." : displayName}</h1>
              <span className="tw-inline-flex tw-items-center tw-gap-1.5 tw-rounded-lg tw-border tw-border-solid tw-border-[#a99359]/60 tw-bg-[#243347]/80 tw-px-3 tw-py-1.5 tw-text-[0.72rem] tw-font-medium tw-leading-none tw-text-[#e4c56f]">
                <i aria-hidden="true" className={profile?.customer?.customerType === "VIP" ? "fas fa-crown" : "fas fa-user-check"} />
                {profile?.customer?.customerType === "VIP" ? "Khách hàng VIP" : "Khách hàng"}
              </span>
            </div>
            <div data-user-guide-anchor="CUSTOMER.PROFILE.CONTACT" className="tw-mt-3 tw-grid tw-gap-1.5 tw-text-[0.82rem] tw-font-normal tw-leading-5 tw-text-[#e1e9f8]">
              <span className="tw-flex tw-min-w-0 tw-items-center tw-gap-2.5"><i aria-hidden="true" className="far fa-envelope tw-w-3.5 tw-shrink-0" /><span className="tw-truncate" title={email}>{email}</span></span>
              <span className="tw-flex tw-min-w-0 tw-items-center tw-gap-2.5"><i aria-hidden="true" className="fas fa-phone-alt tw-w-3.5 tw-shrink-0" /><span className="tw-truncate">{form.phoneNumber || "Chưa cập nhật số điện thoại"}</span></span>
              <span data-user-guide-anchor="CUSTOMER.PROFILE.ADDRESS" className="tw-flex tw-min-w-0 tw-items-center tw-gap-2.5"><i aria-hidden="true" className="fas fa-map-marker-alt tw-w-3.5 tw-shrink-0" /><span className="tw-truncate" title={form.addressDisplay}>{form.addressDisplay || "Chưa cập nhật địa chỉ"}</span></span>
            </div>
          </div>
          <div className="vm-profile-hero-meta tw-grid tw-min-h-[120px] tw-grid-cols-[minmax(0,.9fr)_minmax(0,1.1fr)] tw-content-between tw-gap-x-4 tw-gap-y-5 tw-border-0 tw-border-l tw-border-solid tw-border-white/10 tw-pl-5 tw-text-[0.75rem] max-[760px]:tw-col-span-2 max-[760px]:tw-min-h-0 max-[760px]:tw-border-l-0 max-[760px]:tw-border-t max-[760px]:tw-pl-0 max-[760px]:tw-pt-4">
            <div className="tw-col-span-2">
              <span className="tw-block tw-text-[#e1e9f8]">Trạng thái tài khoản</span>
              <strong className={`tw-mt-1.5 tw-flex tw-items-center tw-gap-2 tw-text-[1.1rem] tw-font-semibold ${accountStatus === "ACTIVE" && isApproved ? "tw-text-[#53d38b]" : "tw-text-amber-200"}`}>
                <i aria-hidden="true" className={accountStatus === "ACTIVE" && isApproved ? "far fa-check-circle" : "far fa-clock"} />
                {accountStatus === "ACTIVE" ? (isApproved ? "Đã xác minh" : approvalStatusLabel(effectiveApprovalStatus)) : accountStatusLabel(accountStatus)}
              </strong>
            </div>
            <div className="tw-min-w-0">
              <span className="tw-block tw-text-[#e1e9f8]">Thành viên từ</span>
              <span className="tw-mt-1.5 tw-block tw-text-[0.82rem]">Chưa cập nhật</span>
            </div>
            <div className="tw-min-w-0">
              <span className="tw-block tw-text-[#e1e9f8]">Mã khách hàng</span>
              <span className="tw-mt-1.5 tw-block tw-break-words tw-text-[0.82rem]" title={customerCode}>{displayCustomerCode}</span>
            </div>
          </div>
        </div>
      </section>

      <div className="tw-mt-2 tw-flex tw-items-center tw-px-1">
        <UserGuideHelpButton enabled={!loading && profile?.account?.roleCode === "CUSTOMER"} guideCode="CUSTOMER_PROFILE_ONBOARDING" />
      </div>

      <AvatarModerationStatusCard status={avatarModeration} />

      <section ref={formRef} className={panelClass + " tw-mt-4"}>
        <h2 className={panelTitleClass}><i className="far fa-file-alt" /> Thông tin cá nhân</h2>
        <p className="tw-text-sm tw-text-slate-600">Các trường có dấu <span className="tw-text-red-600">*</span> là bắt buộc. Ảnh đại diện và chữ ký là tùy chọn.</p>
        <div className="tw-grid tw-grid-cols-3 tw-gap-x-6 tw-gap-y-3 [&>label]:tw-min-w-0 max-[640px]:tw-grid-cols-1">
          <ProfileField field="fullName" value={form.fullName} error={fieldErrors.fullName} onChange={updateField} />
          <ProfileField field="phoneNumber" type="tel" value={form.phoneNumber} error={fieldErrors.phoneNumber} onChange={updateField} />
          <ProfileField field="dateOfBirth" type="date" value={form.dateOfBirth} error={fieldErrors.dateOfBirth} onChange={updateField} />
          <label className="tw-grid tw-content-start tw-gap-1.5 tw-text-[0.76rem] tw-font-semibold tw-text-[#334a6e]">Email
            <input readOnly className="tw-h-9 tw-w-full tw-rounded-md tw-border tw-border-solid tw-border-[#dce4ef] tw-bg-slate-50 tw-px-3 tw-text-[0.86rem] tw-text-[#71819a]" value={email} />
          </label>
          <label data-profile-field="gender" className="tw-grid tw-content-start tw-gap-1.5 tw-text-[0.76rem] tw-font-semibold tw-text-[#334a6e]">
            <span>Giới tính<RequiredMark /></span>
            <SelectMenu ariaLabel="Chọn giới tính" options={[{ label: "Chưa chọn", value: "" }, { label: "Nam", value: "Nam" }, { label: "Nữ", value: "Nữ" }, { label: "Khác", value: "Khác" }]} portal searchable={false}
              triggerClassName={"!tw-h-9 !tw-min-h-9 !tw-text-[0.86rem] " + (fieldErrors.gender ? "!tw-border-red-500" : "")}
              value={form.gender} onChange={(value) => updateField("gender", value)} />
            <ProfileFieldError field="gender" message={fieldErrors.gender} />
          </label>
          <ProfileField field="identifyCard" value={form.identifyCard} error={fieldErrors.identifyCard} onChange={updateField} />
          <div data-profile-field="structuredAddress" className="tw-col-span-3 tw-grid tw-gap-2 max-[640px]:tw-col-span-1">
            <VietnamAddressPicker required compact label="Địa chỉ liên hệ" mode="auto" value={form.structuredAddress} onChange={(structuredAddress) => {
              clearFieldError("structuredAddress"); setForm((current) => ({ ...current, structuredAddress }));
            }} />
            <ProfileFieldError field="structuredAddress" message={fieldErrors.structuredAddress} />
            {form.addressDisplay && !form.structuredAddress.provinceCode ? <p className="tw-mt-2 tw-text-xs tw-font-semibold tw-text-amber-700">Địa chỉ chưa chuẩn hóa: {form.addressDisplay}. Vui lòng chọn lại theo danh mục địa giới.</p> : null}
          </div>
        </div>
        <div className="tw-mt-4 tw-grid tw-grid-cols-[minmax(0,1.2fr)_minmax(0,1fr)_auto] tw-items-end tw-gap-6 max-[1100px]:tw-grid-cols-2 max-[640px]:tw-grid-cols-1">
          <div className="tw-min-w-0">
            <span className="tw-block tw-text-[0.76rem] tw-font-semibold tw-text-[#334a6e]">Ảnh đại diện</span>
            <div className="tw-mt-1.5 tw-flex tw-flex-wrap tw-items-center tw-gap-x-6 tw-gap-y-2">
              <p id="profile-avatar-help" className="tw-m-0 tw-text-[0.68rem] tw-leading-4 tw-text-[#71819a]">Định dạng JPG, PNG, WebP.<br />Dung lượng tối đa 5 MB.</p>
              <button
                aria-describedby="profile-avatar-help"
                className="tw-inline-flex tw-min-h-8 tw-shrink-0 tw-items-center tw-justify-center tw-gap-2 tw-rounded-md tw-border tw-border-solid tw-border-[#dce4ef] tw-bg-white tw-px-3 tw-text-[0.76rem] tw-font-semibold tw-text-[#0759d8] hover:tw-bg-blue-50 disabled:tw-cursor-not-allowed disabled:tw-opacity-60"
                disabled={avatarUploading || saving || resubmitting || loading || !profile}
                type="button"
                onClick={() => avatarInputRef.current?.click()}
              >
                <i aria-hidden="true" className={avatarUploading ? "fas fa-spinner fa-spin" : "fas fa-upload"} />
                {avatarUploading ? "Đang tải ảnh..." : "Đổi ảnh"}
              </button>
            </div>
          </div>
          <div className="tw-min-w-0">
            <span className="tw-block tw-text-[0.76rem] tw-font-semibold tw-text-[#334a6e]">Chữ ký (tùy chọn)</span>
            <div className="tw-mt-1.5 tw-flex tw-flex-wrap tw-items-center tw-gap-x-6 tw-gap-y-2">
              <p id="profile-signature-help" className="tw-m-0 tw-text-[0.68rem] tw-leading-4 tw-text-[#71819a]">Định dạng JPG, PNG.<br />Dung lượng tối đa 2 MB.</p>
              <button
                aria-describedby="profile-signature-help"
                className="tw-inline-flex tw-min-h-8 tw-shrink-0 tw-cursor-not-allowed tw-items-center tw-justify-center tw-gap-2 tw-rounded-md tw-border tw-border-solid tw-border-[#dce4ef] tw-bg-slate-50 tw-px-3 tw-text-[0.76rem] tw-font-semibold tw-text-[#71819a]"
                disabled
                title="Chức năng tải chữ ký chưa khả dụng"
                type="button"
              >
                <i aria-hidden="true" className="fas fa-upload" /> Tải lên chữ ký
              </button>
            </div>
          </div>
          <section aria-label="Thao tác hồ sơ" data-user-guide-anchor="CUSTOMER.PROFILE.SAVE" className="tw-col-span-full tw-mt-5 tw-border-0 tw-border-t tw-border-solid tw-border-slate-100 tw-pt-4">
            <div className="tw-mx-auto tw-grid tw-w-full tw-max-w-[520px] tw-grid-cols-2 tw-gap-3">
              <Button className="!tw-h-full tw-min-h-12 tw-w-full tw-min-w-0 tw-whitespace-normal !tw-px-2" variant="secondary" type="button"
                disabled={!profile || saving || resubmitting || avatarUploading || !formChanged} onClick={() => {
                  if (profile) setForm(profileToForm(profile)); setFieldErrors({}); setError(""); setNotice("");
                }}>Hoàn tác</Button>
              <Button className="!tw-h-full tw-min-h-12 tw-w-full tw-min-w-0 tw-whitespace-normal !tw-px-2" type="button"
                data-user-guide-anchor={isRejected ? "CUSTOMER.PROFILE.RESUBMIT" : undefined}
                disabled={saveButtonDisabled} loading={saving || resubmitting} onClick={isRejected ? handleResubmitApproval : handleSave}>{saveButtonLabel}</Button>
            </div>
          </section>
        </div>
      </section>

      <div className="tw-mt-4 tw-grid tw-grid-cols-[minmax(0,1fr)_minmax(0,1.05fr)_minmax(0,1.2fr)] tw-gap-3 max-[900px]:tw-grid-cols-1"><section className={panelClass}><h2 className={panelTitleClass}><i className="far fa-check-circle" /> Trạng thái tài khoản</h2><strong className={`tw-text-[1.05rem] ${isApproved ? "tw-text-[#078553]" : "tw-text-amber-700"}`}><i className="fas fa-check-circle tw-mr-2" />{approvalStatusLabel(approvalStatus)}</strong><p className="tw-mb-2 tw-mt-2 tw-text-[0.76rem] tw-font-semibold tw-text-[#71819a]">{isApproved ? "Hồ sơ khách hàng đã được phê duyệt." : "Theo dõi trạng thái và bổ sung hồ sơ theo yêu cầu."}</p><button className="tw-inline-block tw-rounded-md tw-border tw-border-solid tw-border-[#b8cae4] tw-bg-white tw-px-3 tw-py-1.5 tw-text-[0.78rem] tw-font-semibold tw-text-[#0759d8]" type="button" onClick={() => verificationRef.current?.scrollIntoView({ behavior: "smooth", block: "center" })}>Xem chi tiết xác minh <i className="fas fa-arrow-right tw-ml-2" /></button></section><section className={panelClass}><h2 className={panelTitleClass}><i className="fas fa-lock" /> Bảo mật tài khoản</h2><div className="tw-grid tw-gap-2 tw-text-[0.8rem] tw-font-semibold tw-text-[#334a6e]"><div className="tw-flex tw-items-center tw-justify-between"><span><i className="fas fa-key tw-mr-2 tw-w-4" />Mật khẩu</span><button className="tw-rounded-md tw-border tw-border-solid tw-border-[#b8cae4] tw-bg-white tw-px-3 tw-py-1.5 tw-text-[0.72rem] tw-font-semibold tw-text-[#0759d8]" type="button" onClick={() => setPasswordOpen(true)}>Đổi mật khẩu</button></div><div><i className="fas fa-shield-alt tw-mr-2 tw-w-4" />Trạng thái tài khoản <span className="tw-float-right">{accountStatusLabel(accountStatus)}</span></div><div className="tw-text-xs tw-leading-5 tw-text-slate-500">Liên kết đổi mật khẩu được gửi tới email đăng nhập của bạn.</div></div></section><section className={panelClass}>
        <h2 className={panelTitleClass}><i className="fas fa-chart-bar" /> Thống kê nhanh</h2>
        <div className="tw-grid tw-grid-cols-3 tw-gap-2 tw-py-2">
          <div className="tw-grid tw-grid-cols-[24px_minmax(0,1fr)] tw-content-start tw-gap-x-2 tw-gap-y-1">
            <i className="fas fa-car-side tw-text-xl tw-text-[#1263e9]" />
            <strong className="tw-text-xl tw-font-medium tw-leading-none tw-text-[#243756]">{vehicles.length}</strong>
            <small className="tw-col-start-2 tw-text-[0.68rem] tw-text-[#71819a]">Xe đã đăng ký</small>
          </div>
          <div className="tw-grid tw-grid-cols-[24px_minmax(0,1fr)] tw-content-start tw-gap-x-2 tw-gap-y-1">
            <i className="fas fa-ticket-alt tw-text-xl tw-text-[#1263e9]" />
            <strong className="tw-text-xl tw-font-medium tw-leading-none tw-text-[#243756]">{subscriptions.filter((item) => item.status === "ACTIVE").length}</strong>
            <small className="tw-col-start-2 tw-text-[0.68rem] tw-text-[#71819a]">Vé hoạt động</small>
          </div>
          <div className="tw-grid tw-grid-cols-[24px_minmax(0,1fr)] tw-content-start tw-gap-x-2 tw-gap-y-1">
            <i className="far fa-file-alt tw-text-xl tw-text-[#1263e9]" />
            <strong className="tw-text-xl tw-font-medium tw-leading-none tw-text-[#243756]">{pendingSubscriptionCount}</strong>
            <small className="tw-col-start-2 tw-text-[0.68rem] tw-text-[#71819a]">Yêu cầu chờ</small>
          </div>
        </div>
      </section></div>

      <div className="tw-mt-4 tw-grid tw-grid-cols-[minmax(0,1fr)_minmax(0,1fr)] max-[900px]:tw-grid-cols-1 tw-gap-4"><section ref={verificationRef} className={`${panelClass} tw-scroll-mt-24`}><h2 className={panelTitleClass}><i className="far fa-file-alt" /> Tài liệu xác minh</h2><div className="tw-grid tw-gap-0"><div className="tw-grid tw-grid-cols-[28px_minmax(0,1fr)_auto] tw-items-center tw-gap-3 tw-border-0 tw-border-b tw-border-solid tw-border-[#e8edf4] tw-py-2.5"><i className={avatarApproved ? "fas fa-check-circle tw-text-[#0e73e8]" : "far fa-clock tw-text-amber-600"} /><span><strong className="tw-block tw-text-[0.84rem] tw-text-[#263a5d]">Thông tin cá nhân <em className={`tw-ml-2 tw-not-italic tw-text-[0.68rem] ${avatarApproved ? "tw-text-[#078553]" : "tw-text-amber-700"}`}>{avatarApproved ? "Ảnh đã duyệt" : avatarApprovalStatus === "PENDING" ? "Chờ duyệt ảnh" : avatarApprovalStatus === "REJECTED" ? "Ảnh bị từ chối" : "Chưa có ảnh duyệt"}</em></strong><small className="tw-text-[0.72rem] tw-text-[#71819a]">Họ tên, ngày sinh, số điện thoại</small></span><i className="fas fa-chevron-down tw-text-[#71819a]" /></div><div className="tw-grid tw-grid-cols-[28px_minmax(0,1fr)_auto] tw-items-center tw-gap-3 tw-border-0 tw-border-b tw-border-solid tw-border-[#e8edf4] tw-py-3"><i className={avatarApproved ? "fas fa-check-circle tw-text-[#0e73e8]" : "far fa-clock tw-text-amber-600"} /><span><strong className="tw-block tw-text-[0.84rem] tw-text-[#263a5d]">CMND/CCCD <em className={`tw-ml-2 tw-not-italic tw-text-[0.68rem] ${avatarApproved ? "tw-text-[#078553]" : "tw-text-amber-700"}`}>{avatarApproved ? "Ảnh đã duyệt" : avatarApprovalStatus === "PENDING" ? "Chờ duyệt ảnh" : avatarApprovalStatus === "REJECTED" ? "Ảnh bị từ chối" : "Chưa có ảnh duyệt"}</em></strong><small className="tw-text-[0.72rem] tw-text-[#71819a]">Số CCCD: {form.identifyCard || "--"}</small></span><i className="fas fa-chevron-down tw-text-[#71819a]" /></div><div className="tw-grid tw-grid-cols-[28px_minmax(0,1fr)_auto] tw-items-center tw-gap-3 tw-py-2.5"><i className={avatarApproved ? "fas fa-check-circle tw-text-[#0e73e8]" : "far fa-clock tw-text-amber-600"} /><span><strong className="tw-block tw-text-[0.84rem] tw-text-[#263a5d]">Ảnh chân dung <em className={`tw-ml-2 tw-not-italic tw-text-[0.68rem] ${avatarApproved ? "tw-text-[#078553]" : "tw-text-amber-700"}`}>{avatarApproved ? "Ảnh đã duyệt" : avatarApprovalStatus === "PENDING" ? "Chờ duyệt ảnh" : avatarApprovalStatus === "REJECTED" ? "Ảnh bị từ chối" : "Chưa có ảnh duyệt"}</em></strong><small className="tw-text-[0.72rem] tw-text-[#71819a]">{avatarApprovalStatus === "PENDING" ? "Ảnh mới đang chờ duyệt; ảnh cũ vẫn hiển thị." : avatarApprovalStatus === "REJECTED" ? (avatarModeration?.reviewNote || "Ảnh mới chưa được duyệt.") : avatarUrl ? "Đang hiển thị ảnh đã duyệt." : "Chưa có ảnh đại diện được duyệt."}</small></span><i className="fas fa-chevron-down tw-text-[#71819a]" /></div></div></section>
        <div className="tw-grid tw-content-start tw-gap-2.5">
          <section className={`${panelClass} !tw-px-3 !tw-py-2.5`} aria-label="Xe mặc định">
            <div className="tw-flex tw-items-center tw-justify-between tw-gap-2">
              <h2 className={`${panelTitleClass} !tw-mb-1 !tw-text-[0.88rem]`}><i className="fas fa-car-side" /> Xe mặc định</h2>
              <Link className="tw-mb-1 tw-text-[0.68rem] tw-text-[#0759d8]" to="/customer/vehicles">Quản lý xe</Link>
            </div>
            {defaultVehicle ? (
              <div className="tw-grid tw-grid-cols-[minmax(0,1.2fr)_minmax(0,1fr)] tw-items-center tw-gap-3 max-[540px]:tw-grid-cols-1">
                <div className="tw-grid tw-min-w-0 tw-grid-cols-[112px_minmax(0,1fr)] tw-items-center tw-gap-2 [&>span[role=img]]:tw-h-[58px] [&>span[role=img]]:tw-w-[112px]">
                  <VehicleVisual color={defaultVehicle.color} typeName={defaultVehicleTypeName} />
                  <div className="tw-min-w-0">
                    <strong className="tw-block tw-text-[1rem] tw-leading-5 tw-text-[#1a2945]">{defaultVehicle.licensePlate}</strong>
                    <small className="tw-mt-1 tw-block tw-text-[0.68rem] tw-leading-4 tw-text-[#71819a]">{[defaultVehicle.brand, defaultVehicle.color].filter(Boolean).join(" · ") || "Chưa cập nhật hãng, màu xe"}</small>
                    <span className="tw-mt-1 tw-inline-block tw-rounded-sm tw-border tw-border-solid tw-border-[#ccebd8] tw-bg-[#effaf3] tw-px-1.5 tw-py-0.5 tw-text-[0.58rem] tw-leading-none tw-text-[#17824f]">Mặc định</span>
                  </div>
                </div>
                <dl className="tw-m-0 tw-grid tw-min-w-0 tw-grid-cols-[auto_minmax(0,1fr)] tw-gap-x-3 tw-gap-y-2 tw-border-0 tw-border-l tw-border-solid tw-border-[#e8edf4] tw-pl-3 tw-text-[0.68rem] tw-leading-4 tw-text-[#263a5d] max-[540px]:tw-border-l-0 max-[540px]:tw-pl-0">
                  <dt className="tw-font-normal">Loại xe</dt>
                  <dd className="tw-m-0 tw-text-right">{defaultVehicleTypeName || "Chưa cập nhật"}</dd>
                  <dt className="tw-font-normal">Ngày thêm</dt>
                  <dd className="tw-m-0 tw-text-right">{formatDate(defaultVehicle.createdAt)}</dd>
                </dl>
              </div>
            ) : <p className="tw-m-0 tw-py-4 tw-text-[0.8rem] tw-text-[#71819a]">{loading ? "Đang tải phương tiện..." : "Chưa chọn xe mặc định."}</p>}
          </section>
          <section className={`${panelClass} !tw-px-3 !tw-py-2.5`} aria-label="Vé tháng hiện tại">
            <div className="tw-flex tw-items-center tw-justify-between tw-gap-2">
              <h2 className={`${panelTitleClass} !tw-mb-1.5 !tw-text-[0.88rem]`}><i className="far fa-calendar-alt" /> Vé tháng hiện tại</h2>
              <Link className="tw-mb-1.5 tw-text-[0.68rem] tw-text-[#0759d8]" to="/customer/subscriptions">Xem tất cả</Link>
            </div>
            {activeSubscription ? (
              <>
                <div className="tw-relative tw-isolate tw-text-white">
                  <PortalTicketFrame variant="compact" />
                  <div className="tw-relative tw-grid tw-min-h-[78px] tw-grid-cols-[minmax(0,1.6fr)_minmax(145px,1fr)_minmax(62px,.5fr)] tw-items-center tw-px-5 tw-py-2.5 max-[540px]:tw-grid-cols-[minmax(0,1fr)_80px] max-[540px]:tw-gap-y-3">
                    <div className="tw-min-w-0 tw-pr-3 max-[540px]:tw-col-span-2">
                      <strong className="tw-block tw-text-[0.86rem] tw-font-semibold tw-leading-5 tw-text-[#f1d178]">{ticketName}</strong>
                      <span className="tw-mt-0.5 tw-flex tw-items-center tw-gap-1.5 tw-text-[0.64rem] tw-leading-4 tw-text-[#e0e8f7]"><i aria-hidden="true" className="fas fa-map-marker-alt" /> Chưa cập nhật bãi xe</span>
                      <span className="tw-block tw-text-[0.64rem] tw-leading-4 tw-text-[#e0e8f7]">Chưa cập nhật địa chỉ bãi xe</span>
                    </div>
                    <div className="tw-min-w-0 tw-border-0 tw-border-l tw-border-solid tw-border-white/15 tw-px-3 max-[540px]:tw-border-l-0 max-[540px]:tw-pl-0">
                      <small className="tw-block tw-text-[0.6rem] tw-leading-4 tw-text-[#c7d6ee]">Hiệu lực</small>
                      <span className="tw-mt-1 tw-block tw-text-[0.65rem] tw-leading-4">{formatDate(activeSubscription.effectiveFrom)} – {formatDate(activeSubscription.effectiveTo)}</span>
                    </div>
                    <div className="tw-border-0 tw-border-l tw-border-solid tw-border-white/15 tw-pl-3">
                      <small className="tw-block tw-text-[0.6rem] tw-leading-4 tw-text-[#c7d6ee]">Còn lại</small>
                      <strong className="tw-mt-1 tw-block tw-whitespace-nowrap tw-text-[0.8rem] tw-font-semibold tw-leading-4 tw-text-[#f1d178]">{ticketDaysRemaining === null ? "--" : `${ticketDaysRemaining} ngày`}</strong>
                    </div>
                  </div>
                </div>
                <Link className="tw-mt-1.5 tw-flex tw-items-center tw-justify-center tw-gap-3 tw-text-[0.72rem] tw-text-[#0759d8] hover:tw-no-underline" to={`/customer/subscriptions?subscriptionId=${encodeURIComponent(activeSubscription.subscriptionId)}`}>Gia hạn vé tháng <i aria-hidden="true" className="fas fa-arrow-right tw-text-[0.65rem]" /></Link>
              </>
            ) : <div className="tw-py-3 tw-text-center tw-text-[0.76rem] tw-text-[#71819a]">{loading ? "Đang tải vé tháng..." : "Chưa có vé tháng đang hoạt động."}<Link className="tw-mt-2 tw-block tw-text-[#0759d8]" to="/customer/subscriptions">Đăng ký vé tháng</Link></div>}
          </section>
        </div>
      </div>

      <section className="vm-profile-support-banner tw-mt-4 tw-flex tw-items-center tw-gap-4 tw-rounded-[11px] tw-bg-[linear-gradient(100deg,#051d4d,#072969)] tw-px-6 tw-py-4 tw-text-white"><span className="tw-grid tw-h-[42px] tw-w-[42px] tw-place-items-center tw-rounded-full tw-border tw-border-solid tw-border-[#d7ad5a] tw-text-[#f2cc76]"><i className="fas fa-headset" /></span><div><strong> Cần hỗ trợ?</strong><p className="tw-m-0 tw-mt-0.5 tw-text-[0.78rem] tw-text-[#bccce7]">Chúng tôi luôn sẵn sàng hỗ trợ bạn.</p></div><span className="tw-ml-auto tw-text-[0.78rem] tw-font-semibold tw-text-[#dceaff]"><i className="fas fa-phone-alt tw-mr-2" />Hotline: 1900 1234</span><Link className="tw-rounded-md tw-border tw-border-solid tw-border-[#d7ad5a] tw-px-4 tw-py-2 tw-text-[0.78rem] tw-font-semibold tw-text-[#f5ce7d] hover:tw-no-underline" to="/customer/support">Gửi yêu cầu hỗ trợ</Link></section>

      {canRequestDeletion ? (
        <section className="tw-mt-4 tw-flex tw-items-center tw-gap-4 tw-p-4 max-[640px]:tw-items-start max-[640px]:tw-flex-col">
          <div className="tw-min-w-0">
            <h2 className="tw-m-0 tw-text-base tw-font-bold tw-text-slate-950">Xóa tài khoản</h2>
            <p className="tw-mb-0 tw-mt-1 tw-text-sm tw-leading-6 tw-text-slate-900">
              {deletionRequest
                ? `Tài khoản dự kiến bị xóa lúc ${formatInApplicationTime(deletionRequest.scheduledDeletionAt, "vi-VN", { dateStyle: "short", timeStyle: "short" })} (còn ${deletionCountdown}). Đăng nhập lại bằng phiên mới trước thời điểm này cũng sẽ tự hủy yêu cầu.`
                : "Yêu cầu xóa có thời gian chờ. Hệ thống sẽ đăng xuất mọi phiên ngay sau khi tiếp nhận yêu cầu."}
            </p>
          </div>
          {deletionRequest?.cancellable && canCancelDeletion ? (
            <button className="tw-ml-auto tw-shrink-0 tw-cursor-pointer tw-border-0 tw-bg-transparent tw-p-0 tw-font-semibold tw-text-red-600 hover:tw-underline focus-visible:tw-rounded-sm focus-visible:tw-outline focus-visible:tw-outline-2 focus-visible:tw-outline-offset-4 focus-visible:tw-outline-red-600 disabled:tw-cursor-not-allowed disabled:tw-opacity-60 max-[640px]:tw-ml-0" type="button" disabled={deletionSubmitting} onClick={handleCancelDeletion}>
              {deletionSubmitting ? "Đang hủy..." : "Hủy yêu cầu xóa"}
            </button>
          ) : !deletionRequest ? (
            <button className="tw-ml-auto tw-shrink-0 tw-cursor-pointer tw-border-0 tw-bg-transparent tw-p-0 tw-font-semibold tw-text-red-600 hover:tw-underline focus-visible:tw-rounded-sm focus-visible:tw-outline focus-visible:tw-outline-2 focus-visible:tw-outline-offset-4 focus-visible:tw-outline-red-600 disabled:tw-cursor-not-allowed disabled:tw-opacity-60 max-[640px]:tw-ml-0" type="button" disabled={deletionSubmitting} onClick={openDeletionImpact}>
              {deletionSubmitting ? "Đang phân tích..." : "Yêu cầu xóa tài khoản"}
            </button>
          ) : null}
        </section>
      ) : null}

      <Modal
        open={passwordOpen}
        title="Đổi mật khẩu"
        description="Hệ thống sẽ gửi liên kết đổi mật khẩu đến email đăng nhập của tài khoản."
        width="sm"
        onClose={closePasswordModal}
        actions={
          <div className="vm-password-modal-actions">
            <button className="vm-outline-btn" type="button" onClick={closePasswordModal}>Đóng</button>
            <button type="button" disabled={passwordSending || !profile?.account?.email} onClick={handleSendPasswordReset}>
              {passwordSending ? "Đang gửi..." : "Gửi liên kết"}
            </button>
          </div>
        }
      >
        <div className="vm-password-form">
          {passwordError ? <div className="vm-info-note tw-bg-red-50 tw-text-red-600"><i className="fas fa-exclamation-circle" /> {passwordError}</div> : null}
          <div className="vm-password-reset-card">
            <span><i className="fas fa-envelope-open-text" /></span>
            <div>
              <p>Email nhận liên kết</p>
              <strong>{profile?.account?.email ?? "--"}</strong>
            </div>
          </div>
          <div className="vm-info-note">
            <i className="fas fa-info-circle" /> Sau khi xác nhận, vui lòng kiểm tra email và làm theo hướng dẫn từ hệ thống xác thực.
          </div>
        </div>
      </Modal>
      <Modal
        open={deletionOpen}
        title="Xác nhận yêu cầu xóa tài khoản"
        description="Bạn sẽ bị đăng xuất ngay. Trong thời gian chờ, đăng nhập lại bằng phiên mới sẽ hủy yêu cầu xóa."
        width="sm"
        onClose={() => !deletionSubmitting && setDeletionOpen(false)}
        actions={
          <div className="tw-flex tw-justify-end tw-gap-3">
            <button className="vm-outline-btn" type="button" disabled={deletionSubmitting} onClick={() => setDeletionOpen(false)}>Quay lại</button>
            <button className="tw-rounded-md tw-border-0 tw-bg-red-600 tw-px-4 tw-py-2 tw-font-semibold tw-text-white disabled:tw-opacity-60" type="button" disabled={deletionSubmitting || deletionBlockers.length > 0 || Boolean(deletionImpact?.automaticActions.some((action) => action.code === "TERMINATE_ACTIVE_SUBSCRIPTION") && !confirmNoRefundTermination)} onClick={handleRequestDeletion}>
              {deletionSubmitting ? "Đang gửi..." : "Xác nhận xóa"}
            </button>
          </div>
        }
      >
        <div className="tw-grid tw-gap-3">
          <div className="tw-rounded-lg tw-bg-slate-50 tw-p-4 tw-text-sm tw-leading-6 tw-text-slate-800">
            Dịch vụ chưa sử dụng có thể được tự động hủy sau thời gian chờ. Phí của dịch vụ đã sử dụng và giao dịch đang xử lý vẫn phải được hoàn tất.
          </div>
          {(deletionImpact?.automaticActions.length ?? 0) > 0 ? (
            <div className="tw-rounded-lg tw-border tw-border-solid tw-border-emerald-200 tw-bg-emerald-50 tw-p-4 tw-text-sm tw-text-emerald-900">
              <strong>Sẽ được hệ thống tự động xử lý</strong>
              <ul className="tw-mb-0 tw-mt-2 tw-grid tw-gap-1.5 tw-pl-5">
                {deletionImpact?.automaticActions.map((action) => (
                  <li key={`${action.code}-${action.resourceId ?? action.resourceType}`}>{action.message}</li>
                ))}
              </ul>
            </div>
          ) : null}
          {deletionImpact?.automaticActions.some((action) => action.code === "TERMINATE_ACTIVE_SUBSCRIPTION") ? (
            <label className="tw-flex tw-cursor-pointer tw-items-start tw-gap-3 tw-rounded-lg tw-border tw-border-solid tw-border-red-300 tw-bg-red-50 tw-p-4 tw-text-sm tw-font-semibold tw-leading-6 tw-text-red-900">
              <input
                checked={confirmNoRefundTermination}
                className="tw-peer tw-sr-only"
                type="checkbox"
                onChange={(event) => setConfirmNoRefundTermination(event.target.checked)}
              />
              <span
                aria-hidden="true"
                className="tw-mt-1 tw-grid tw-h-5 tw-w-5 tw-shrink-0 tw-place-items-center tw-rounded-[3px] tw-border tw-border-solid tw-border-red-500 tw-bg-white tw-text-white peer-checked:tw-border-red-600 peer-checked:tw-bg-red-600 peer-focus-visible:tw-outline peer-focus-visible:tw-outline-2 peer-focus-visible:tw-outline-offset-2 peer-focus-visible:tw-outline-red-600"
              >
                {confirmNoRefundTermination ? (
                  <svg className="tw-h-3.5 tw-w-3.5" fill="none" viewBox="0 0 16 16" xmlns="http://www.w3.org/2000/svg">
                    <path d="M3 8.5 6.25 12 13 4.5" stroke="currentColor" strokeLinecap="round" strokeLinejoin="round" strokeWidth="2.25" />
                  </svg>
                ) : null}
              </span>
              <span>Tôi hiểu vé đang hoạt động sẽ bị chấm dứt sau thời gian chờ và tôi đồng ý không nhận hoàn tiền.</span>
            </label>
          ) : null}
          {deletionBlockers.length > 0 ? (
            <div className="tw-rounded-lg tw-border tw-border-solid tw-border-amber-300 tw-bg-amber-50 tw-p-4 tw-text-sm tw-text-amber-900" role="alert">
              <strong className="tw-flex tw-items-center tw-gap-2">
                <i className="fas fa-exclamation-triangle" />
                Chưa thể xóa tài khoản
              </strong>
              <p className="tw-mb-2 tw-mt-1 tw-leading-5">Vui lòng hoàn tất các nghiệp vụ sau rồi thử lại:</p>
              <ul className="tw-m-0 tw-grid tw-gap-1.5 tw-pl-5">
                {deletionBlockers.map((blocker) => (
                  <li className="tw-pl-0.5" key={`${blocker.code}-${blocker.resourceId ?? blocker.resourceType}`}>
                    <div className="tw-flex tw-items-start tw-justify-between tw-gap-3">
                      <span>{blocker.message}</span>
                      {getAccountDeletionRemediationPath(blocker) ? (
                        <Link
                          aria-label={`Xử lý: ${blocker.message}`}
                          className="tw-inline-flex tw-shrink-0 tw-items-center tw-gap-1.5 tw-font-bold tw-text-red-600 hover:tw-text-red-700 hover:tw-no-underline focus-visible:tw-rounded-sm focus-visible:tw-outline focus-visible:tw-outline-2 focus-visible:tw-outline-offset-2 focus-visible:tw-outline-red-600"
                          to={getAccountDeletionRemediationPath(blocker) ?? "#"}
                        >
                          Xử lý
                          <i aria-hidden="true" className="fas fa-arrow-right tw-text-xs" />
                        </Link>
                      ) : null}
                    </div>
                  </li>
                ))}
              </ul>
            </div>
          ) : null}
        </div>
      </Modal>
    </CustomerPortalLayout>
  );
}
