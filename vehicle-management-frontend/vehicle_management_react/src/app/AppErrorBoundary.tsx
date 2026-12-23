import { Component, type ErrorInfo, type PropsWithChildren } from "react";
import { PageStatusScreen } from "@/shared/components/ui/PageStatusScreen";

export class AppErrorBoundary extends Component<PropsWithChildren, { hasError: boolean }> {
  state = { hasError: false };

  static getDerivedStateFromError() {
    return { hasError: true };
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.error("Không thể hiển thị ứng dụng CoParking.", error, info.componentStack);
  }

  render() {
    if (this.state.hasError) {
      return (
        <PageStatusScreen
          title="Không thể hiển thị ứng dụng"
          description="Ứng dụng đang gặp sự cố. Vui lòng tải lại trang hoặc quay về trang chủ."
          onReload={() => window.location.reload()}
        />
      );
    }

    return this.props.children;
  }
}
