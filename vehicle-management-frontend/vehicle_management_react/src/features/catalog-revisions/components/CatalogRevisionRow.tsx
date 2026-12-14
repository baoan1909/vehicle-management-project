import { Button } from "@/components/ui";
import type { CatalogRevision } from "../api/catalogRevisionApi";
export function CatalogRevisionBadge({ item }: { item: CatalogRevision }) {
  const label = { DRAFT: "Nháp", PENDING: "Chờ duyệt", REJECTED: "Từ chối", PUBLISHED: "Đã xuất bản", CANCELLED: "Đã hủy" }[item.state];
  const tone = item.state === "PENDING" ? "tw-bg-blue-50 tw-text-blue-600" : item.state === "REJECTED" ? "tw-bg-red-50 tw-text-red-700" : item.state === "PUBLISHED" ? "tw-bg-emerald-50 tw-text-emerald-700" : item.state === "CANCELLED" ? "tw-bg-slate-100 tw-text-slate-600" : "tw-bg-amber-50 tw-text-amber-700";
  return <span className={`tw-inline-flex tw-rounded-full tw-px-3 tw-py-1 tw-text-xs tw-font-bold ${tone}`}>{label}</span>;
}
export function CatalogRevisionRowAction({ item, onOpen }: { item: CatalogRevision; onOpen: () => void }) {
  const label = item.state === "PENDING" && item.canPublish ? "Duyệt và xuất bản" : item.canEdit && (item.state === "DRAFT" || item.state === "PENDING") ? "Chỉnh sửa" : "Chỉ xem";
  return <Button variant="ghost" size="sm" className="tw-whitespace-nowrap" onClick={(event) => { event.stopPropagation(); onOpen(); }}>{label}</Button>;
}
export function RevisionListNotice({ loading, error, onRetry }: { loading: boolean; error: string; onRetry: () => void }) {
  if (error) return <p role="alert" className="tw-m-3 tw-text-sm tw-text-red-700">{error} <button type="button" onClick={onRetry}>Thử lại</button></p>;
  return loading ? <p role="status" className="tw-m-3 tw-text-sm tw-text-slate-500">Đang tải bản nháp thay thế...</p> : null;
}
