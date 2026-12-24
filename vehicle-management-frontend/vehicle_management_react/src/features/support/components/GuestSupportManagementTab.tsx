import { useEffect, useRef, useState } from "react";

import { Badge, Button, Card, Drawer, PaginationFooter, SearchInput, SelectMenu, useToast } from "@/components/ui";
import { useAuth } from "@/core/auth/useAuth";
import { hasAnyPermission } from "@/shared/auth/permissions";
import { formatApplicationDateTime } from "@/shared/time/applicationTime";
import {
  getGuestSupportRequest, getGuestSupportRequests, markGuestSupportRequestRead, updateGuestSupportRequestStatus,
  type GuestSupportAdminPage, type GuestSupportAdminRequest, type GuestSupportTargetStatus,
} from "@/features/support/api/guestSupportManagementApi";
import type { SupportTicketStatus } from "@/features/support/api/supportApi";

const statusLabels: Record<SupportTicketStatus, string> = { OPEN: "Đã tiếp nhận", IN_PROGRESS: "Đang xử lý", RESOLVED: "Đã giải quyết", CLOSED: "Đã đóng" };
const statusOptions = [{ label: "Tất cả trạng thái", value: "all" }, ...Object.entries(statusLabels).map(([value, label]) => ({ value, label }))];
function StatusBadge({ status }: { status: SupportTicketStatus }) {
  return <Badge tone={status === "RESOLVED" ? "success" : status === "IN_PROGRESS" ? "primary" : "neutral"}>{statusLabels[status]}</Badge>;
}

