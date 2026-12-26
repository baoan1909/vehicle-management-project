import { isApiError } from "@/core/api/apiError";
import { classifyAccessError, type AccessError } from "@/core/auth/accessState";

/** OIDC errors are provider/protocol messages, not text intended for end users. */
export function describeLoginError(error: unknown, stage: "callback" | "redirect" | "session"): AccessError {
  if (isApiError(error)) {
    const apiError = classifyAccessError(error);
    if (apiError) return apiError;
  }
  const details = error && typeof error === "object" ? error as { error?: unknown; message?: unknown } : {};
  const code = typeof details.error === "string" ? details.error : "";
  const message = typeof details.message === "string" ? details.message : "";
  if (error instanceof TypeError || message === "Failed to fetch" || message === "Network Error") {
    return { type: "offline", retryable: true, message: "Không thể kết nối dịch vụ đăng nhập. Vui lòng kiểm tra kết nối mạng và thử lại." };
  }
  if (code === "access_denied" || code === "consent_required") {
    return { type: "forbidden", retryable: true, message: "Yêu cầu đăng nhập chưa được chấp thuận hoặc đã bị hủy. Vui lòng đăng nhập lại." };
  }
  if (["login_required", "interaction_required", "invalid_grant"].includes(code)
    || message === "No matching state found in storage" || message === "No state in response") {
    return { type: "unauthorized", retryable: true, message: "Phiên đăng nhập đã hết hạn hoặc không còn hợp lệ. Vui lòng đăng nhập lại." };
  }
  if (code === "temporarily_unavailable" || code === "server_error") {
    return { type: "server", retryable: true, message: "Dịch vụ đăng nhập đang gặp sự cố. Vui lòng thử lại sau." };
  }
  return {
    type: stage === "redirect" ? "offline" : "invalid-response",
    retryable: true,
    message: stage === "redirect"
      ? "Không thể mở dịch vụ đăng nhập. Vui lòng thử lại."
      : "Không thể xác nhận phiên đăng nhập. Vui lòng đăng nhập lại.",
  };
}
