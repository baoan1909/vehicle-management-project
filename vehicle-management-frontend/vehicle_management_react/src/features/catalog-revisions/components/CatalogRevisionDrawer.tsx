import { useEffect, useState } from "react";
import { Button, useToast } from "@/components/ui";
import { Drawer } from "@/shared/components/ui/Drawer";
import { SelectMenu } from "@/shared/components/ui/SelectMenu";
import { useAuth } from "@/core/auth/useAuth";
import { hasAnyPermission } from "@/shared/auth/permissions";
import { isApiError } from "@/core/api/apiError";
import { applicationLocalDateTimeToIso, formatApplicationDateTime, toApplicationLocalDateTimeInput } from "@/shared/time/applicationTime";
import { getCatalogRevision, saveCatalogRevision, transitionCatalogRevision, type CatalogRevision, type RevisionKind } from "../api/catalogRevisionApi";
import { revisionFields, revisionLabels, type RevisionField } from "./revisionFields";
import { CatalogRevisionBadge } from "./CatalogRevisionRow";

const inputClass = "tw-w-full tw-rounded-lg tw-border tw-border-solid tw-border-slate-200 tw-bg-white tw-px-3 tw-py-2 tw-text-slate-900 disabled:tw-bg-slate-50";
function beforeValue(field: RevisionField, value?: string | null) {
  if (value == null || value === "") return "Chưa thiết lập";
  if (field.type === "boolean") return value === "true" ? "Có" : "Không";
  if (field.type === "datetime-local") return formatApplicationDateTime(value);
  return field.options?.find((option) => option.value === value)?.label ?? value;
}

