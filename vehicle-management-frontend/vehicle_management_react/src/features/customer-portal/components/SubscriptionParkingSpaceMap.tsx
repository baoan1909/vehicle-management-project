import type { CustomerPortalSubscriptionSpace } from "../api/customerPortalApi";

type Props = {
  spaces: CustomerPortalSubscriptionSpace[];
  canvasWidth: number | string;
  canvasHeight: number | string;
  disabled?: boolean;
  onChoose: (parkingSpaceId: string, selectable: boolean) => void;
};

export function SubscriptionParkingSpaceMap({ spaces, canvasWidth, canvasHeight, disabled, onChoose }: Props) {
  const width = Math.max(Number(canvasWidth), 1);
  const height = Math.max(Number(canvasHeight), 1);
  return <div className="tw-overflow-auto tw-rounded-xl tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-vm-slate-25 tw-p-3">
    <div className="tw-relative tw-mx-auto tw-min-w-[560px] tw-max-w-[900px] tw-overflow-hidden tw-rounded-lg tw-bg-white"
      style={{ aspectRatio: `${width} / ${height}` }} role="list" aria-label="Sơ đồ vị trí đỗ có thể chọn">
      {spaces.map((space) => <button
        aria-label={`${space.code}${space.selected ? ", đang chọn" : space.selectable ? ", còn trống" : ", không khả dụng"}`}
        className={`tw-absolute tw-grid tw-place-items-center tw-overflow-hidden tw-rounded tw-border tw-border-solid tw-text-[11px] tw-font-bold ${space.selected
          ? "tw-border-vm-primary tw-bg-brand-50 tw-text-vm-primary"
          : space.selectable ? "tw-border-green-500 tw-bg-green-50 tw-text-green-700"
            : "tw-cursor-not-allowed tw-border-vm-slate-100 tw-bg-vm-slate-50 tw-text-vm-slate-400"}`}
        disabled={!space.selectable || disabled} key={space.parkingSpaceId} role="listitem" type="button"
        title={!space.selectable && space.status === "RESERVED" ? `${space.code}: đã được giữ, không thể chọn` : undefined}
        style={{ left: `${Number(space.x ?? 0) / width * 100}%`, top: `${Number(space.y ?? 0) / height * 100}%`,
          width: `${Math.max(Number(space.width ?? 60) / width * 100, 3)}%`, height: `${Math.max(Number(space.height ?? 35) / height * 100, 3)}%`,
          transform: `rotate(${Number(space.rotation ?? 0)}deg)` }}
        onClick={() => onChoose(space.parkingSpaceId, space.selectable)}
      >{space.code}</button>)}
    </div>
  </div>;
}
