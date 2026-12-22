import { apiClient } from "@/core/api/apiClient";
import { apiEndpoints } from "@/core/api/apiEndpoints";
import type { SupportTicketStatus } from "./supportApi";

export type GuestSupportAdminRequest = {
  requestId: string;
  referenceCode: string;
  categoryId: string;
  title: string;
  content: string;
  email: string | null;
  phone: string | null;
  status: SupportTicketStatus;
  createdAt: string;
  updatedAt: string | null;
};

export type GuestSupportAdminPage = {
  content: GuestSupportAdminRequest[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
};

type ApiResponse<T> = { data: T; success: boolean; message: string };
export type GuestSupportTargetStatus = Extract<SupportTicketStatus, "IN_PROGRESS" | "RESOLVED">;
export function getGuestSupportUnreadCount(signal?: AbortSignal) {
  return apiClient<ApiResponse<{ unreadCount: number }>>(`${apiEndpoints.operations.guestSupportRequests}/unread-count`, { signal, timeoutMs: 15000 });
}
export function markGuestSupportRequestRead(requestId: string, signal?: AbortSignal) {
  return apiClient<ApiResponse<{ unreadCount: number }>>(`${apiEndpoints.operations.guestSupportRequests}/${encodeURIComponent(requestId)}/read`, {
    method: "PUT", signal, timeoutMs: 15000,
  });
}

export function getGuestSupportRequests(filter: { page: number; size: number; keyword?: string; status?: SupportTicketStatus }, signal?: AbortSignal) {
  const query = new URLSearchParams({ page: String(filter.page), size: String(filter.size) });
  if (filter.keyword?.trim()) query.set("keyword", filter.keyword.trim());
  if (filter.status) query.set("status", filter.status);
  return apiClient<ApiResponse<GuestSupportAdminPage>>(`${apiEndpoints.operations.guestSupportRequests}?${query}`, { signal, timeoutMs: 15000 });
}

export function getGuestSupportRequest(requestId: string, signal?: AbortSignal) {
  return apiClient<ApiResponse<GuestSupportAdminRequest>>(`${apiEndpoints.operations.guestSupportRequests}/${encodeURIComponent(requestId)}`, { signal, timeoutMs: 15000 });
}

export function updateGuestSupportRequestStatus(requestId: string, status: GuestSupportTargetStatus, expectedStatus: SupportTicketStatus) {
  return apiClient<ApiResponse<GuestSupportAdminRequest>>(`${apiEndpoints.operations.guestSupportRequests}/${encodeURIComponent(requestId)}/status`, {
    method: "PATCH", body: { status, expectedStatus }, timeoutMs: 15000,
  });
}
