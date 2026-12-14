import { useEffect, useMemo, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { Button, Drawer, useToast } from "@/components/ui";
import { apiClient, type ApiDownload } from "@/core/api/apiClient";
import { useAuth } from "@/core/auth/useAuth";
import { usePlatformMonitoringScope } from "@/shared/monitoring/PlatformMonitoringScope";
type ApiResponse<T> = { data: T; success: boolean; message: string };

type Column = { key: string; label: string };
type Dataset = { id: string; title: string; path: string; method: string; scopeField?: string; columns: Column[] };
export type ExportFilter = { fields: string[]; operator: "eq" | "in" | "contains" | "gte" | "lte" | "empty" | "notEmpty" | "effectiveOn"; values: string[] };
export type ExportSource = {
  dataset: string;
  params?: Record<string, string | number | boolean | null | undefined>;
  /** Fixed parent/monitoring scope; these parameters survive the 'all' option. */
  context?: Record<string, string | number | boolean | null | undefined>;
  query?: Record<string, string | number | boolean | null | undefined>;
  filters?: ExportFilter[];
  columnKeys?: string[];
  contextFilters?: ExportFilter[];
  pageKeys: readonly (string | number)[];
  body?: unknown;
  disabled?: boolean;
};

export function exportEq(field: string, value: unknown, empty = "all"): ExportFilter[] {
  return value == null || value === "" || value === empty ? [] : [{ fields: [field], operator: "eq", values: [String(value)] }];
}
export function exportSearch(fields: string[], keyword: string): ExportFilter[] {
  return keyword.trim() ? [{ fields, operator: "contains", values: [keyword.trim()] }] : [];
}

export function buildExportPath(dataset: Dataset, source: ExportSource, scope: string, format: string, columns: string[]) {
  const path = dataset.path.replace(/^\/api(?=\/)/, "").replace(/\{(\w+)\}/g, (_, key: string) => {
    const value = source.params?.[key];
    if (value == null || value === "") throw new Error("Vui lòng chọn dữ liệu cần xuất.");
    return encodeURIComponent(String(value));
  });
  const query = new URLSearchParams();
  const parameters = { ...(scope === "all" ? {} : source.query), ...source.context };
  Object.entries(parameters).forEach(([key, value]) => { if (value != null && value !== "") query.set(key, String(value)); });
  query.set("exportDataset", dataset.id);
  query.set("exportFormat", format);
  query.set("exportScope", scope);
  query.set("exportColumns", JSON.stringify(columns));
  if (scope === "page") query.set("exportRows", JSON.stringify(source.pageKeys.map(String)));
  if (scope !== "all") query.set("exportFilters", JSON.stringify(source.filters ?? []));
  query.set("exportContext", JSON.stringify(source.contextFilters ?? []));
  return `${path}?${query}`;
}

let catalogCache: { access: string; value: Promise<Dataset[]> } | undefined;
function getCatalog(access: string) {
  if (catalogCache?.access !== access) {
    const value = apiClient<ApiResponse<Dataset[]>>("/data-exports/catalog").then(response => Array.isArray(response.data) ? response.data : []);
    catalogCache = { access, value };
    void value.catch(() => { if (catalogCache?.value === value) catalogCache = undefined; });
  }
  return catalogCache!.value;
}

export function ListExportButton({ source, sources, label = "Xuất dữ liệu" }: {
  source?: ExportSource; sources?: ExportSource[]; label?: string;
}) {
  const { user } = useAuth();
  const monitoring = usePlatformMonitoringScope();
  const toast = useToast();
  const [catalog, setCatalog] = useState<Dataset[]>([]);
  const [catalogError, setCatalogError] = useState("");
  const [open, setOpen] = useState(false);
  const [selectedId, setSelectedId] = useState("");
  const [format, setFormat] = useState("excel");
  const [scope, setScope] = useState("filtered");
  const [columns, setColumns] = useState<string[]>([]);
  const [count, setCount] = useState<number | null>(null);
  const [countLoading, setCountLoading] = useState(false);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const abortRef = useRef<AbortController | null>(null);
  const access = `${user?.id ?? ""}:${user?.accessRevision ?? ""}:${user?.permissionCodes?.join(",") ?? ""}`;
  const candidates = sources ?? (source ? [source] : []);
  const available = candidates.filter(candidate => catalog.some(dataset => dataset.id === candidate.dataset));
  const selectedSource = available.find(candidate => candidate.dataset === selectedId) ?? available[0];
  const baseDataset = catalog.find(candidate => candidate.id === selectedSource?.dataset);
  const dataset = baseDataset && selectedSource?.columnKeys
    ? { ...baseDataset, columns: baseDataset.columns.filter(column => selectedSource.columnKeys!.includes(column.key)) }
    : baseDataset;
  // Capture scalar input so unrelated page renders cannot restart requests or reset column choices.
  const contextFilters: ExportFilter[] = [...(selectedSource?.contextFilters ?? [])];
  if (dataset?.scopeField === "parkingLotId" && monitoring.permittedLotIds) {
    contextFilters.push({ fields: ["parkingLotId"], operator: "in", values: [...monitoring.permittedLotIds] });
  } else if (dataset?.scopeField === "organizationId" && monitoring.scope.level !== "ALL") {
    contextFilters.push({ fields: ["organizationId"], operator: "eq", values: [monitoring.scope.organizationId] });
  }
  const effectiveSource = selectedSource ? { ...selectedSource, contextFilters } : undefined;
  const inputKey = JSON.stringify(effectiveSource);
  const stableSource = useMemo(() => effectiveSource, [inputKey]);

  useEffect(() => {
    let active = true;
    setCatalog([]);
    setOpen(false);
    if (!user) return;
    void getCatalog(access).then(result => { if (active) { setCatalog(result); setCatalogError(""); } })
      .catch(cause => { if (active) setCatalogError(cause instanceof Error ? cause.message : "Không tải được quyền xuất dữ liệu."); });
    return () => { active = false; abortRef.current?.abort(); };
  }, [access]);

  const columnKey = dataset?.columns.map(column => column.key).join(",");
  useEffect(() => { if (dataset) setColumns(dataset.columns.map(column => column.key)); }, [dataset?.id, columnKey]);

  useEffect(() => {
    setError(""); setCount(null);
    if (!open || !dataset || !stableSource || stableSource.disabled) return;
    const controller = new AbortController();
    setCountLoading(true);
    const timer = window.setTimeout(() => {
      void Promise.resolve().then(() => apiClient<ApiResponse<{ count: number }>>(buildExportPath(dataset, stableSource, scope, "count", dataset.columns.map(column => column.key)), { signal: controller.signal, method: dataset.method, body: stableSource.body }))
        .then(result => { if (!controller.signal.aborted) setCount(result.data.count); })
        .catch(cause => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : "Không đếm được dữ liệu xuất."); })
        .finally(() => { if (!controller.signal.aborted) setCountLoading(false); });
    }, 200);
    return () => { window.clearTimeout(timer); controller.abort(); };
  }, [open, dataset?.id, scope, inputKey]);

  async function download() {
    if (!dataset || !stableSource || !columns.length || busy) return;
    const controller = new AbortController(); abortRef.current = controller;
    setBusy(true); setError("");
    try {
      const file = await apiClient<ApiDownload>(buildExportPath(dataset, stableSource, scope, format, columns), {
        method: dataset.method, body: stableSource.body, responseType: "download", signal: controller.signal,
      });
      if (controller.signal.aborted) return;
      if (!(file.blob instanceof Blob)) throw new Error("Máy chủ chưa trả về file xuất dữ liệu.");
      const url = URL.createObjectURL(file.blob);
      const link = document.createElement("a"); link.href = url; link.download = file.filename;
      document.body.appendChild(link); link.click(); link.remove();
      window.setTimeout(() => URL.revokeObjectURL(url), 1000);
      toast.success(`Đã xuất ${file.rowCount.toLocaleString("vi-VN")} bản ghi.`, "Xuất dữ liệu thành công");
      setOpen(false);
    } catch (cause) {
      if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : "Không thể xuất dữ liệu.");
    } finally { setBusy(false); abortRef.current = null; }
  }

  if (!available.length) return catalogError ? <span className="tw-text-xs tw-text-red-600" role="status">{catalogError}</span> : null;
  return <>
    <Button className="!tw-flex tw-ml-auto tw-w-fit tw-justify-self-end tw-self-end" variant="secondary" disabled={available.every(candidate => candidate.disabled)} onClick={() => { setError(""); setOpen(true); }}>
      <i className="fas fa-download" aria-hidden="true" />{label}<i className="fas fa-chevron-down tw-text-xs" aria-hidden="true" />
    </Button>
    {createPortal(<Drawer open={open} onClose={() => { abortRef.current?.abort(); setOpen(false); }} title={dataset?.title ?? label} width="md"
      description="Chọn định dạng, phạm vi và các cột cần có trong file. Bảng trên trang giữ nguyên."
      actions={<div className="tw-flex tw-justify-end tw-gap-3"><Button variant="secondary" onClick={() => { abortRef.current?.abort(); setOpen(false); }}>Hủy</Button>
        <Button disabled={!columns.length || !count || countLoading || !!selectedSource?.disabled} loading={busy} onClick={() => void download()}><i className="fas fa-file-export" aria-hidden="true" />Xuất file</Button></div>}>
      <div className="tw-grid tw-gap-6">
        {available.length > 1 ? <label className="tw-grid tw-gap-2 tw-text-sm tw-font-bold">Danh sách dữ liệu
          <select className="tw-rounded-lg tw-border tw-border-solid tw-border-slate-200 tw-bg-white tw-p-3" value={dataset?.id} disabled={busy} onChange={event => setSelectedId(event.target.value)}>
            {available.map(candidate => <option key={candidate.dataset} value={candidate.dataset} disabled={candidate.disabled}>{catalog.find(item => item.id === candidate.dataset)?.title.replace(/^Xuất /, "")}</option>)}
          </select></label> : null}
        <fieldset disabled={busy} className="tw-m-0 tw-border-0 tw-p-0"><legend className="tw-mb-3 tw-text-sm tw-font-extrabold">Định dạng file</legend>
          <div className="tw-grid tw-grid-cols-3 tw-gap-2">{[["excel", "Excel"], ["csv", "CSV"], ["pdf", "PDF"]].map(([value, text]) =>
            <label className={`tw-cursor-pointer tw-rounded-lg tw-border tw-border-solid tw-p-3 tw-text-center tw-text-sm tw-font-bold ${format === value ? "tw-border-blue-500 tw-bg-blue-50 tw-text-blue-700" : "tw-border-slate-200"}`} key={value}>
              <input className="tw-sr-only" type="radio" name="export-format" checked={format === value} onChange={() => setFormat(value)} />{text}
            </label>)}</div>
        </fieldset>
        <fieldset disabled={busy} className="tw-m-0 tw-grid tw-gap-2 tw-border-0 tw-p-0"><legend className="tw-mb-3 tw-text-sm tw-font-extrabold">Phạm vi dữ liệu</legend>
          {[["page", "Trang hiện tại", "Các dòng đang hiển thị trong danh sách"], ["filtered", "Theo bộ lọc hiện tại", "Tất cả kết quả khớp bộ lọc, trên mọi trang"], ["all", "Toàn bộ danh sách", "Toàn bộ dữ liệu trong phạm vi bạn được phép xem"]].map(([value, text, help]) =>
            <label className={`tw-flex tw-cursor-pointer tw-items-start tw-gap-3 tw-rounded-lg tw-border tw-border-solid tw-p-3 ${scope === value ? "tw-border-blue-500 tw-bg-blue-50" : "tw-border-slate-200"}`} key={value}>
              <input className="tw-mt-1" type="radio" name="export-scope" checked={scope === value} onChange={() => setScope(value)} />
              <span><strong className="tw-block tw-text-sm">{text}</strong><span className="tw-mt-1 tw-block tw-text-xs tw-text-slate-500">{help}</span></span>
            </label>)}
        </fieldset>
        <fieldset disabled={busy} className="tw-m-0 tw-grid tw-gap-2 tw-border-0 tw-p-0"><legend className="tw-mb-3 tw-text-sm tw-font-extrabold">Trường dữ liệu đi kèm</legend>
          <div className="tw-mb-1 tw-flex tw-gap-3"><button className="tw-border-0 tw-bg-transparent tw-p-0 tw-text-xs tw-font-bold tw-text-blue-600" type="button" onClick={() => setColumns(dataset?.columns.map(column => column.key) ?? [])}>Chọn tất cả</button>
            <button className="tw-border-0 tw-bg-transparent tw-p-0 tw-text-xs tw-font-bold tw-text-slate-500" type="button" onClick={() => setColumns([])}>Bỏ chọn tất cả</button></div>
          {dataset?.columns.map(column => <label className="tw-flex tw-cursor-pointer tw-items-center tw-gap-3 tw-rounded-lg tw-border tw-border-solid tw-border-slate-200 tw-p-3 tw-text-sm" key={column.key}>
            <input type="checkbox" checked={columns.includes(column.key)} onChange={event => setColumns(current => event.target.checked ? dataset.columns.filter(item => item.key === column.key || current.includes(item.key)).map(item => item.key) : current.filter(key => key !== column.key))} />{column.label}
          </label>)}
          {!columns.length ? <p className="tw-m-0 tw-text-xs tw-text-red-600">Vui lòng chọn ít nhất một cột.</p> : null}
        </fieldset>
        <div className="tw-rounded-lg tw-bg-blue-50 tw-p-4" aria-live="polite"><span className="tw-text-sm tw-text-slate-600">Sẵn sàng xuất</span>
          <strong className="tw-mt-1 tw-block tw-text-xl tw-text-slate-900">{countLoading ? "Đang đếm dữ liệu…" : `${(count ?? 0).toLocaleString("vi-VN")} bản ghi`}</strong>
        </div>
        {error ? <p role="alert" className="tw-m-0 tw-rounded-lg tw-bg-red-50 tw-p-3 tw-text-sm tw-text-red-700">{error}</p> : null}
      </div>
    </Drawer>, document.body)}
  </>;
}
