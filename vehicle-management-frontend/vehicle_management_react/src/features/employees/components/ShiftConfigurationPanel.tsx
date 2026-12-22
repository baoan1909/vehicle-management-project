import { useState } from "react";
import type { FormEvent } from "react";
import { useAuth } from "@/core/auth/useAuth";
import { hasAnyPermission } from "@/shared/auth/permissions";
import { Badge, Button, Card, SelectMenu, useToast } from "@/components/ui";
import {
  activateShiftTemplate, createShiftTemplate, deleteShiftTemplate, updateShiftTemplate,
  type ParkingLotApiResponse, type ShiftTemplateApiResponse,
} from "@/features/employees/api/shiftsApi";

type Props = {
  onChanged: () => Promise<void> | void;
  parkingLots: ParkingLotApiResponse[];
  selectedLot: string;
  shiftTemplates: ShiftTemplateApiResponse[];
};

export function ShiftConfigurationPanel({ onChanged, parkingLots, selectedLot, shiftTemplates }: Props) {
  const { user } = useAuth();
  const toast = useToast();
  const canCreate = hasAnyPermission(user, ["SHIFT_CREATE_ALL"]);
  const canUpdate = hasAnyPermission(user, ["SHIFT_UPDATE_ALL"]);
  const canDelete = hasAnyPermission(user, ["SHIFT_DELETE_ALL"]);
  const [editingId, setEditingId] = useState<string | null>(null);
  const [lotId, setLotId] = useState("");
  const [name, setName] = useState("");
  const [start, setStart] = useState("06:00");
  const [end, setEnd] = useState("14:00");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const effectiveLotId = selectedLot === "all" ? lotId : selectedLot;

  function reset() { setEditingId(null); setName(""); setStart("06:00"); setEnd("14:00"); setError(""); }

  async function save(event: FormEvent) {
    event.preventDefault();
    if (editingId ? !canUpdate : !canCreate) return;
    if (!effectiveLotId || !name.trim()) { setError("Vui lòng chọn bãi xe và nhập tên ca."); return; }
    if (start === end) { setError("Giờ bắt đầu và kết thúc phải khác nhau."); return; }
    setSaving(true); setError("");
    try {
      const payload = { parkingLotId: effectiveLotId, name: name.trim(), startLocalTime: start, endLocalTime: end };
      if (editingId) await updateShiftTemplate(editingId, payload);
      else await createShiftTemplate(payload);
      reset(); toast.success("Đã lưu mẫu ca."); await onChanged();
    } catch (err) { setError(err instanceof Error ? err.message : "Không thể lưu mẫu ca."); }
    finally { setSaving(false); }
  }

  async function changeStatus(template: ShiftTemplateApiResponse) {
    setSaving(true); setError("");
    try {
      if (template.status === "ACTIVE") await deleteShiftTemplate(template.shiftTemplateId);
      else await activateShiftTemplate(template.shiftTemplateId);
      await onChanged();
    } catch (err) { setError(err instanceof Error ? err.message : "Không thể đổi trạng thái mẫu ca."); }
    finally { setSaving(false); }
  }

  return <div className="tw-grid tw-gap-4">
    <Card className="tw-p-5">
      <h2 className="tw-m-0 tw-text-lg">Mẫu ca làm việc</h2>
      <p>Mỗi bãi có các mẫu ca riêng. Giờ kết thúc nhỏ hơn giờ bắt đầu được tính sang ngày hôm sau. Các mẫu đang hoạt động trong cùng bãi không được chồng giờ.</p>
      {canCreate || (editingId && canUpdate) ? <form className="tw-grid tw-gap-3 sm:tw-grid-cols-2" onSubmit={(event) => void save(event)}>
        <SelectMenu ariaLabel="Bãi của mẫu ca" label="Bãi xe" disabled={!!editingId || selectedLot !== "all"} value={effectiveLotId} onChange={setLotId}
          options={[{ label: "Chọn bãi xe", value: "" }, ...parkingLots.map((lot) => ({ label: `${lot.code} - ${lot.name}`, value: lot.parkingLotId }))]} />
        <label>Tên ca<input className="form-control" required maxLength={100} value={name} onChange={(event) => setName(event.target.value)} /></label>
        <label>Bắt đầu<input className="form-control" type="time" required value={start} onChange={(event) => setStart(event.target.value)} /></label>
        <label>Kết thúc<input className="form-control" type="time" required value={end} onChange={(event) => setEnd(event.target.value)} /></label>
        <div className="tw-flex tw-gap-2"><Button type="submit" loading={saving}>{editingId ? "Lưu thay đổi" : "Thêm mẫu ca"}</Button>
          {editingId ? <Button variant="secondary" disabled={saving} onClick={reset}>Hủy chỉnh sửa</Button> : null}</div>
      </form> : null}
      {error ? <p role="alert" className="tw-text-red-600">{error}</p> : null}
    </Card>
    <Card className="tw-overflow-x-auto tw-p-4">
      <table className="tw-w-full"><thead><tr><th>Tên ca</th><th>Bãi xe</th><th>Thời gian</th><th>Trạng thái</th><th>Thao tác</th></tr></thead>
        <tbody>{shiftTemplates.map((template) => <tr key={template.shiftTemplateId}>
          <td>{template.name}</td><td>{parkingLots.find((lot) => lot.parkingLotId === template.parkingLotId)?.name ?? template.parkingLotId}</td>
          <td>{template.startLocalTime.slice(0, 5)} – {template.endLocalTime.slice(0, 5)}{template.endLocalTime < template.startLocalTime ? " (+1 ngày)" : ""}</td>
          <td><Badge tone={template.status === "ACTIVE" ? "success" : "neutral"}>{template.status === "ACTIVE" ? "Đang dùng" : "Ngưng dùng"}</Badge></td>
          <td><div className="tw-flex tw-gap-2">
            {canUpdate ? <Button size="sm" variant="secondary" disabled={saving} onClick={() => {
              setEditingId(template.shiftTemplateId); setLotId(template.parkingLotId); setName(template.name);
              setStart(template.startLocalTime.slice(0, 5)); setEnd(template.endLocalTime.slice(0, 5)); setError("");
            }}>Sửa</Button> : null}
            {(template.status === "ACTIVE" ? canDelete : canUpdate) ? <Button size="sm" variant="secondary" disabled={saving} onClick={() => void changeStatus(template)}>{template.status === "ACTIVE" ? "Ngưng dùng" : "Kích hoạt"}</Button> : null}
          </div></td>
        </tr>)}</tbody>
      </table>
      {!shiftTemplates.length ? <p>Chưa có mẫu ca.</p> : null}
    </Card>
  </div>;
}
