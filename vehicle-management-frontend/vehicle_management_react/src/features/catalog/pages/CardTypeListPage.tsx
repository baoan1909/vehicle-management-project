import { useEffect, useState, type FormEvent } from "react";
import { Badge, Button, Card, ConfirmDialog, Drawer, InfoBanner, Input, PaginationFooter, SearchInput, SelectMenu, useToast } from "@/components/ui";
import { useAuth } from "@/core/auth/useAuth";
import { hasAnyPermission } from "@/shared/auth/permissions";
import { deactivateCardType, fetchCardTypes, saveCardType, type CardTypePayload, type CardTypeResponse } from "@/features/cards/api/cardApi";
import { useCatalogRevisionList, revisionRowId } from "@/features/catalog-revisions/useCatalogRevisionList";
import { withRevisionRows } from "@/features/catalog-revisions/revisionListRows";
import { CreateRevisionButton } from "@/features/catalog-revisions/components/CreateRevisionButton";
import { CatalogRevisionDrawer } from "@/features/catalog-revisions/components/CatalogRevisionDrawer";
import { CatalogRevisionBadge, CatalogRevisionRowAction, RevisionListNotice } from "@/features/catalog-revisions/components/CatalogRevisionRow";
import type { CatalogRevision } from "@/features/catalog-revisions/api/catalogRevisionApi";

const emptyForm: CardTypePayload = { code: "", name: "", description: "", isReturnRequired: true };

