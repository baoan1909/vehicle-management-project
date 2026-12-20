import { useEffect, useState } from "react";
import { Button, Modal, SelectMenu } from "@/components/ui";
import type { CustomerPortalRegistrationSpaces } from "../api/customerPortalApi";
import { SubscriptionParkingSpaceMap } from "./SubscriptionParkingSpaceMap";

type Props = {
  open: boolean;
  availability: CustomerPortalRegistrationSpaces | null;
  loading: boolean;
  error: string;
  selectedSpaceId?: string;
  onChange: (parkingSpaceId?: string) => Promise<void>;
  onClose: () => void;
  onRefresh: () => void;
};

export function SubscriptionRegistrationSpacePicker({ open, availability, loading, error, selectedSpaceId, onChange, onClose, onRefresh }: Props) {
  const [draftSpaceId, setDraftSpaceId] = useState<string>();
  const [zoneId, setZoneId] = useState("");
  const [saving, setSaving] = useState(false);
  const [actionError, setActionError] = useState("");
  useEffect(() => {
    if (!open) return;
    setDraftSpaceId(selectedSpaceId);
    setActionError("");
    setZoneId(availability?.zones.find((zone) => zone.spaces.some((space) => space.parkingSpaceId === selectedSpaceId))?.zoneId ?? "");
  }, [open]);
  const selectedSpace = availability?.zones.flatMap((zone) => zone.spaces).find((space) => space.parkingSpaceId === draftSpaceId);
  const zone = availability?.zones.find((item) => item.zoneId === zoneId) ?? availability?.zones[0];

  const confirm = async () => {
    setSaving(true);
    setActionError("");
    try { await onChange(draftSpaceId); onClose(); }
    catch (failure) { setActionError(failure instanceof Error ? failure.message : "Không thể tạm giữ ô này."); }
    finally { setSaving(false); }
  };
  return <Modal open={open} onClose={() => { if (!saving) onClose(); }} title="Chọn vị trí đỗ" width="xl"
    description="Chọn một ô trên sơ đồ. Ô được tạm giữ ngay khi xác nhận, người khác sẽ không thể chọn."
    actions={<div className="tw-flex tw-flex-wrap tw-justify-end tw-gap-2">
      <Button variant="secondary" disabled={saving} onClick={onClose}>Hủy</Button>
      <Button disabled={saving || loading || (Boolean(draftSpaceId) && !selectedSpace?.selectable)}
        onClick={() => void confirm()}>{saving ? "Đang tạm giữ..." : "Xác nhận vị trí"}</Button>
    </div>}>
    <div className="tw-grid tw-gap-4">
      <div className="tw-flex tw-flex-wrap tw-items-center tw-justify-between tw-gap-3 tw-rounded-vm-md tw-bg-vm-slate-25 tw-p-3">
        <p className="tw-m-0 tw-text-sm tw-font-semibold tw-text-vm-slate-900">
          {draftSpaceId ? `Vị trí đã chọn: ${selectedSpace?.code ?? "Không còn khả dụng"}` : "Tự động chọn chỗ"}
        </p>
        <div className="tw-flex tw-flex-wrap tw-gap-2">
          {draftSpaceId ? <Button size="sm" variant="secondary" disabled={saving} onClick={() => setDraftSpaceId(undefined)}>Tự động chọn chỗ</Button> : null}
          <Button size="sm" variant="secondary" disabled={loading} onClick={onRefresh}>Làm mới sơ đồ</Button>
        </div>
      </div>
      {loading ? <p role="status" className="tw-m-0 tw-text-sm tw-text-vm-slate-500">Đang tải sơ đồ...</p> : null}
      {error ? <p role="alert" className="tw-m-0 tw-text-sm tw-text-red-600">Không thể tải sơ đồ. Bạn có thể thử lại hoặc để hệ thống tự động chọn chỗ.</p> : null}
      {zone ? <>
        {availability && availability.zones.length > 1 ? <SelectMenu ariaLabel="Khu vực đỗ" value={zone.zoneId}
          options={availability.zones.map((item) => ({ value: item.zoneId, label: item.code }))} onChange={setZoneId} /> : null}
        <div className="tw-flex tw-flex-wrap tw-gap-4 tw-text-xs tw-text-vm-slate-600">
          <span><span className="tw-mr-1 tw-inline-block tw-h-2.5 tw-w-2.5 tw-rounded-sm tw-bg-green-500" />Còn trống</span>
          <span><span className="tw-mr-1 tw-inline-block tw-h-2.5 tw-w-2.5 tw-rounded-sm tw-bg-vm-primary" />Đang chọn</span>
          <span><span className="tw-mr-1 tw-inline-block tw-h-2.5 tw-w-2.5 tw-rounded-sm tw-bg-vm-slate-300" />Không khả dụng</span>
        </div>
        <SubscriptionParkingSpaceMap canvasWidth={zone.canvasWidth} canvasHeight={zone.canvasHeight} disabled={saving || loading}
          spaces={zone.spaces.map((space) => ({ ...space, selected: space.parkingSpaceId === draftSpaceId }))}
          onChoose={(id, selectable) => { if (selectable) setDraftSpaceId(id); }} />
      </> : null}
      {draftSpaceId && !selectedSpace?.selectable && !loading ? <p role="alert" className="tw-m-0 tw-text-sm tw-text-red-600">Ô đã chọn không còn trống. Vui lòng chọn ô khác hoặc chuyển sang tự động.</p> : null}
      {actionError ? <p role="alert" className="tw-m-0 tw-text-sm tw-text-red-600">{actionError}</p> : null}
      {availability?.holdExpiresAt ? <p className="tw-m-0 tw-text-xs tw-text-vm-slate-500">Ô đang được tạm giữ cho bạn. Hết hạn hoặc đóng phiếu sẽ giải phóng chỗ.</p> : null}
    </div>
  </Modal>;
}
