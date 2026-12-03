import { useCallback, useEffect, useMemo, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";

import { Badge, Button, Card, DateRangeInput, PaginationFooter, SelectMenu, useToast } from "@/components/ui";
import {
  getInvoiceManagementDetail,
  getInvoiceManagementList,
  getInvoiceManagementSummary,
  type InvoiceManagementDetail,
  type InvoiceManagementFilter,
  type InvoiceManagementItem,
  type InvoiceManagementSummary,
  type InvoiceSource,
  type InvoiceStatus,
  type PaymentMethod,
} from "@/features/billing/api/invoiceManagementApi";
import { cn } from "@/lib/cn";
import { endOfApplicationDayIso, startOfApplicationDayIso, todayApplicationIsoDate } from "@/shared/time/applicationTime";
import { getParkingLots, type ParkingLotApiResponse } from "@/features/parking/api/parkingLotsApi";
import { usePlatformMonitoringScope } from "@/shared/monitoring/PlatformMonitoringScope";
import { useAuth } from "@/core/auth/useAuth";
import { hasAnyPermission } from "@/shared/auth/permissions";
import { createCustomerSupportConversation, shareChatSubscriptionOrder } from "@/features/support/api/chatApi";

const emptySummary: InvoiceManagementSummary = {
  total: 0,
  unpaid: 0,
  paid: 0,
  cancelled: 0,
  refunded: 0,
};

const statusOptions = [
  { label: "Tất cả trạng thái", value: "all" },
  { label: "Chờ thanh toán", value: "UNPAID" },
  { label: "Đã thanh toán", value: "PAID" },
  { label: "Đã hủy", value: "CANCELLED" },
  { label: "Đã hoàn tiền", value: "REFUNDED" },
];

const paymentMethodOptions = [
  { label: "Tất cả hình thức", value: "all" },
  { label: "Tiền mặt", value: "CASH" },
  { label: "VNPay", value: "VNPAY" },
  { label: "Chuyển khoản", value: "BANK_TRANSFER" },
  { label: "Mã QR", value: "QR" },
  { label: "MoMo", value: "MOMO" },
];

const statusMeta: Record<InvoiceStatus, { label: string; tone: "danger" | "neutral" | "success" | "warning" }> = {
  CANCELLED: { label: "Đã hủy", tone: "danger" },
  PAID: { label: "Đã thanh toán", tone: "success" },
  REFUNDED: { label: "Đã hoàn tiền", tone: "neutral" },
  UNPAID: { label: "Chờ thanh toán", tone: "warning" },
};

const paymentMethodLabels: Record<PaymentMethod, string> = {
  BANK_TRANSFER: "Chuyển khoản",
  CASH: "Tiền mặt",
  MOMO: "MoMo",
  QR: "Mã QR",
  VNPAY: "VNPay",
};

const sourceLabels: Record<InvoiceSource, string> = {
  LOST_CARD: "Báo mất thẻ",
  MANUAL: "Khoản thu khác",
  PARKING_SESSION: "Phí gửi xe",
  SUBSCRIPTION: "Đăng ký vé",
};

function formatMoney(value?: number | null) {
  return new Intl.NumberFormat("vi-VN", {
    currency: "VND",
    maximumFractionDigits: 0,
    style: "currency",
  }).format(Number(value ?? 0));
}

function formatDisplayDate(value?: string | null) {
  return value || "--";
}

function toBoundaryInstant(value: string, endOfDay = false) {
  if (!value) return undefined;
  return endOfDay ? endOfApplicationDayIso(value) : startOfApplicationDayIso(value);
}

function splitDateRange(value: string) {
  const [fromDate = "", toDate = ""] = value.split("|");
  return { fromDate, toDate };
}

function getErrorMessage(error: unknown) {
  return error instanceof Error ? error.message : "Không thể tải dữ liệu hóa đơn.";
}

function escapeCsv(value: unknown) {
  const text = String(value ?? "");
  return `"${text.replaceAll('"', '""')}"`;
}

function escapeHtml(value: unknown) {
  return String(value ?? "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;")
    .replaceAll("'", "&#039;");
}

function SummaryCard({ accent, count, icon, label }: { accent: string; count: number; icon: string; label: string }) {
  return (
    <Card className="tw-flex tw-min-h-[84px] tw-items-center tw-gap-3 tw-p-4">
      <span className={cn("tw-inline-flex tw-h-11 tw-w-11 tw-flex-none tw-items-center tw-justify-center tw-rounded-vm-md tw-text-[1.05rem]", accent)}>
        <i className={icon} aria-hidden="true" />
      </span>
      <span className="tw-min-w-0">
        <span className="tw-block tw-text-[0.76rem] tw-font-bold tw-text-vm-slate-500">{label}</span>
        <strong className="tw-mt-1 tw-block tw-text-[1.45rem] tw-font-black tw-leading-none tw-text-vm-slate-900">{count}</strong>
      </span>
    </Card>
  );
}

function InvoiceStatusBadge({ status }: { status: InvoiceStatus }) {
  const meta = statusMeta[status];
  return <Badge tone={meta.tone}>{meta.label}</Badge>;
}

function InvoiceDetailPanel({ detail, loading, lotName, onPrint }: { detail: InvoiceManagementDetail | null; loading: boolean; lotName: string; onPrint: () => void }) {
  if (loading) {
    return (
      <Card className="tw-flex tw-min-h-[520px] tw-items-center tw-justify-center tw-text-vm-slate-500">
        <span className="tw-flex tw-items-center tw-gap-2 tw-font-semibold"><i className="fas fa-spinner fa-spin" />Đang tải chi tiết</span>
      </Card>
    );
  }

  if (!detail) {
    return (
      <Card className="tw-flex tw-min-h-[520px] tw-items-center tw-justify-center tw-p-8 tw-text-center">
        <span>
          <i className="far fa-file-alt tw-text-[2rem] tw-text-vm-slate-300" />
          <strong className="tw-mt-3 tw-block tw-text-[0.95rem] tw-text-vm-slate-700">Chọn một hóa đơn để xem chi tiết</strong>
        </span>
      </Card>
    );
  }

  const invoice = detail.invoice;
  const successfulPayment = detail.payments.find((payment) => payment.status === "SUCCESS");

  return (
    <Card className="tw-min-h-[520px] tw-overflow-hidden">
      <div className="tw-flex tw-items-start tw-justify-between tw-gap-3 tw-border-0 tw-border-b tw-border-solid tw-border-vm-slate-100 tw-p-4">
        <div className="tw-min-w-0">
          <h2 className="tw-m-0 tw-text-[1rem] tw-font-black tw-text-vm-slate-900">Chi tiết hóa đơn</h2>
          <strong className="tw-mt-1 tw-block tw-truncate tw-text-[0.9rem] tw-text-vm-primary" title={invoice.invoiceNo}>{invoice.invoiceNo}</strong>
        </div>
        <InvoiceStatusBadge status={invoice.status} />
      </div>

      <div className="tw-grid tw-gap-4 tw-p-4">
        <dl className="tw-m-0 tw-grid tw-grid-cols-[minmax(0,0.9fr)_minmax(0,1.1fr)] tw-gap-x-4 tw-gap-y-2 tw-text-[0.8rem]">
          <dt className="tw-font-semibold tw-text-vm-slate-500">Bãi xe</dt>
          <dd className="tw-m-0 tw-text-right tw-font-bold tw-text-vm-slate-900">{lotName}</dd>
          <dt className="tw-font-semibold tw-text-vm-slate-500">Khách hàng</dt>
          <dd className="tw-m-0 tw-text-right tw-font-bold tw-text-vm-slate-900">{invoice.customerName}</dd>
          <dt className="tw-font-semibold tw-text-vm-slate-500">Biển số xe</dt>
          <dd className="tw-m-0 tw-text-right tw-font-bold tw-text-vm-slate-900">{invoice.licensePlate || "Không áp dụng"}</dd>
          <dt className="tw-font-semibold tw-text-vm-slate-500">Nguồn phát sinh</dt>
          <dd className="tw-m-0 tw-text-right tw-font-bold tw-text-vm-slate-900">{sourceLabels[invoice.source]}</dd>
          <dt className="tw-font-semibold tw-text-vm-slate-500">Ngày tạo</dt>
          <dd className="tw-m-0 tw-text-right tw-font-bold tw-text-vm-slate-900">{formatDisplayDate(invoice.createdAt)}</dd>
        </dl>

        <section className="tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-p-3">
          <h3 className="tw-m-0 tw-mb-2 tw-text-[0.82rem] tw-font-black tw-text-vm-slate-900">Chi tiết thanh toán</h3>
          <div className="tw-grid tw-gap-2">
            {detail.lineItems.map((item) => (
              <div className="tw-flex tw-items-start tw-justify-between tw-gap-3 tw-text-[0.78rem]" key={item.code}>
                <span className="tw-text-vm-slate-600">{item.description}</span>
                <strong className="tw-whitespace-nowrap tw-text-vm-slate-900">{formatMoney(item.amount)}</strong>
              </div>
            ))}
            {invoice.discountAmount > 0 ? (
              <div className="tw-flex tw-items-center tw-justify-between tw-gap-3 tw-text-[0.78rem]">
                <span className="tw-text-vm-slate-600">Giảm giá</span>
                <strong className="tw-text-green-600">-{formatMoney(invoice.discountAmount)}</strong>
              </div>
            ) : null}
            <div className="tw-flex tw-items-center tw-justify-between tw-gap-3 tw-border-0 tw-border-t tw-border-solid tw-border-vm-slate-100 tw-pt-2">
              <strong className="tw-text-[0.82rem] tw-text-vm-slate-900">Tổng tiền</strong>
              <strong className="tw-text-[1rem] tw-text-vm-primary">{formatMoney(invoice.finalAmount)}</strong>
            </div>
          </div>
        </section>

        <dl className="tw-m-0 tw-grid tw-grid-cols-[minmax(0,0.9fr)_minmax(0,1.1fr)] tw-gap-x-4 tw-gap-y-2 tw-text-[0.78rem]">
          <dt className="tw-font-semibold tw-text-vm-slate-500">Hình thức thanh toán</dt>
          <dd className="tw-m-0 tw-text-right tw-font-bold tw-text-vm-slate-900">{invoice.paymentMethod ? paymentMethodLabels[invoice.paymentMethod] : "Chưa thanh toán"}</dd>
          <dt className="tw-font-semibold tw-text-vm-slate-500">Mã giao dịch</dt>
          <dd className="tw-m-0 tw-break-all tw-text-right tw-font-bold tw-text-vm-slate-900">{successfulPayment?.transactionRef || invoice.transactionRef || "--"}</dd>
          <dt className="tw-font-semibold tw-text-vm-slate-500">Ngày thanh toán</dt>
          <dd className="tw-m-0 tw-text-right tw-font-bold tw-text-vm-slate-900">{formatDisplayDate(invoice.paidAt)}</dd>
        </dl>

        <section>
          <h3 className="tw-m-0 tw-mb-3 tw-text-[0.82rem] tw-font-black tw-text-vm-slate-900">Trạng thái thanh toán</h3>
          <div className="tw-grid tw-gap-3 tw-border-0 tw-border-l-2 tw-border-solid tw-border-vm-slate-100 tw-pl-4 tw-text-[0.78rem]">
            <div className="tw-relative tw-flex tw-justify-between tw-gap-3">
              <i className="fas fa-check tw-absolute tw-left-[-25px] tw-top-0 tw-flex tw-h-4 tw-w-4 tw-items-center tw-justify-center tw-rounded-full tw-bg-green-500 tw-text-[0.48rem] tw-text-white" />
              <strong>Tạo hóa đơn</strong><span className="tw-text-right tw-text-vm-slate-500">{formatDisplayDate(invoice.createdAt)}</span>
            </div>
            {invoice.status === "PAID" ? (
              <div className="tw-relative tw-flex tw-justify-between tw-gap-3">
                <i className="fas fa-check tw-absolute tw-left-[-25px] tw-top-0 tw-flex tw-h-4 tw-w-4 tw-items-center tw-justify-center tw-rounded-full tw-bg-green-500 tw-text-[0.48rem] tw-text-white" />
                <strong>Đã thanh toán</strong><span className="tw-text-right tw-text-vm-slate-500">{formatDisplayDate(invoice.paidAt)}</span>
              </div>
            ) : null}
            {invoice.status === "CANCELLED" ? <strong className="tw-text-red-600">Hóa đơn đã hủy</strong> : null}
            {invoice.status === "REFUNDED" ? <strong className="tw-text-vm-slate-600">Khoản thanh toán đã được hoàn</strong> : null}
          </div>
        </section>

        <Button className="tw-w-full" variant="secondary" onClick={onPrint}>
          <i className="fas fa-print" /> In hóa đơn
        </Button>
      </div>
    </Card>
  );
}

function InvoiceDetailDrawer({ detail, loading, lotName, onClose, onPrint, open }: { detail: InvoiceManagementDetail | null; loading: boolean; lotName: string; onClose: () => void; onPrint: () => void; open: boolean }) {
  if (!open) return null;
  return (
    <div className="tw-fixed tw-inset-0 tw-z-[140] tw-flex tw-justify-end" role="dialog" aria-modal="true" aria-label="Chi tiết hóa đơn">
      <button className="tw-absolute tw-inset-0 tw-border-0 tw-bg-slate-950/45" type="button" aria-label="Đóng chi tiết hóa đơn" onClick={onClose} />
      <aside className="tw-relative tw-h-full tw-w-full tw-max-w-[520px] tw-overflow-y-auto tw-bg-white tw-shadow-[-18px_0_48px_rgba(15,23,42,0.2)]">
        <button className="tw-absolute tw-right-4 tw-top-4 tw-z-10 tw-grid tw-h-9 tw-w-9 tw-place-items-center tw-rounded-full tw-border-0 tw-bg-vm-slate-25 tw-text-vm-slate-700 hover:tw-bg-vm-slate-100" type="button" aria-label="Đóng" onClick={onClose}><i className="fas fa-times" /></button>
        <InvoiceDetailPanel detail={detail} loading={loading} lotName={lotName} onPrint={onPrint} />
      </aside>
    </div>
  );
}

export function InvoiceManagementPage() {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const { user } = useAuth();
  const requestedInvoiceId = searchParams.get("invoiceId")?.trim() ?? "";
  const toast = useToast();
  const { scope, permittedLotIds } = usePlatformMonitoringScope();
  const [parkingLots, setParkingLots] = useState<ParkingLotApiResponse[]>([]);
  const [selectedLotId, setSelectedLotId] = useState("all");
  const [audience, setAudience] = useState<"GUEST" | "SUBSCRIPTION">("GUEST");
  const [summary, setSummary] = useState(emptySummary);
  const [items, setItems] = useState<InvoiceManagementItem[]>([]);
  const [detail, setDetail] = useState<InvoiceManagementDetail | null>(null);
  const [selectedId, setSelectedId] = useState<string | null>(requestedInvoiceId || null);
  const [status, setStatus] = useState("all");
  const [paymentMethod, setPaymentMethod] = useState("all");
  const [dateRange, setDateRange] = useState("");
  const [keywordInput, setKeywordInput] = useState(requestedInvoiceId);
  const [keyword, setKeyword] = useState(requestedInvoiceId);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(10);
  const [totalRecords, setTotalRecords] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [loading, setLoading] = useState(false);
  const [detailLoading, setDetailLoading] = useState(false);
  const [refreshKey, setRefreshKey] = useState(0);
  const [chatOpeningInvoiceId, setChatOpeningInvoiceId] = useState("");
  const canMessageSubscriptionCustomer = hasAnyPermission(user, ["CHAT_CONVERSATION_CREATE_CUSTOMER_DIRECT"])
    && hasAnyPermission(user, ["CHAT_MESSAGE_SEND_OWN"])
    && hasAnyPermission(user, ["SUBSCRIPTION_READ_ALL"]);

  useEffect(() => {
    let active = true;
    void getParkingLots()
      .then((response) => { if (active) setParkingLots(response.data ?? []); })
      .catch(() => { if (active) setParkingLots([]); });
    return () => { active = false; };
  }, [refreshKey]);

  useEffect(() => {
    setSelectedLotId("all");
    setPage(1);
  }, [scope]);

  const visibleLots = useMemo(() => parkingLots.filter((lot) =>
    permittedLotIds === null || permittedLotIds.has(lot.parkingLotId)
  ), [parkingLots, permittedLotIds]);

  const lotNames = useMemo(() => new Map(parkingLots.map((lot) => [lot.parkingLotId, lot.name])), [parkingLots]);
  const selectedScope = useMemo(() => ({
    organizationId: scope.level === "ALL" ? undefined : scope.organizationId,
    parkingLotId: selectedLotId === "all" || !visibleLots.some((lot) => lot.parkingLotId === selectedLotId)
      ? scope.level === "PARKING_LOT" ? scope.parkingLotId : undefined
      : selectedLotId,
  }), [scope, selectedLotId, visibleLots]);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setKeyword(keywordInput.trim());
      setPage(1);
    }, 300);
    return () => window.clearTimeout(timer);
  }, [keywordInput]);

  const filter = useMemo<InvoiceManagementFilter>(() => {
    const { fromDate, toDate } = splitDateRange(dateRange);

    return {
      ...selectedScope,
      source: audience === "SUBSCRIPTION" ? "SUBSCRIPTION" : "PARKING_SESSION",
      fromDate: toBoundaryInstant(fromDate),
      keyword: keyword || undefined,
      page: page - 1,
      paymentMethod: paymentMethod === "all" ? undefined : paymentMethod as PaymentMethod,
      size: pageSize,
      status: status === "all" ? undefined : status as InvoiceStatus,
      toDate: toBoundaryInstant(toDate, true),
    };
  }, [audience, dateRange, keyword, page, pageSize, paymentMethod, selectedScope, status]);

  const loadList = useCallback(async () => {
    setLoading(true);
    try {
      const response = await getInvoiceManagementList(filter);
      setItems(response.data.items);
      setTotalRecords(response.data.totalElements);
      setTotalPages(Math.max(response.data.totalPages, 1));
      setSelectedId((current) => current && response.data.items.some((item) => item.invoiceId === current) ? current : null);
    } catch (error) {
      setItems([]);
      setSelectedId(null);
      toast.error(getErrorMessage(error), "Không thể tải hóa đơn");
    } finally {
      setLoading(false);
    }
  }, [filter, toast]);

  useEffect(() => {
    void loadList();
  }, [loadList, refreshKey]);

  useEffect(() => {
    void getInvoiceManagementSummary(selectedScope)
      .then((response) => setSummary(response.data))
      .catch((error) => toast.error(getErrorMessage(error), "Không thể tải thống kê"));
  }, [refreshKey, selectedScope, toast]);

  useEffect(() => {
    if (!selectedId) {
      setDetail(null);
      return;
    }
    setDetailLoading(true);
    void getInvoiceManagementDetail(selectedId)
      .then((response) => setDetail(response.data))
      .catch((error) => {
        setDetail(null);
        toast.error(getErrorMessage(error), "Không thể tải chi tiết hóa đơn");
      })
      .finally(() => setDetailLoading(false));
  }, [selectedId, toast]);

  const clearFilters = () => {
    setStatus("all");
    setPaymentMethod("all");
    setDateRange("");
    setKeywordInput("");
    setKeyword("");
    setPage(1);
  };

  const selectAudience = (value: "GUEST" | "SUBSCRIPTION") => {
    setAudience(value);
    setSelectedId(null);
    setDetail(null);
    setPage(1);
  };

  const openSubscriptionConversation = async (invoice: InvoiceManagementItem) => {
    if (!canMessageSubscriptionCustomer || invoice.source !== "SUBSCRIPTION" || !invoice.customerId || !invoice.sourceId || chatOpeningInvoiceId) return;
    setChatOpeningInvoiceId(invoice.invoiceId);
    try {
      const conversation = await createCustomerSupportConversation({
        customerId: invoice.customerId,
        title: `Trao đổi đơn hàng ${invoice.invoiceNo}`,
      });
      await shareChatSubscriptionOrder(conversation.data.conversationId, invoice.sourceId);
      navigate(`/admin/support-center?conversationId=${encodeURIComponent(conversation.data.conversationId)}`);
    } catch (error) {
      toast.error(getErrorMessage(error), "Không thể mở hội thoại đơn hàng");
    } finally {
      setChatOpeningInvoiceId("");
    }
  };

  const exportData = async () => {
    try {
      const response = await getInvoiceManagementList({ ...filter, page: 0, size: 5000 });
      const headers = ["Mã hóa đơn", "Bãi xe", "Khách hàng", "Biển số", "Nguồn phát sinh", "Ngày tạo", "Tổng tiền", "Hình thức", "Trạng thái"];
      const rows = response.data.items.map((item) => [
        item.invoiceNo,
        item.parkingLotId ? lotNames.get(item.parkingLotId) ?? "Bãi không còn hoạt động" : "Chưa xác định",
        item.customerName,
        item.licensePlate ?? "",
        sourceLabels[item.source],
        item.createdAt ?? "",
        item.finalAmount,
        item.paymentMethod ? paymentMethodLabels[item.paymentMethod] : "Chưa thanh toán",
        statusMeta[item.status].label,
      ]);
      const csv = `\uFEFF${[headers, ...rows].map((row) => row.map(escapeCsv).join(",")).join("\r\n")}`;
      const url = URL.createObjectURL(new Blob([csv], { type: "text/csv;charset=utf-8" }));
      const link = document.createElement("a");
      link.href = url;
      link.download = `hoa-don-${todayApplicationIsoDate()}.csv`;
      link.click();
      URL.revokeObjectURL(url);
      toast.success(`Đã xuất ${rows.length} hóa đơn.`, "Xuất dữ liệu thành công");
    } catch (error) {
      toast.error(getErrorMessage(error), "Không thể xuất dữ liệu");
    }
  };

  const printInvoice = () => {
    if (!detail) return;
    const popup = window.open("", "_blank", "width=760,height=820");
    if (!popup) {
      toast.warning("Trình duyệt đang chặn cửa sổ in.", "Không thể mở bản in");
      return;
    }
    const invoice = detail.invoice;
    const rows = detail.lineItems.map((item) => `<tr><td>${escapeHtml(item.description)}</td><td>${escapeHtml(formatMoney(item.amount))}</td></tr>`).join("");
    popup.document.write(`<!doctype html><html lang="vi"><head><meta charset="utf-8"><title>${escapeHtml(invoice.invoiceNo)}</title><style>body{font-family:Arial,sans-serif;color:#0f172a;padding:32px}h1{font-size:24px;margin:0 0 8px}.meta{color:#64748b;margin-bottom:24px}.grid{display:grid;grid-template-columns:1fr 1fr;gap:10px;margin:20px 0}.grid div:nth-child(even){text-align:right;font-weight:700}table{border-collapse:collapse;width:100%;margin-top:20px}td{border-bottom:1px solid #e2e8f0;padding:10px 0}td:last-child{text-align:right;font-weight:700}.total{font-size:20px;color:#2563eb;text-align:right;margin-top:20px;font-weight:800}@media print{button{display:none}}</style></head><body><h1>HÓA ĐƠN</h1><div class="meta">${escapeHtml(invoice.invoiceNo)}</div><div class="grid"><div>Bãi xe</div><div>${escapeHtml(invoice.parkingLotId ? lotNames.get(invoice.parkingLotId) ?? "Bãi không còn hoạt động" : "Chưa xác định")}</div><div>Khách hàng</div><div>${escapeHtml(invoice.customerName)}</div><div>Biển số</div><div>${escapeHtml(invoice.licensePlate || "Không áp dụng")}</div><div>Ngày tạo</div><div>${escapeHtml(formatDisplayDate(invoice.createdAt))}</div><div>Trạng thái</div><div>${escapeHtml(statusMeta[invoice.status].label)}</div></div><table>${rows}</table><div class="total">Tổng tiền: ${escapeHtml(formatMoney(invoice.finalAmount))}</div><script>window.onload=()=>window.print();<\/script></body></html>`);
    popup.document.close();
  };

  const startIndex = totalRecords === 0 ? 0 : (page - 1) * pageSize + 1;
  const endIndex = Math.min(page * pageSize, totalRecords);

  return (
    <main className="tw-grid tw-grid-cols-[minmax(0,1fr)] tw-gap-4 tw-p-5 max-[700px]:tw-p-3">
      <header className="tw-flex tw-items-center tw-justify-between tw-gap-4 max-[700px]:tw-flex-col max-[700px]:tw-items-stretch">
        <h1 className="tw-m-0 tw-text-[1.45rem] tw-font-black tw-text-vm-slate-900">Quản lý hóa đơn</h1>
        <div className="tw-flex tw-flex-wrap tw-gap-2">
          <Button variant="secondary" onClick={() => setRefreshKey((value) => value + 1)}><i className="fas fa-sync-alt" /> Làm mới</Button>
          <Button onClick={() => void exportData()}><i className="fas fa-download" /> Xuất dữ liệu</Button>
        </div>
      </header>

      <section className="tw-grid tw-grid-cols-4 tw-gap-3 max-[1050px]:tw-grid-cols-2 max-[600px]:tw-grid-cols-1">
        <SummaryCard accent="tw-bg-blue-50 tw-text-vm-primary" count={summary.total} icon="far fa-file-alt" label="Tổng hóa đơn" />
        <SummaryCard accent="tw-bg-amber-50 tw-text-amber-600" count={summary.unpaid} icon="far fa-clock" label="Chờ thanh toán" />
        <SummaryCard accent="tw-bg-green-50 tw-text-green-600" count={summary.paid} icon="far fa-check-circle" label="Đã thanh toán" />
        <SummaryCard accent="tw-bg-red-50 tw-text-red-500" count={summary.cancelled} icon="far fa-times-circle" label="Đã hủy" />
      </section>

      <Card className="tw-grid tw-grid-cols-[minmax(170px,0.8fr)_minmax(260px,1.6fr)_minmax(150px,0.7fr)_minmax(150px,0.7fr)_minmax(220px,0.9fr)_auto] tw-items-end tw-gap-3 tw-p-3 max-[1450px]:tw-grid-cols-3 max-[700px]:tw-grid-cols-1">
        <label className="tw-m-0 tw-grid tw-gap-1.5 tw-text-[0.74rem] tw-font-bold tw-text-vm-slate-600">Bãi xe
          <SelectMenu ariaLabel="Lọc hóa đơn theo bãi xe" options={[
            { label: "Tất cả bãi xe", value: "all" },
            ...visibleLots.map((lot) => ({ label: lot.name, value: lot.parkingLotId })),
          ]} portal value={selectedLotId} onChange={(value) => { setSelectedLotId(value); setPage(1); }} />
        </label>
        <label className="tw-m-0 tw-grid tw-gap-1.5 tw-text-[0.74rem] tw-font-bold tw-text-vm-slate-600">
          Tìm kiếm
          <span className="tw-relative">
            <i className="fas fa-search tw-absolute tw-left-3 tw-top-1/2 tw--translate-y-1/2 tw-text-vm-slate-400" />
            <input className="tw-h-[42px] tw-w-full tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-pl-9 tw-pr-3 tw-text-[0.86rem] focus:tw-border-brand-200 focus:tw-outline-none" placeholder="Mã hóa đơn, khách hàng, biển số..." value={keywordInput} onChange={(event) => setKeywordInput(event.target.value)} />
          </span>
        </label>
        <label className="tw-m-0 tw-grid tw-gap-1.5 tw-text-[0.74rem] tw-font-bold tw-text-vm-slate-600">Trạng thái<SelectMenu ariaLabel="Lọc trạng thái hóa đơn" options={statusOptions} portal value={status} onChange={(value) => { setStatus(value); setPage(1); }} /></label>
        <label className="tw-m-0 tw-grid tw-gap-1.5 tw-text-[0.74rem] tw-font-bold tw-text-vm-slate-600">Hình thức<SelectMenu ariaLabel="Lọc hình thức thanh toán" options={paymentMethodOptions} portal value={paymentMethod} onChange={(value) => { setPaymentMethod(value); setPage(1); }} /></label>
        <DateRangeInput label="Khoảng ngày" value={dateRange} onChange={(value) => { setDateRange(value); setPage(1); }} />
        <Button variant="secondary" onClick={clearFilters}><i className="fas fa-undo-alt" /> Xóa lọc</Button>
      </Card>

      <section className="tw-min-w-0">
        <Card className="tw-min-w-0 tw-overflow-hidden">
          <div className="tw-flex tw-flex-wrap tw-items-center tw-justify-between tw-gap-3 tw-border-0 tw-border-b tw-border-solid tw-border-vm-slate-100 tw-px-4 tw-py-3">
            <div className="tw-flex tw-items-center tw-gap-2 tw-rounded-vm-md tw-bg-vm-slate-25 tw-p-1">
              <button className={cn("tw-rounded-vm-sm tw-border-0 tw-px-4 tw-py-2 tw-text-sm tw-font-black", audience === "GUEST" ? "tw-bg-white tw-text-vm-primary tw-shadow-sm" : "tw-bg-transparent tw-text-vm-slate-500")} type="button" onClick={() => selectAudience("GUEST")}><i className="fas fa-car tw-mr-2" />Khách vãng lai</button>
              <button className={cn("tw-rounded-vm-sm tw-border-0 tw-px-4 tw-py-2 tw-text-sm tw-font-black", audience === "SUBSCRIPTION" ? "tw-bg-white tw-text-vm-primary tw-shadow-sm" : "tw-bg-transparent tw-text-vm-slate-500")} type="button" onClick={() => selectAudience("SUBSCRIPTION")}><i className="fas fa-ticket-alt tw-mr-2" />Khách đăng ký</button>
            </div>
            {loading ? <i className="fas fa-spinner fa-spin tw-text-vm-primary" aria-label="Đang tải" /> : null}
          </div>
          <div className="tw-overflow-x-auto">
            <table className="tw-w-full tw-min-w-[840px] tw-border-collapse tw-text-left tw-text-[0.78rem]">
              <thead className="tw-bg-vm-slate-25 tw-text-vm-slate-600">
                <tr>{["Mã hóa đơn", "Bãi xe", "Khách hàng", "Nguồn phát sinh", "Ngày tạo", "Tổng tiền", "Hình thức", "Trạng thái"].map((label) => <th className="tw-px-3 tw-py-3 tw-font-black" key={label}>{label}</th>)}</tr>
              </thead>
              <tbody>
                {items.map((item) => (
                  <tr
                    className={cn("tw-cursor-pointer tw-border-0 tw-border-t tw-border-solid tw-border-vm-slate-100 tw-transition hover:tw-bg-brand-50", selectedId === item.invoiceId ? "tw-bg-brand-50" : "tw-bg-white")}
                    key={item.invoiceId}
                    tabIndex={0}
                    onClick={() => setSelectedId(item.invoiceId)}
                    onKeyDown={(event) => { if (event.key === "Enter" || event.key === " ") setSelectedId(item.invoiceId); }}
                  >
                    <td className={cn("tw-max-w-[180px] tw-truncate tw-px-3 tw-py-3 tw-font-black tw-text-vm-primary", selectedId === item.invoiceId ? "tw-border-0 tw-border-l-4 tw-border-solid tw-border-vm-primary" : "") } title={item.invoiceNo}>{item.invoiceNo}</td>
                    <td className="tw-px-3 tw-py-3 tw-font-semibold tw-text-vm-slate-700">{item.parkingLotId ? lotNames.get(item.parkingLotId) ?? "Bãi không còn hoạt động" : "Chưa xác định"}</td>
                    <td className="tw-px-3 tw-py-3">
                      <div className="tw-min-w-0">
                        <div className="tw-flex tw-items-center tw-gap-1.5">
                          <strong className="tw-block tw-truncate tw-text-vm-slate-900">{item.customerName}</strong>
                          {audience === "SUBSCRIPTION" && canMessageSubscriptionCustomer && item.customerId && item.sourceId ? (
                            <button
                              className="tw-inline-flex tw-h-5 tw-w-5 tw-shrink-0 tw-items-center tw-justify-center tw-border-0 tw-bg-transparent tw-p-0 tw-text-[0.75rem] tw-text-vm-primary hover:tw-text-blue-700 disabled:tw-cursor-wait disabled:tw-opacity-50"
                              type="button"
                              aria-label={`Nhắn tin với ${item.customerName}`}
                              title="Mở chat và gửi đơn hàng"
                              disabled={Boolean(chatOpeningInvoiceId)}
                              onClick={(event) => { event.stopPropagation(); void openSubscriptionConversation(item); }}
                            >
                              <i className={chatOpeningInvoiceId === item.invoiceId ? "fas fa-spinner fa-spin" : "far fa-comment-dots"} />
                            </button>
                          ) : null}
                        </div>
                        <span className="tw-mt-0.5 tw-block tw-text-[0.7rem] tw-text-vm-slate-500">{item.licensePlate || "Không có biển số"}</span>
                      </div>
                    </td>
                    <td className="tw-px-3 tw-py-3 tw-font-semibold tw-text-vm-slate-700">{sourceLabels[item.source]}</td>
                    <td className="tw-whitespace-nowrap tw-px-3 tw-py-3 tw-text-vm-slate-600">{formatDisplayDate(item.createdAt)}</td>
                    <td className="tw-whitespace-nowrap tw-px-3 tw-py-3 tw-font-black tw-text-vm-slate-900">{formatMoney(item.finalAmount)}</td>
                    <td className="tw-whitespace-nowrap tw-px-3 tw-py-3 tw-font-semibold tw-text-vm-slate-700">{item.paymentMethod ? paymentMethodLabels[item.paymentMethod] : "--"}</td>
                    <td className="tw-whitespace-nowrap tw-px-3 tw-py-3"><InvoiceStatusBadge status={item.status} /></td>
                  </tr>
                ))}
                {!loading && items.length === 0 ? <tr><td className="tw-p-8 tw-text-center tw-font-semibold tw-text-vm-slate-500" colSpan={8}>Không có hóa đơn phù hợp</td></tr> : null}
              </tbody>
            </table>
          </div>
          <PaginationFooter
            currentPage={page}
            endIndex={endIndex}
            onPageChange={setPage}
            onPageSizeChange={(value) => { setPageSize(value); setPage(1); }}
            pageSize={pageSize}
            pageSizeOptions={[5, 10, 20]}
            startIndex={startIndex}
            totalPages={totalPages}
            totalRecords={totalRecords}
          />
        </Card>
      </section>
      <InvoiceDetailDrawer open={Boolean(selectedId)} detail={detail} loading={detailLoading} lotName={detail?.invoice.parkingLotId ? lotNames.get(detail.invoice.parkingLotId) ?? "Bãi không còn hoạt động" : "Chưa xác định"} onClose={() => { setSelectedId(null); setDetail(null); }} onPrint={printInvoice} />
    </main>
  );
}
