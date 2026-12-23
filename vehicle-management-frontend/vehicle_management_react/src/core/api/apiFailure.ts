import { isApiError } from "./apiError";

export function apiFailure(error: unknown, fallback: string) {
  const describe = (message: string) => [fallback, message].filter(Boolean).join(" ");
  if (isApiError(error)) {
    if (error.status === 401) return { title: "Phiên đăng nhập đã hết hạn", description: describe("Vui lòng đăng nhập lại để tiếp tục."), retryable: false };
    if (error.status === 403) return { title: "Không có quyền truy cập", description: describe("Bạn không có quyền thực hiện yêu cầu này. Vui lòng liên hệ quản trị viên nếu cần hỗ trợ."), retryable: false };
    if (error.kind === "network") return { title: "Không thể kết nối máy chủ", description: describe("Vui lòng kiểm tra kết nối mạng rồi thử tải lại dữ liệu."), retryable: true };
    if (error.kind === "timeout") return { title: "Máy chủ phản hồi quá lâu", description: describe("Chưa nhận được kết quả. Bạn có thể thử tải lại dữ liệu."), retryable: true };
    if (error.status === 429) return { title: "Có quá nhiều yêu cầu", description: describe("Vui lòng chờ một lúc trước khi thử tải lại dữ liệu."), retryable: true };
    if (error.kind === "invalid-response" || (error.status ?? 0) >= 500) {
      return { title: "Dịch vụ tạm thời gián đoạn", description: fallback, retryable: true };
    }
    return {
      title: error.status === 404 ? "Không tìm thấy dữ liệu" : error.status === 409 ? "Thông tin đã thay đổi" : "Không thể hoàn tất yêu cầu",
      description: error.message || fallback,
      retryable: false,
    };
  }
  return { title: "Không thể tải dữ liệu", description: fallback, retryable: true };
}

/** A lost response is not evidence that a financial/parking mutation failed. */
export function isUncertainApiResult(error: unknown) {
  return !isApiError(error) || error.kind !== "http" || (error.status ?? 0) >= 500;
}
