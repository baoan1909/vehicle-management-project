import { useEffect, useState } from "react";
import { Button, useToast } from "@/components/ui";
import { SelectMenu } from "@/shared/components/ui/SelectMenu";
import { Drawer } from "@/shared/components/ui/Drawer";
import { fetchCardTypes, type CardTypeResponse } from "@/features/cards/api/cardApi";
import { useCatalogRevisionList, revisionRowId } from "@/features/catalog-revisions/useCatalogRevisionList";
import { withRevisionRows } from "@/features/catalog-revisions/revisionListRows";
import { CreateRevisionButton } from "@/features/catalog-revisions/components/CreateRevisionButton";
import { CatalogRevisionDrawer } from "@/features/catalog-revisions/components/CatalogRevisionDrawer";
import { CatalogRevisionBadge, CatalogRevisionRowAction, RevisionListNotice } from "@/features/catalog-revisions/components/CatalogRevisionRow";
import type { CatalogRevision } from "@/features/catalog-revisions/api/catalogRevisionApi";

export function CardTypeListPage() {
  const toast = useToast();
  const [sources, setSources] = useState<CardTypeResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState("");
  const [status, setStatus] = useState("all");
  const [detail, setDetail] = useState<CardTypeResponse | null>(null);
  const revisions = useCatalogRevisionList("CARD_TYPE");
  const load = async () => {
    setLoading(true);
    try { setSources(await fetchCardTypes(null)); }
    catch (failure) { toast.error(failure instanceof Error ? failure.message : "Không thể tải loại thẻ."); }
    finally { setLoading(false); }
  };
  useEffect(() => { void load(); }, []);
  const rows = withRevisionRows(sources.map((source) => ({ ...source, id: source.cardTypeId, revision: undefined as CatalogRevision | undefined })), revisions.revisions, (source, item) => ({
    ...source, id: revisionRowId(item), cardTypeId: revisionRowId(item), revision: item, isActive: false,
    code: item.fields.code ?? source.code, name: item.fields.name ?? source.name,
    description: item.fields.description ?? null, isReturnRequired: item.fields.isReturnRequired === "true",
  })).filter((row) => `${row.code} ${row.name}`.toLowerCase().includes(search.trim().toLowerCase())
    && (status === "all" || (status === "draft" ? Boolean(row.revision) : status === "active" ? row.isActive && !row.revision : !row.isActive && !row.revision)));
  return <main className="tw-space-y-4 tw-p-5">
    <h1 className="tw-m-0 tw-text-2xl tw-font-bold">Loại thẻ</h1>
    <div className="tw-grid tw-gap-4 sm:tw-grid-cols-2">
      <label className="tw-grid tw-gap-2 tw-text-sm tw-font-semibold">Tìm loại thẻ<input className="tw-rounded-lg tw-border tw-border-solid tw-border-slate-200 tw-p-3" value={search} onChange={(event) => setSearch(event.target.value)} /></label>
      <SelectMenu label="Trạng thái" ariaLabel="Trạng thái" value={status} onChange={setStatus} options={[{ value: "all", label: "Tất cả" }, { value: "active", label: "Đang áp dụng" }, { value: "draft", label: "Nháp / Chờ duyệt" }, { value: "inactive", label: "Ngừng dùng" }]} />
    </div>
    <RevisionListNotice loading={revisions.loading} error={revisions.error} onRetry={() => void revisions.refresh()} />
    <div className="tw-overflow-x-auto tw-rounded-xl tw-border tw-border-solid tw-border-slate-200 tw-bg-white">
      <table className="tw-w-full tw-text-left tw-text-sm"><thead><tr>{["Mã", "Tên loại thẻ", "Trả thẻ", "Trạng thái", "Thao tác"].map((label) => <th key={label} className="tw-p-4">{label}</th>)}</tr></thead>
        <tbody>{loading ? <tr><td colSpan={5} className="tw-p-5">Đang tải...</td></tr> : rows.length === 0 ? <tr><td colSpan={5} className="tw-p-5">Chưa có loại thẻ phù hợp.</td></tr> : rows.map((row) => <tr key={row.id} className="tw-border-0 tw-border-t tw-border-solid tw-border-slate-100" onClick={() => row.revision ? revisions.open(row.revision.revisionId) : setDetail(row)}>
          <td className="tw-p-4">{row.code}</td><td className="tw-p-4"><span>{row.name}</span>{row.revision ? <small className="tw-block tw-text-blue-600">Bản thay thế</small> : null}</td><td className="tw-p-4">{row.isReturnRequired ? "Có" : "Không"}</td>
          <td className="tw-p-4">{row.revision ? <CatalogRevisionBadge item={row.revision} /> : row.isActive ? "Đang áp dụng" : "Ngừng dùng"}</td>
          <td className="tw-p-4">{row.revision ? <CatalogRevisionRowAction item={row.revision} onOpen={() => revisions.open(row.revision!.revisionId)} /> : <Button variant="ghost" size="sm" onClick={(event) => { event.stopPropagation(); setDetail(row); }}>Chi tiết</Button>}</td>
        </tr>)}</tbody>
      </table>
    </div>
    <Drawer open={Boolean(detail)} onClose={() => setDetail(null)} title="Chi tiết loại thẻ" actions={detail ? <CreateRevisionButton kind="CARD_TYPE" sourceId={detail.cardTypeId} active={Boolean(detail.isActive)} onCreated={(item) => { setDetail(null); setStatus("draft"); revisions.created(item); }} /> : undefined}>
      {detail ? <dl className="tw-space-y-4"><div><dt>Mã</dt><dd>{detail.code}</dd></div><div><dt>Tên</dt><dd>{detail.name}</dd></div><div><dt>Mô tả</dt><dd>{detail.description || "—"}</dd></div><div><dt>Yêu cầu trả thẻ</dt><dd>{detail.isReturnRequired ? "Có" : "Không"}</dd></div></dl> : null}
    </Drawer>
    <CatalogRevisionDrawer kind="CARD_TYPE" revisionId={revisions.openId} onClose={revisions.close} onChanged={(item) => { revisions.update(item); if (item.state === "PUBLISHED") { setStatus("active"); void load(); } }} />
  </main>;
}
