import { useEffect, useState } from "react";
import { Button, Modal } from "@/components/ui";
import { SelectMenu } from "@/shared/components/ui/SelectMenu";

type Field = {
  id: string;
  label: string;
  type: "text" | "number" | "date";
  allowEmpty?: boolean;
  integer?: boolean;
  unit?: string;
};

type BulkEditDialogProps = {
  open: boolean;
  count: number;
  itemLabel: string;
  fields: Field[];
  busy: boolean;
  onClose: () => void;
  onSave: (field: string, value: string) => Promise<void>;
};

export function BulkEditDialog({ open, count, itemLabel, fields, busy, onClose, onSave }: BulkEditDialogProps) {
  const firstFieldId = fields[0]?.id ?? "";
  const [fieldId, setFieldId] = useState(firstFieldId);
  const [value, setValue] = useState("");
  useEffect(() => {
    if (open) {
      setFieldId(firstFieldId);
      setValue("");
    }
  }, [open, firstFieldId]);

  const field = fields.find((item) => item.id === fieldId);
  const number = Number(value);
  const valid = Boolean(field && (field.allowEmpty || value.trim()) && (field.type !== "number"
    || (Number.isFinite(number) && number >= 0 && (!field.integer || Number.isSafeInteger(number)))));
  const clearing = Boolean(field?.allowEmpty && value === "");
  const fieldName = field?.label.toLocaleLowerCase("vi") ?? "giá trị";
  const inputLabel = `${field?.label ?? "Giá trị"} mới${field?.unit ? ` (${field.unit})` : ""}`;

  return (
    <Modal
      open={open}
      title={`Sửa hàng loạt ${count} ${itemLabel}`}
      description={`Cập nhật cùng một giá trị cho các ${itemLabel} đã chọn.`}
      onClose={() => { if (!busy) onClose(); }}
      actions={
        <div className="tw-flex tw-flex-wrap tw-justify-end tw-gap-2">
          <Button variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button>
          <Button className="tw-max-w-full !tw-whitespace-normal" disabled={!valid || count === 0} loading={busy} onClick={() => void onSave(fieldId, value)}>
            {clearing ? "Xóa" : "Cập nhật"} {fieldName}
          </Button>
        </div>
      }
    >
      <div className="tw-grid tw-gap-4">
        <label className="tw-m-0 tw-grid tw-gap-2">
          <span>Trường sẽ thay đổi</span>
          <SelectMenu ariaLabel="Trường sẽ thay đổi" value={fieldId} disabled={busy || fields.length === 1}
            options={fields.map((item) => ({ value: item.id, label: item.label }))}
            onChange={(id) => { setFieldId(id); setValue(""); }} />
        </label>
        <label className="tw-m-0 tw-grid tw-gap-2">
          <span>{inputLabel}</span>
          <input aria-label={inputLabel} placeholder={field?.type === "text" ? `Nhập ${fieldName} mới` : undefined}
            className="tw-min-h-11 tw-min-w-0 tw-w-full tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-200 tw-px-3"
            type={field?.type ?? "text"} min={field?.type === "number" ? 0 : undefined} step={field?.integer ? 1 : "any"}
            maxLength={500} disabled={busy} value={value} onChange={(event) => setValue(event.target.value)} />
        </label>
        <div className="tw-rounded-vm-md tw-border tw-border-solid tw-border-blue-100 tw-bg-blue-50 tw-p-3 tw-text-sm tw-text-vm-slate-700" aria-live="polite">
          <p className="tw-m-0">Sẽ {clearing ? "xóa giá trị của" : "cập nhật"} trường <strong>“{field?.label}”</strong> cho cả <strong>{count} {itemLabel}</strong> đã chọn.</p>
          {clearing ? <p className="tw-mb-0 tw-mt-2 tw-font-semibold tw-text-amber-700">Ô nhập đang để trống. Giá trị hiện tại của trường này sẽ được xóa.</p> : null}
        </div>
      </div>
    </Modal>
  );
}
