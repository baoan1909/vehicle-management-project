import { isRouteErrorResponse, useRouteError } from "react-router-dom";
import { isResolvedAccessStatus } from "@/core/auth/accessState";
import { resolvePostLoginPath } from "@/core/auth/landing";
import { useAuth } from "@/core/auth/useAuth";
import { PageStatusScreen } from "@/shared/components/ui/PageStatusScreen";

function useRecoveryDestination() {
  const { accessStatus, user } = useAuth();
  // Unresolved/failed access must never turn a token's role into a portal link.
  const safePath = user && isResolvedAccessStatus(accessStatus) ? resolvePostLoginPath(user) : "/";
  const safeLabel = safePath === "/" ? "Về trang chủ" : safePath === "/login" ? "Đăng nhập" : "Về khu vực của tôi";
  return { safePath, safeLabel };
}

export function NotFoundPage() {
  const destination = useRecoveryDestination();

  return (
    <PageStatusScreen
      code="404"
      title="Không tìm thấy trang"
      description="Đường dẫn không tồn tại hoặc đã được thay đổi. Vui lòng kiểm tra lại địa chỉ."
      {...destination}
    />
  );
}

export function RouteErrorPage() {
  const error = useRouteError();
  const destination = useRecoveryDestination();

  if (isRouteErrorResponse(error) && error.status === 404) return <NotFoundPage />;

  return (
    <PageStatusScreen
      title="Không thể hiển thị trang"
      description="Trang đang gặp sự cố. Bạn có thể tải lại trang hoặc quay về khu vực của mình."
      onReload={() => window.location.reload()}
      {...destination}
    />
  );
}
