import { useEffect, useLayoutEffect, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { Button } from "@/components/ui";

export function SelectionCheckbox({ checked, indeterminate = false, label, onChange, disabled = false }: {
  checked: boolean; indeterminate?: boolean; label: string; onChange: () => void; disabled?: boolean;
}) {
  const input = useRef<HTMLInputElement>(null);
  useEffect(() => { if (input.current) input.current.indeterminate = indeterminate; }, [indeterminate]);
  return <input ref={input} type="checkbox" aria-label={label} checked={checked} disabled={disabled} onChange={onChange}
    onClick={(event) => event.stopPropagation()} className="tw-size-[18px] tw-cursor-pointer tw-accent-vm-primary" />;
}

export function BulkActionBar({ count, busy, onClear, actions }: {
  count: number; busy: boolean; onClear: () => void;
  actions: { label: string; onClick: () => void }[];
}) {
  const anchor = useRef<HTMLSpanElement>(null);
  const [position, setPosition] = useState<{ left: number; bottom: number; maxWidth: number; maxHeight: number } | null>(null);
  const visible = count > 0;

  useLayoutEffect(() => {
    if (!visible) return;
    const main = anchor.current?.closest<HTMLElement>("[data-admin-main]")
      ?? anchor.current?.closest<HTMLElement>("main, .content-wrapper");
    let frame = 0;
    const updatePosition = () => {
      const bounds = main?.getBoundingClientRect();
      const headerOffset = main ? Number.parseFloat(getComputedStyle(main).paddingTop) || 0 : 0;
      const left = Math.max(0, bounds?.left ?? 0);
      const right = Math.min(window.innerWidth, bounds?.right ?? window.innerWidth);
      const top = Math.max(headerOffset, bounds ? bounds.top + headerOffset : 0);
      const bottom = Math.min(window.innerHeight, bounds?.bottom ?? window.innerHeight);
      const next = {
        left: (left + right) / 2,
        bottom: window.innerHeight - bottom + 32,
        maxWidth: Math.max(0, Math.min(720, right - left - 32)),
        maxHeight: Math.max(0, bottom - top - 48),
      };
      setPosition((previous) => previous?.left === next.left && previous.bottom === next.bottom
        && previous.maxWidth === next.maxWidth && previous.maxHeight === next.maxHeight ? previous : next);
    };
    const schedulePosition = () => {
      cancelAnimationFrame(frame);
      frame = requestAnimationFrame(updatePosition);
    };
    const observer = new ResizeObserver(schedulePosition);
    if (main) observer.observe(main, { box: "border-box" });
    window.addEventListener("resize", schedulePosition);
    window.addEventListener("scroll", schedulePosition, true);
    updatePosition();
    return () => {
      cancelAnimationFrame(frame);
      observer.disconnect();
      window.removeEventListener("resize", schedulePosition);
      window.removeEventListener("scroll", schedulePosition, true);
    };
  }, [visible]);

  return <>
    <span ref={anchor} hidden />
    {visible && position ? createPortal(<div
      role="region"
      aria-label="Thao tác trên các mục đã chọn"
      className="tw-fixed tw-z-[2100] tw-box-border tw-flex tw-w-max tw-flex-wrap tw-items-center tw-justify-center tw-gap-3 tw-overflow-y-auto tw-rounded-vm-lg tw-border tw-border-solid tw-border-blue-100 tw-bg-blue-50 tw-p-4 tw-shadow-xl"
      style={{ ...position, transform: "translateX(-50%)" }}
    >
      <strong className="tw-text-sm" aria-live="polite" aria-atomic="true">Đã chọn {count} mục</strong>
      {actions.map((action) => <Button key={action.label} size="sm" disabled={busy} onClick={action.onClick}>{action.label}</Button>)}
      <Button size="sm" variant="secondary" disabled={busy} onClick={onClear}>Bỏ chọn</Button>
      {busy ? <span role="status">Đang xử lý từng mục…</span> : null}
    </div>, document.body) : null}
  </>;
}