export function GuestSupportManagementTab({ onRequestRead, onRefreshUnread }: { onRequestRead: () => void; onRefreshUnread: () => void }) {
  const { user } = useAuth();
  const toast = useToast();
  const canRead = hasAnyPermission(user, ["SUPPORT_TICKET_READ_ALL"]);
  const canProcess = canRead && hasAnyPermission(user, ["SUPPORT_TICKET_PROCESS_ALL"]);
  const [keyword, setKeyword] = useState("");
  const [status, setStatus] = useState("all");
  const [currentPage, setCurrentPage] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [refreshVersion, setRefreshVersion] = useState(0);
  const [data, setData] = useState<GuestSupportAdminPage | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [detail, setDetail] = useState<GuestSupportAdminRequest | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState("");
  const [saving, setSaving] = useState(false);
  const detailAbort = useRef<AbortController | null>(null);

  useEffect(() => {
    if (!canRead) return;
    const controller = new AbortController();
    setLoading(true);
    setError("");
    setData(null);
    getGuestSupportRequests({ page: currentPage - 1, size: pageSize, keyword, status: status === "all" ? undefined : status as SupportTicketStatus }, controller.signal)
      .then((response) => {
        if (controller.signal.aborted) return;
        if (currentPage > Math.max(1, response.data.totalPages)) {
          setCurrentPage(Math.max(1, response.data.totalPages));
          return;
        }
        setData(response.data);
      })
      .catch((failure) => { if (!controller.signal.aborted) setError(failure instanceof Error ? failure.message : "Không thể tải yêu cầu hỗ trợ."); })
      .finally(() => { if (!controller.signal.aborted) setLoading(false); });
    return () => controller.abort();
  }, [canRead, currentPage, keyword, pageSize, refreshVersion, status]);

  useEffect(() => () => detailAbort.current?.abort(), []);

  async function openDetail(requestId: string) {
    detailAbort.current?.abort();
    const controller = new AbortController();
    detailAbort.current = controller;
    setSelectedId(requestId);
    setDetail(null);
    setDetailError("");
    setDetailLoading(true);
    try {
      const response = await getGuestSupportRequest(requestId, controller.signal);
      if (controller.signal.aborted) return;
      setDetail(response.data);
      setDetailLoading(false);
      try {
        // Once displayed, save the view even if the drawer is closed while this request is pending.
        await markGuestSupportRequestRead(requestId);
        onRequestRead();
      } catch {
        if (!controller.signal.aborted) setDetailError("Đã mở phiếu nhưng chưa lưu được dấu đã xem. Vui lòng mở lại phiếu để thử lại.");
      }
    } catch (failure) {
      if (!controller.signal.aborted) setDetailError(failure instanceof Error ? failure.message : "Không thể tải chi tiết yêu cầu.");
    } finally {
      if (!controller.signal.aborted) setDetailLoading(false);
    }
  }

  function closeDetail() {
    if (saving) return;
    detailAbort.current?.abort();
    setSelectedId(null);
    setDetail(null);
  }
  function refreshList() {
    setRefreshVersion((value) => value + 1);
    onRefreshUnread();
  }

  async function changeStatus(nextStatus: GuestSupportTargetStatus) {
    if (!detail || saving || !canProcess) return;
    setSaving(true);
    setDetailError("");
    try {
      const response = await updateGuestSupportRequestStatus(detail.requestId, nextStatus, detail.status);
      setDetail(response.data);
      setRefreshVersion((value) => value + 1);
      toast.success("Đã cập nhật trạng thái yêu cầu.");
    } catch (failure) {
      setDetailError(failure instanceof Error ? failure.message : "Không thể cập nhật trạng thái yêu cầu.");
    } finally {
      setSaving(false);
    }
  }

  if (!canRead) return <p role="alert">Bạn chưa có quyền xem yêu cầu hỗ trợ.</p>;
  const requests = data?.content ?? [];

  return (
    <section id="support-guests-panel" role="tabpanel" aria-labelledby="support-guests-tab" className="tw-grid tw-min-w-0 tw-gap-4">
      <Card className="tw-overflow-hidden tw-shadow-none">
        <header className="tw-flex tw-flex-wrap tw-items-center tw-justify-between tw-gap-3 tw-border-0 tw-border-b tw-border-solid tw-border-vm-slate-100 tw-p-4">
          <div><h2 className="tw-m-0 tw-text-lg tw-font-bold tw-text-vm-slate-900">Yêu cầu khách chưa đăng nhập</h2><p className="tw-m-0 tw-mt-1 tw-text-sm tw-leading-6 tw-text-vm-slate-500">Xem thông tin trên phiếu, liên hệ qua email hoặc điện thoại và cập nhật kết quả hỗ trợ.</p></div>
          <Button variant="secondary" disabled={loading} onClick={refreshList}><i className="fas fa-sync-alt" aria-hidden="true" />Làm mới danh sách</Button>
        </header>
        <div className="tw-flex tw-flex-col tw-gap-3 tw-p-4 sm:tw-flex-row">
          <SearchInput aria-label="Tìm yêu cầu khách chưa đăng nhập" containerClassName="tw-min-w-0 tw-flex-1" placeholder="Tìm mã, tiêu đề, email hoặc số điện thoại..." value={keyword} onChange={(value) => { setCurrentPage(1); setKeyword(value); }} />
          <SelectMenu className="sm:!tw-w-52" ariaLabel="Trạng thái yêu cầu khách" options={statusOptions} value={status} onChange={(value) => { setCurrentPage(1); setStatus(value); }} />
        </div>
        {loading ? <p role="status" className="tw-m-0 tw-p-8 tw-text-center">Đang tải yêu cầu khách chưa đăng nhập...</p> : error ? <div role="alert" className="tw-grid tw-justify-items-center tw-gap-3 tw-p-6"><p className="tw-m-0 tw-text-red-700">{error}</p><Button variant="secondary" onClick={() => setRefreshVersion((value) => value + 1)}>Thử lại</Button></div> : requests.length === 0 ? <p className="tw-m-0 tw-p-8 tw-text-center tw-text-vm-slate-500">Không có yêu cầu phù hợp với bộ lọc.</p> : <>
          <div className="tw-hidden tw-overflow-x-auto md:tw-block">
            <table className="tw-w-full tw-min-w-[850px] tw-text-left tw-text-sm">
              <thead className="tw-bg-vm-slate-25 tw-text-vm-slate-500"><tr>{["Mã / Ngày gửi", "Yêu cầu", "Thông tin liên hệ", "Trạng thái", ""].map((label) => <th key={label} className="tw-px-4 tw-py-3 tw-font-semibold">{label}</th>)}</tr></thead>
              <tbody>{requests.map((request) => <tr key={request.requestId} className="tw-border-0 tw-border-t tw-border-solid tw-border-vm-slate-100">
                <td className="tw-px-4 tw-py-4"><strong className="tw-block tw-text-vm-primary">{request.referenceCode}</strong><span className="tw-mt-1 tw-block tw-text-xs tw-text-vm-slate-500">{formatApplicationDateTime(request.createdAt)}</span></td>
                <td className="tw-max-w-sm tw-px-4 tw-py-4"><button type="button" className="tw-border-0 tw-bg-transparent tw-p-0 tw-text-left tw-font-semibold tw-text-vm-slate-900 hover:tw-text-vm-primary" onClick={() => void openDetail(request.requestId)}>{request.title}</button></td>
                <td className="tw-px-4 tw-py-4"><ContactLinks request={request} /></td>
                <td className="tw-px-4 tw-py-4"><StatusBadge status={request.status} /></td>
                <td className="tw-px-4 tw-py-4"><Button variant="secondary" size="sm" onClick={() => void openDetail(request.requestId)} aria-label={`Xem chi tiết ${request.referenceCode}`}>Xem chi tiết</Button></td>
              </tr>)}</tbody>
            </table>
          </div>
          <div className="tw-grid tw-gap-3 tw-p-4 md:tw-hidden">{requests.map((request) => <article key={request.requestId} className="tw-grid tw-gap-3 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-p-4">
            <div className="tw-flex tw-flex-wrap tw-items-center tw-justify-between tw-gap-2"><strong className="tw-break-all tw-text-sm tw-text-vm-primary">{request.referenceCode}</strong><StatusBadge status={request.status} /></div>
            <h3 className="tw-m-0 tw-text-base tw-font-bold">{request.title}</h3><ContactLinks request={request} />
            <p className="tw-m-0 tw-text-sm tw-text-vm-slate-500">{formatApplicationDateTime(request.createdAt)}</p>
            <Button variant="secondary" onClick={() => void openDetail(request.requestId)} aria-label={`Xem chi tiết ${request.referenceCode}`}>Xem chi tiết</Button>
          </article>)}</div>
        </>}
        {data && !error ? <PaginationFooter ariaLabel="Phân trang yêu cầu khách chưa đăng nhập" currentPage={currentPage} pageSize={pageSize} pageSizeOptions={[10, 20, 50]} totalPages={Math.max(1, data.totalPages)} totalRecords={data.totalElements} startIndex={data.totalElements ? (currentPage - 1) * pageSize + 1 : 0} endIndex={Math.min(currentPage * pageSize, data.totalElements)} onPageChange={setCurrentPage} onPageSizeChange={(value) => { setCurrentPage(1); setPageSize(value); }} /> : null}
      </Card>

      <Drawer title="Chi tiết yêu cầu khách chưa đăng nhập" open={selectedId !== null} onClose={closeDetail} width="lg" actions={canProcess && detail && (detail.status === "OPEN" || detail.status === "IN_PROGRESS") ? <div className="tw-flex tw-flex-wrap tw-justify-end tw-gap-2">
        {detail.status === "OPEN"
          ? <Button loading={saving} disabled={detailLoading} onClick={() => void changeStatus("IN_PROGRESS")}>Đang xử lý</Button>
          : <Button loading={saving} disabled={detailLoading} onClick={() => void changeStatus("RESOLVED")}>Đã giải quyết</Button>}
      </div> : undefined}>
        {detailError ? <p role="alert" className="tw-rounded-vm-md tw-bg-red-50 tw-p-3 tw-text-sm tw-text-red-700">{detailError}</p> : null}
        {detailLoading ? <p role="status">Đang tải chi tiết yêu cầu...</p> : detail ? <div className="tw-grid tw-gap-5">
          <div className="tw-flex tw-flex-wrap tw-items-center tw-justify-between tw-gap-2"><strong className="tw-break-all tw-text-vm-primary">{detail.referenceCode}</strong><StatusBadge status={detail.status} /></div>
          <h3 className="tw-m-0 tw-text-xl tw-font-bold tw-text-vm-slate-900">{detail.title}</h3>
          <section aria-label="Thông tin liên hệ"><h4 className="tw-m-0 tw-mb-2 tw-text-base tw-font-semibold">Thông tin liên hệ</h4><ContactLinks request={detail} /></section>
          <dl className="tw-m-0 tw-grid tw-gap-2 tw-text-sm tw-text-vm-slate-500"><div><dt>Ngày gửi</dt><dd className="tw-m-0 tw-text-vm-slate-900">{formatApplicationDateTime(detail.createdAt)}</dd></div><div><dt>Cập nhật gần nhất</dt><dd className="tw-m-0 tw-text-vm-slate-900">{formatApplicationDateTime(detail.updatedAt)}</dd></div></dl>
          <section><h4 className="tw-m-0 tw-mb-2 tw-text-base tw-font-semibold">Nội dung yêu cầu</h4><p className="tw-m-0 tw-whitespace-pre-wrap tw-break-words tw-rounded-vm-md tw-bg-vm-slate-25 tw-p-4 tw-leading-7">{detail.content}</p></section>
          {!canProcess ? <p className="tw-m-0 tw-text-sm tw-text-vm-slate-500">Bạn có quyền xem phiếu. Cập nhật trạng thái cần quyền xử lý hỗ trợ.</p> : null}
        </div> : null}
      </Drawer>
    </section>
  );
}

function ContactLinks({ request }: { request: Pick<GuestSupportAdminRequest, "email" | "phone"> }) {
  return <div className="tw-grid tw-gap-2 tw-break-all tw-text-sm">
    {request.email ? <a className="tw-text-vm-primary" href={`mailto:${request.email}`}><i className="far fa-envelope tw-mr-2" aria-hidden="true" />{request.email}</a> : null}
    {request.phone ? <a className="tw-text-vm-primary" href={`tel:${request.phone}`}><i className="fas fa-phone-alt tw-mr-2" aria-hidden="true" />{request.phone}</a> : null}
    {!request.email && !request.phone ? <span>Chưa có thông tin liên hệ.</span> : null}
  </div>;
}