export function CardTypeListPage() {
  const { user } = useAuth();
  const toast = useToast();
  const partner = hasAnyPermission(user, ["PARKING_SCOPE_PARTNER"]) && !hasAnyPermission(user, ["PARKING_SCOPE_PLATFORM"]);
  const canCreate = partner && hasAnyPermission(user, ["CARD_TYPE_CREATE_ALL"]);
  const canUpdate = partner && hasAnyPermission(user, ["CARD_TYPE_UPDATE_ALL"]);
  const canDeactivate = partner && hasAnyPermission(user, ["CARD_TYPE_DELETE_ALL"]);
  const [sources, setSources] = useState<CardTypeResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState("");
  const [search, setSearch] = useState("");
  const [status, setStatus] = useState("all");
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(10);
  const [detail, setDetail] = useState<CardTypeResponse | null>(null);
  const [editing, setEditing] = useState<CardTypeResponse | null>(null);
  const [formOpen, setFormOpen] = useState(false);
  const [form, setForm] = useState<CardTypePayload>(emptyForm);
  const [saving, setSaving] = useState(false);
  const [deactivating, setDeactivating] = useState<CardTypeResponse | null>(null);
  const revisions = useCatalogRevisionList("CARD_TYPE");
  const load = async () => {
    setLoading(true); setLoadError("");
    try { setSources(await fetchCardTypes(null)); }
    catch (failure) { setLoadError(failure instanceof Error ? failure.message : "Không thể tải loại thẻ."); }
    finally { setLoading(false); }
  };
  useEffect(() => { void load(); }, []);
  const rows = withRevisionRows(sources.map((source) => ({ ...source, id: source.cardTypeId, revision: undefined as CatalogRevision | undefined })), revisions.revisions, (source, item) => ({
    ...source, id: revisionRowId(item), cardTypeId: revisionRowId(item), revision: item, isActive: false,
    code: item.fields.code ?? source.code, name: item.fields.name ?? source.name,
    description: item.fields.description ?? null, isReturnRequired: item.fields.isReturnRequired === "true",
  })).filter((row) => `${row.code} ${row.name}`.toLowerCase().includes(search.trim().toLowerCase())
    && (status === "all" || (status === "draft" ? Boolean(row.revision) : status === "active" ? row.isActive && !row.revision : !row.isActive && !row.revision)));
  const totalPages = Math.max(1, Math.ceil(rows.length / pageSize));
  const currentPage = Math.min(page, totalPages);
  const offset = (currentPage - 1) * pageSize;
  const pageRows = rows.slice(offset, offset + pageSize);
  const openForm = (item?: CardTypeResponse) => {
    setEditing(item ?? null); setForm(item ? { code: item.code, name: item.name, description: item.description ?? "", isReturnRequired: Boolean(item.isReturnRequired) } : { ...emptyForm });
    setDetail(null); setFormOpen(true);
  };
  const save = async (event: FormEvent) => {
    event.preventDefault();
    if (saving || !(editing ? canUpdate : canCreate)) return;
    setSaving(true);
    try {
      await saveCardType({ ...form, code: form.code.trim().toUpperCase(), name: form.name.trim(), description: form.description?.trim() || null }, editing?.cardTypeId);
      setFormOpen(false); toast.success(editing ? "Đã cập nhật loại thẻ." : "Đã tạo loại thẻ."); await load();
    } catch (failure) { toast.error(failure instanceof Error ? failure.message : "Không thể lưu loại thẻ."); }
    finally { setSaving(false); }
  };
  return <main className="tw-px-4 tw-py-4 lg:tw-px-5">
    <Card className="tw-mx-auto tw-w-[min(100%,1560px)] tw-rounded-vm-lg tw-border tw-border-solid !tw-border-vm-slate-100 tw-p-5">
      <header className="tw-flex tw-flex-wrap tw-items-start tw-justify-between tw-gap-4">
        <div><h1 className="tw-m-0 tw-text-vm-page-title tw-font-black tw-text-vm-slate-900">Loại thẻ</h1>
          <p className="tw-mb-0 tw-mt-2 tw-text-sm tw-font-semibold tw-text-vm-slate-500">Quản lý loại thẻ và quy định trả thẻ dùng trong vận hành bãi xe.</p></div>
        <div className="tw-ml-auto tw-flex tw-flex-wrap tw-items-center tw-justify-end tw-gap-2">
          <Button variant="secondary" disabled={loading || revisions.loading} onClick={() => { void load(); void revisions.refresh(); }}><i className="fas fa-sync-alt" />Làm mới</Button>
          {canCreate ? <Button onClick={() => openForm()}><i className="fas fa-plus" />Thêm loại thẻ</Button> : null}
        </div>
      </header>
      <InfoBanner className="tw-mt-5" title="Danh mục loại thẻ dùng chung" description="Thay đổi áp dụng cho các bãi đang sử dụng loại thẻ. Khi còn thẻ hoạt động, không thể ngưng dùng, đổi mã hoặc yêu cầu trả thẻ. Lịch sử thẻ được giữ nguyên." icon={<i className="fas fa-info-circle" />} />
      <div className="tw-mt-5 tw-grid tw-items-end tw-gap-3 sm:tw-grid-cols-[minmax(240px,1fr)_240px]">
        <SearchInput aria-label="Tìm loại thẻ" placeholder="Tìm mã hoặc tên loại thẻ..." value={search} onChange={(value) => { setSearch(value); setPage(1); }} />
        <SelectMenu label="Trạng thái" ariaLabel="Trạng thái" value={status} onChange={(value) => { setStatus(value); setPage(1); }} options={[{ value: "all", label: "Tất cả" }, { value: "active", label: "Đang áp dụng" }, { value: "draft", label: "Nháp / Chờ duyệt" }, { value: "inactive", label: "Ngưng sử dụng" }]} />
      </div>
      {loadError ? <p role="alert" className="tw-mt-4 tw-rounded-vm-md tw-bg-red-50 tw-p-3 tw-text-sm tw-text-red-700">{loadError}</p> : null}
      <RevisionListNotice loading={revisions.loading} error={revisions.error} onRetry={() => void revisions.refresh()} />
      <div className="tw-mt-5 tw-overflow-hidden tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100">
        <div className="tw-overflow-x-auto"><table className="tw-w-full tw-text-left tw-text-sm tw-text-vm-slate-700">
          <thead className="tw-bg-vm-slate-25 tw-text-vm-slate-900"><tr>{["Mã loại thẻ", "Tên loại thẻ", "Yêu cầu trả thẻ", "Trạng thái", "Thao tác"].map((label) => <th key={label} className="tw-whitespace-nowrap tw-p-4 tw-font-extrabold">{label}</th>)}</tr></thead>
          <tbody>{loading ? <tr><td colSpan={5} className="tw-p-8 tw-text-center" role="status">Đang tải loại thẻ...</td></tr> : pageRows.length === 0 ? <tr><td colSpan={5} className="tw-p-10 tw-text-center tw-text-vm-slate-500">Chưa có loại thẻ phù hợp.</td></tr> : pageRows.map((row) => <tr key={row.id} className="tw-border-0 tw-border-t tw-border-solid tw-border-vm-slate-100 tw-cursor-pointer hover:tw-bg-vm-slate-25" onClick={() => row.revision ? revisions.open(row.revision.revisionId) : setDetail(row)}>
            <td className="tw-p-4 tw-font-bold">{row.code}</td><td className="tw-p-4 tw-font-semibold"><span>{row.name}</span>{row.revision ? <small className="tw-block tw-text-vm-primary">Bản thay thế</small> : null}</td><td className="tw-p-4">{row.isReturnRequired ? "Có" : "Không"}</td>
            <td className="tw-p-4">{row.revision ? <CatalogRevisionBadge item={row.revision} /> : <Badge tone={row.isActive ? "success" : "neutral"}>{row.isActive ? "Đang áp dụng" : "Ngưng sử dụng"}</Badge>}</td>
            <td className="tw-p-4">{row.revision ? <CatalogRevisionRowAction item={row.revision} onOpen={() => revisions.open(row.revision!.revisionId)} /> : <Button variant="ghost" size="sm" onClick={() => setDetail(row)}>Chi tiết</Button>}</td>
          </tr>)}</tbody>
        </table></div>
        <PaginationFooter currentPage={currentPage} pageSize={pageSize} totalPages={totalPages} totalRecords={rows.length} startIndex={rows.length ? offset + 1 : 0} endIndex={Math.min(offset + pageSize, rows.length)} onPageChange={setPage} onPageSizeChange={(size) => { setPageSize(size); setPage(1); }} />
      </div>
    </Card>
    <Drawer open={Boolean(detail)} onClose={() => setDetail(null)} title="Chi tiết loại thẻ" actions={detail ? <div className="tw-flex tw-flex-wrap tw-gap-2">
      {canUpdate ? detail.isActive ? <CreateRevisionButton kind="CARD_TYPE" sourceId={detail.cardTypeId} onCreated={(item) => { setDetail(null); setStatus("draft"); revisions.created(item); }} /> : <Button onClick={() => openForm(detail)}>Chỉnh sửa</Button> : null}
      {canDeactivate && detail.isActive ? <Button variant="danger" onClick={() => setDeactivating(detail)}>Ngưng sử dụng</Button> : null}
    </div> : undefined}>
      {detail ? <dl className="tw-grid tw-gap-4 tw-text-sm"><div><dt className="tw-font-bold tw-text-vm-slate-500">Mã loại thẻ</dt><dd className="tw-mb-0 tw-mt-1">{detail.code}</dd></div><div><dt className="tw-font-bold tw-text-vm-slate-500">Tên loại thẻ</dt><dd className="tw-mb-0 tw-mt-1">{detail.name}</dd></div><div><dt className="tw-font-bold tw-text-vm-slate-500">Mô tả</dt><dd className="tw-mb-0 tw-mt-1 tw-whitespace-pre-wrap">{detail.description || "—"}</dd></div><div><dt className="tw-font-bold tw-text-vm-slate-500">Yêu cầu trả thẻ</dt><dd className="tw-mb-0 tw-mt-1">{detail.isReturnRequired ? "Có" : "Không"}</dd></div></dl> : null}
    </Drawer>
    <Drawer open={formOpen} onClose={() => { if (!saving) setFormOpen(false); }} title={editing ? "Chỉnh sửa loại thẻ" : "Thêm loại thẻ"} description="Luồng cấp thẻ tự động hiện hỗ trợ mã REGISTERED và VISITOR. Các mã khác được lưu vào danh mục để cấu hình thêm nghiệp vụ." actions={<Button type="submit" form="card-type-form" loading={saving}>Lưu loại thẻ</Button>}>
      <form id="card-type-form" className="tw-grid tw-gap-4 tw-text-sm tw-font-semibold tw-text-vm-slate-700" onSubmit={(event) => void save(event)}>
        <label className="tw-grid tw-gap-2">Mã loại thẻ<Input required maxLength={50} pattern="[A-Za-z0-9_-]+" value={form.code} onChange={(event) => setForm({ ...form, code: event.target.value })} /></label>
        <label className="tw-grid tw-gap-2">Tên loại thẻ<Input required maxLength={100} value={form.name} onChange={(event) => setForm({ ...form, name: event.target.value })} /></label>
        <label className="tw-grid tw-gap-2">Mô tả<Input value={form.description ?? ""} onChange={(event) => setForm({ ...form, description: event.target.value })} /></label>
        <SelectMenu label="Yêu cầu trả thẻ" ariaLabel="Yêu cầu trả thẻ" value={String(form.isReturnRequired)} options={[{ value: "true", label: "Có" }, { value: "false", label: "Không" }]} onChange={(value) => setForm({ ...form, isReturnRequired: value === "true" })} />
      </form>
    </Drawer>
    <ConfirmDialog open={Boolean(deactivating)} title="Ngưng sử dụng loại thẻ?" message={`Loại thẻ ${deactivating?.name ?? ""} sẽ không dùng để cấp thẻ mới. Thẻ và lịch sử liên quan được giữ nguyên; thao tác bị chặn nếu còn thẻ hoạt động.`} confirmLabel="Ngưng sử dụng" cancelLabel="Hủy" tone="danger" loading={saving} onCancel={() => { if (!saving) setDeactivating(null); }} onConfirm={() => {
      if (!deactivating || saving || !canDeactivate) return;
      setSaving(true);
      void deactivateCardType(deactivating.cardTypeId).then(() => { setDeactivating(null); setDetail(null); toast.success("Đã ngưng sử dụng loại thẻ."); return load(); }).catch((failure: unknown) => toast.error(failure instanceof Error ? failure.message : "Không thể ngưng sử dụng loại thẻ.")).finally(() => setSaving(false));
    }} />
    <CatalogRevisionDrawer kind="CARD_TYPE" revisionId={revisions.openId} onClose={revisions.close} onChanged={(item) => { revisions.update(item); if (item.state === "PUBLISHED") { setStatus("active"); void load(); } }} />
  </main>;
}
