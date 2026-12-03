import { apiClient } from "@/core/api/apiClient";
import { apiEndpoints } from "@/core/api/apiEndpoints";

type ApiResponse<T> = {
  data: T;
  message: string;
  success: boolean;
  timestamp: string;
};

export type PartnerRegistrationStatus = "PENDING" | "APPROVED" | "REJECTED" | "CANCELLED";

export type PartnerRegistrationRequest = {
  email: string;
  fullName: string;
  organizationCode: string;
  organizationName: string;
  password: string;
  phoneNumber: string;
  username: string;
};

export type PartnerRegistrationSubmission = {
  accountId: string;
  accountStatus: "PENDING";
  approvalRequestId: string;
  approvalStatus: "PENDING";
  nextAction: "VERIFY_EMAIL";
};

export type PartnerRegistration = {
  reviewRevision?: number | null;
  updatedAt?: string | null;
  approvalRequestId: string;
  submittedAt: string;
  applicantFullName: string;
  applicantPhoneNumber: string;
  applicantEmail: string;
  note?: string | null;
  organizationCode: string;
  organizationName: string;
  organizationAddressDisplay: string;
  status: PartnerRegistrationStatus;
};

export async function fetchPartnerRegistrations(status?: PartnerRegistrationStatus) {
  const query = status ? `?status=${encodeURIComponent(status)}` : "";
  const response = await apiClient<ApiResponse<PartnerRegistration[]>>(`${apiEndpoints.iam.partnerRegistrations}${query}`);
  return response.data ?? [];
}

export async function submitPartnerRegistration(request: PartnerRegistrationRequest) {
  return apiClient<ApiResponse<PartnerRegistrationSubmission>>(apiEndpoints.public.partnerRegistrations, {
    body: request,
    method: "POST",
    skipAuth: true,
  });
}

export async function reviewPartnerRegistration(
  approvalRequestId: string,
  decision: "approve" | "reject",
  note?: string,
  expectedReviewRevision?: number,
) {
  const response = await apiClient<ApiResponse<PartnerRegistration>>(
    `${apiEndpoints.iam.partnerRegistrations}/${approvalRequestId}/${decision}`,
    {
      body: { note: note?.trim() || null, expectedReviewRevision },
      method: "POST",
    },
  );
  return response.data;
}

export async function fetchMyPartnerRegistration() {
  const response = await apiClient<ApiResponse<PartnerRegistration>>(
    `${apiEndpoints.iam.partnerRegistrations}/me`,
  );
  return response.data;
}

export async function resubmitMyPartnerRegistration() {
  const response = await apiClient<ApiResponse<PartnerRegistration>>(
    `${apiEndpoints.iam.partnerRegistrations}/me/resubmit`,
    { method: "POST" },
  );
  return response.data;
}