export function CatalogRevisionDrawer({ kind, revisionId, onClose, onChanged }: {
  kind: RevisionKind; revisionId: string | null; onClose: () => void; onChanged: (item: CatalogRevision) => void;
}) {
  const { user } = useAuth();
  const toast = useToast();
  const [item, setItem] = useState<CatalogRevision | null>(null);
  const [fields, setFields] = useState<CatalogRevision["fields"]>({});
  const [note, setNote] = useState("");
  const [loading, setLoading] = useState(false);
  const [busy, setBusy] = useState(false);
  const [stale, setStale] = useState(false);
  const [error, setError] = useState("");
  const [reload, setReload] = useState(0);
  const hasRead = hasAnyPermission(user, [`${kind}_READ_ALL`]);
  const hasUpdate = hasAnyPermission(user, [`${kind}_UPDATE_ALL`])
    && (kind !== "CARD_TYPE" || hasAnyPermission(user, ["PARKING_SCOPE_PARTNER"]));
  useEffect(() => {
    let cancelled = false;
    setItem(null); setFields({}); setNote(""); setStale(false); setError("");
    if (!revisionId || !hasRead) { setLoading(false); return; }
    setLoading(true);
    // Open a fresh review snapshot; background list reloads never replace this revision.
    getCatalogRevision(kind, revisionId).then(({ data }) => {
      if (!cancelled) { setItem(data); setFields(data.fields); }
    }).catch((failure: unknown) => {
      if (!cancelled) setError(failure instanceof Error ? failure.message : "Không thể tải bản nháp.");
    }).finally(() => { if (!cancelled) setLoading(false); });
    return () => { cancelled = true; };
  }, [kind, revisionId, reload, hasRead]);
  const open = item?.state === "DRAFT" || item?.state === "PENDING";
  const canEdit = Boolean(hasUpdate && item?.canEdit && open && item.sourceCurrent && !stale);
  const canReview = Boolean(hasUpdate && item?.canPublish && item.state === "PENDING");
  const dirty = Boolean(item && JSON.stringify(fields) !== JSON.stringify(item.fields));
  const perform = async (action: "save" | "submit" | "publish" | "reject" | "cancel") => {
    if (!item || busy || stale || !hasUpdate) return;
    setBusy(true);
    try {
      const response = action === "save" ? await saveCatalogRevision(item, fields) : await transitionCatalogRevision(item, action, note);
      setItem(response.data); setFields(response.data.fields); setNote("");
      onChanged(response.data);
      toast.success(response.message);
      if (action === "publish" || action === "cancel") onClose();
    } catch (failure) {
      if (isApiError(failure) && failure.status === 409) setStale(true);
      toast.error(failure instanceof Error ? failure.message : "Không thể cập nhật bản nháp.");
    } finally { setBusy(false); }
  };
  return <Drawer open={Boolean(revisionId && hasRead)} onClose={() => { if (!busy) onClose(); }} width="xl"
    title={`Bản nháp thay thế · ${revisionLabels[kind]}`}
    description="Bản đang áp dụng được giữ nguyên đến khi bản thay thế được duyệt và xuất bản."
    actions={<div className="tw-flex tw-flex-wrap tw-gap-2">
      <Button variant="secondary" disabled={busy} onClick={onClose}>Đóng</Button>
      <Button variant="secondary" disabled={busy || loading} onClick={() => setReload((value) => value + 1)}>Tải lại</Button>
      {canEdit ? <Button disabled={busy || !dirty} onClick={() => void perform("save")}>Lưu bản nháp</Button> : null}
      {canEdit && item?.state === "DRAFT" ? <Button disabled={busy || dirty} onClick={() => void perform("submit")}>Gửi duyệt</Button> : null}
      {canReview ? <><Button disabled={busy || dirty || stale || !item?.sourceCurrent} onClick={() => void perform("publish")}>Duyệt và xuất bản</Button><Button variant="danger" disabled={busy || stale || !note.trim()} onClick={() => void perform("reject")}>Từ chối</Button></> : null}
      {hasUpdate && item?.canEdit && open ? <Button variant="secondary" disabled={busy || stale} onClick={() => void perform("cancel")}>Hủy bản nháp</Button> : null}
    </div>}>
    {loading ? <p role="status">Đang tải bản nháp...</p> : error ? <p role="alert" className="tw-text-red-700">{error}</p> : item ? <div className="tw-space-y-5">
      <div><h3 className="tw-m-0 tw-mb-2 tw-text-lg">{item.sourceName}</h3><CatalogRevisionBadge item={item} /><p className="tw-mb-0 tw-text-sm tw-text-slate-500">Phiên bản {item.revision}. Chỉ các trường dưới đây được thay đổi.</p></div>
      {stale || (open && !item.sourceCurrent) ? <div role="alert" className="tw-rounded-lg tw-bg-amber-50 tw-p-3 tw-text-sm tw-text-amber-800">Bản nháp hoặc bản đang áp dụng đã thay đổi. Hãy tải lại và kiểm tra phiên bản mới nhất trước khi tiếp tục.</div> : null}
      {item.note ? <p className="tw-text-sm tw-text-slate-600">Ghi chú: {item.note}</p> : null}
      <fieldset disabled={!canEdit || busy} className="tw-m-0 tw-grid tw-gap-4 tw-border-0 tw-p-0 sm:tw-grid-cols-2">
        {revisionFields[kind].map((field) => <div key={field.key}>
          {field.options || field.type === "boolean" ? <SelectMenu label={field.label} ariaLabel={field.label} value={fields[field.key] ?? ""} options={field.options ?? [{ value: "true", label: "Có" }, { value: "false", label: "Không" }]} disabled={!canEdit || busy} onChange={(value) => setFields((current) => ({ ...current, [field.key]: value }))} /> : <label className="tw-block tw-font-semibold">{field.label}<input className={`${inputClass} tw-mt-2`} type={field.type ?? "text"} step={field.type === "number" ? "any" : field.type === "time" ? "1" : undefined}
            value={field.type === "datetime-local" && fields[field.key] ? toApplicationLocalDateTimeInput(fields[field.key]!) ?? "" : fields[field.key] ?? ""}
            onChange={(event) => { const value = event.target.value; const converted = field.type === "datetime-local" && value ? applicationLocalDateTimeToIso(value.slice(0, 10), value.slice(11)) ?? value : value; setFields((current) => ({ ...current, [field.key]: converted || null })); }} /></label>}
          <p className="tw-mb-0 tw-mt-1 tw-break-words tw-text-xs tw-text-slate-500">Trước thay đổi: {beforeValue(field, item.originalFields[field.key])}</p>
        </div>)}
      </fieldset>
      {canReview ? <label className="tw-block tw-font-semibold">Ghi chú duyệt / lý do từ chối<textarea className={`${inputClass} tw-mt-2`} maxLength={2000} value={note} onChange={(event) => setNote(event.target.value)} disabled={busy || stale} /></label> : null}
      {dirty ? <p className="tw-text-sm tw-text-amber-700">Lưu thay đổi trước khi gửi duyệt hoặc xuất bản.</p> : null}
    </div> : null}
  </Drawer>;
}
