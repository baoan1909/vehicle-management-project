import { getEnumLabel } from "@/shared/utils/enumLabels";
import { useEffect, useRef, useState } from "react";
import { Link, useNavigate, useSearchParams } from "react-router-dom";
import { Button } from "@/components/ui/Button";
import { apiFailure } from "@/core/api/apiFailure";
import { useAuth } from "@/core/auth/useAuth";
import { getTopupOrder, payInvoiceByWallet } from "@/features/billing/api/walletApi";
import { CustomerPortalLayout } from "@/features/customer-portal/pages/PortalShared";
import { hasAnyPermission } from "@/shared/auth/permissions";
import { ApiErrorState, DataState } from "@/shared/components/ui/DataState";

const POLL_INTERVAL_MS = 2_000;
const MAX_POLL_ATTEMPTS = 30;
type ResultPhase = "checking" | "pending" | "success" | "failed" | "unknown" | "missing";

export function WalletTopupResultPage() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const { user } = useAuth();
  const canPayInvoice = hasAnyPermission(user, ["WALLET_PAY_INVOICE_OWN"]);
  const [status, setStatus] = useState("Đang kiểm tra giao dịch nạp tiền...");
  const [phase, setPhase] = useState<ResultPhase>("checking");
  const [requestError, setRequestError] = useState<unknown>(null);
  const [checkVersion, setCheckVersion] = useState(0);
  const paymentStartedRef = useRef<string | null>(null);
  const checkedOrderRef = useRef<{ accountId: string | undefined; orderId: string } | null>(null);

  useEffect(() => {
    setPhase("checking");
    setRequestError(null);
    setStatus("Đang kiểm tra giao dịch nạp tiền...");
    const topupOrderId = searchParams.get("topupOrderId")?.trim()
      || sessionStorage.getItem("wallet-topup-pending-order")
      || (checkedOrderRef.current?.accountId === user?.id ? checkedOrderRef.current?.orderId : null);
    if (!topupOrderId) {
      setStatus("Không tìm thấy đơn nạp tiền để đối chiếu. Vui lòng kiểm tra lịch sử ví.");
      setPhase("missing");
      return;
    }
    checkedOrderRef.current = { accountId: user?.id, orderId: topupOrderId };

    let active = true;
    let timer: number | undefined;
    let attempts = 0;
    const controller = new AbortController();

    async function pollOrder() {
      try {
        const response = await getTopupOrder(topupOrderId!, { signal: controller.signal });
        if (!active) return;
        setRequestError(null);
        const order = response.data;
        if (order.status === "COMPLETED") {
          sessionStorage.removeItem("wallet-topup-pending-order");
          const pendingInvoice = sessionStorage.getItem("wallet-topup-pending-invoice");
          if (!pendingInvoice) {
            setStatus(`Đã nạp ${order.amount.toLocaleString("vi-VN")} ₫ vào ví thành công.`);
            setPhase("success");
            return;
          }
          const attemptKey = `${user?.id}:${topupOrderId}:${pendingInvoice}`;
          if (!canPayInvoice || paymentStartedRef.current === attemptKey) {
            setPhase("unknown");
            setStatus("Ví đã được nạp. Vui lòng kiểm tra lịch sử ví và hóa đơn trước khi tiếp tục thanh toán.");
            return;
          }
          paymentStartedRef.current = attemptKey;
          setStatus("Nạp tiền thành công. Đang tiếp tục thanh toán hóa đơn bằng ví...");
          const keyName = `wallet-payment-idempotency:${pendingInvoice}`;
          const paymentKey = sessionStorage.getItem(keyName) ?? crypto.randomUUID();
          sessionStorage.setItem(keyName, paymentKey);
          try {
            await payInvoiceByWallet(pendingInvoice, paymentKey);
            if (!active) return;
            sessionStorage.removeItem("wallet-topup-pending-invoice");
            sessionStorage.removeItem(keyName);
            navigate("/customer/subscriptions?walletPayment=success", { replace: true });
          } catch {
            if (!active) return;
            setPhase("unknown");
            setStatus("Ví đã được nạp nhưng chưa xác nhận thanh toán hóa đơn. Hãy kiểm tra lịch sử ví và hóa đơn trước khi thanh toán lại.");
          }
          return;
        }
        if (["FAILED", "EXPIRED", "CANCELLED"].includes(order.status)) {
          sessionStorage.removeItem("wallet-topup-pending-order");
          setStatus(`Đơn nạp tiền ở trạng thái ${getEnumLabel("topupStatus", order.status)}. Vui lòng kiểm tra lịch sử ví để đối chiếu số dư.`);
          setPhase("failed");
          return;
        }
        attempts += 1;
        if (attempts >= MAX_POLL_ATTEMPTS) {
          setStatus("VNPAY chưa xác nhận giao dịch. Hãy kiểm tra lịch sử ví trước khi thực hiện giao dịch khác.");
          setPhase("unknown");
          return;
        }
        setPhase("pending");
        setStatus("Đang chờ VNPAY xác nhận giao dịch qua IPN. Vui lòng không thanh toán lại.");
        timer = window.setTimeout(pollOrder, POLL_INTERVAL_MS);
      } catch (error: unknown) {
        if (!active) return;
        attempts += 1;
        setRequestError(error);
        setPhase("unknown");
        setStatus("Chưa xác nhận được kết quả nạp tiền. Không thực hiện lại giao dịch trước khi kiểm tra lịch sử ví.");
        if (apiFailure(error, "").retryable && attempts < MAX_POLL_ATTEMPTS) {
          timer = window.setTimeout(pollOrder, POLL_INTERVAL_MS);
        }
      }
    }
    void pollOrder();
    return () => {
      active = false;
      controller.abort();
      window.clearTimeout(timer);
    };
  }, [canPayInvoice, checkVersion, navigate, searchParams, user?.id]);

  return (
    <CustomerPortalLayout>
      <main className="vm-wallet-topup-result tw-mx-auto tw-grid tw-w-full tw-max-w-xl tw-justify-items-center tw-gap-4 tw-rounded-2xl tw-border tw-border-solid tw-border-slate-100 tw-bg-white tw-p-6 tw-text-center tw-shadow-sm">
        <span className="tw-grid tw-h-16 tw-w-16 tw-place-items-center tw-rounded-full tw-bg-blue-50 tw-text-2xl tw-text-vm-primary" aria-hidden="true"><i className="fas fa-wallet" /></span>
        <h1 className="tw-m-0 tw-text-2xl tw-font-bold tw-text-slate-900">Kết quả nạp tiền</h1>
        <DataState kind={phase === "checking" || phase === "pending" ? "loading" : phase === "success" ? "success" : phase === "missing" ? "empty" : "info"}
          title={phase === "success" ? "Nạp tiền thành công" : phase === "failed" ? "Đơn nạp tiền đã kết thúc" : phase === "missing" ? "Chưa có đơn nạp tiền để kiểm tra" : "Đối chiếu giao dịch nạp tiền"}
          description={status}
          action={phase === "unknown" && !requestError ? <Button size="sm" variant="secondary" onClick={() => setCheckVersion((value) => value + 1)}>Kiểm tra lại trạng thái</Button> : undefined} />
        <ApiErrorState error={requestError} fallback="Không tải được trạng thái nạp tiền. Kết quả giao dịch chưa được xác nhận." onRetry={() => setCheckVersion((value) => value + 1)} retryLabel="Kiểm tra lại trạng thái" />
        <div className="vm-wallet-topup-result-actions tw-flex tw-w-full tw-flex-wrap tw-justify-center tw-gap-3">
          <Link to="/customer/wallet" className="tw-inline-flex tw-min-h-11 tw-items-center tw-justify-center tw-rounded-lg tw-border tw-border-solid tw-border-blue-200 tw-bg-white tw-px-5 tw-font-bold tw-text-blue-700 hover:tw-no-underline">Xem lịch sử ví</Link>
          {(phase === "success" || phase === "failed") && hasAnyPermission(user, ["WALLET_TOP_UP_OWN"]) ? <Link to="/customer/wallet/topup" className="tw-inline-flex tw-min-h-11 tw-items-center tw-justify-center tw-rounded-lg tw-bg-vm-primary tw-px-5 tw-font-bold tw-text-white hover:tw-text-white hover:tw-no-underline">Nạp thêm tiền</Link> : null}
        </div>
      </main>
    </CustomerPortalLayout>
  );
}
