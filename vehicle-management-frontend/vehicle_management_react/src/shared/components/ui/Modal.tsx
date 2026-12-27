import { useEffect, useId, useRef, type ReactNode } from "react";
import { createPortal } from "react-dom";

import { cn } from "@/lib/cn";
import { acquireBodyScrollLock } from "@/shared/utils/bodyScrollLock";

type ModalProps = {
  actions?: ReactNode;
  children: ReactNode;
  description?: string;
  headerExtra?: ReactNode;
  onClose: () => void;
  open: boolean;
  title: string;
  width?: "sm" | "md" | "lg" | "xl";
};

export function Modal({ actions, children, description, headerExtra, onClose, open, title, width = "md" }: ModalProps) {
  const layerRef = useRef<HTMLDivElement | null>(null);
  const panelRef = useRef<HTMLElement | null>(null);
  // Parents commonly provide an inline onClose callback. Keep its latest value
  // in a ref so the focus-trap effect does not restart on every form keystroke.
  const onCloseRef = useRef(onClose);
  const titleId = useId();

  useEffect(() => {
    onCloseRef.current = onClose;
  }, [onClose]);

  useEffect(() => {
    if (!open) return undefined;

    const handleKeyDown = (event: KeyboardEvent) => {
      const layers = document.querySelectorAll(".vm-shared-modal-layer");
      if (layers.item(layers.length - 1) !== layerRef.current) return;
      if (event.key === "Escape") {
        const nestedPopupOpen =
          panelRef.current?.querySelector('[aria-expanded="true"]') ||
          document.querySelector(
            ".vm-select-menu-panel, .vm-date-picker-panel, .vm-date-time-picker-panel, .vm-date-range-panel",
          );
        if (nestedPopupOpen) return;
        event.preventDefault();
        event.stopImmediatePropagation();
        onCloseRef.current();
        return;
      }
      if (event.key !== "Tab" || !panelRef.current) return;
      const focusable = Array.from(panelRef.current.querySelectorAll<HTMLElement>("button:not([disabled]), a[href], input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex='-1'])"));
      if (!focusable.length) return;
      const first = focusable[0];
      const last = focusable[focusable.length - 1];
      if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last.focus(); }
      else if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first.focus(); }
    };

    const previousFocus = document.activeElement as HTMLElement | null;
    const releaseBodyScrollLock = acquireBodyScrollLock();
    window.addEventListener("keydown", handleKeyDown, true);
    const focusFrame = requestAnimationFrame(() => panelRef.current?.querySelector<HTMLElement>("button, input, select, textarea, a[href]")?.focus());

    return () => {
      cancelAnimationFrame(focusFrame);
      releaseBodyScrollLock();
      window.removeEventListener("keydown", handleKeyDown, true);
      previousFocus?.focus();
    };
  }, [open]);

  if (!open) return null;

  const widthClassName = {
    sm: "tw-w-[min(100%,420px)]",
    md: "tw-w-[min(100%,520px)]",
    lg: "tw-w-[min(100%,720px)]",
    xl: "tw-w-[min(100%,1240px)]",
  }[width];

  return createPortal(
    <div ref={layerRef} className="vm-shared-modal-layer tw-fixed tw-inset-0 tw-z-[2200] tw-grid tw-min-w-0 tw-place-items-center tw-p-4" role="dialog" aria-modal="true" aria-labelledby={titleId}>
      <button className="tw-absolute tw-inset-0 tw-border-0 tw-bg-slate-900/50 tw-backdrop-blur-md" type="button" aria-label="Đóng" onClick={onClose} />
      <section
        ref={panelRef}
        className={cn(
          "vm-shared-modal-panel tw-relative tw-flex tw-min-w-0 tw-max-w-[calc(100vw-2rem)] tw-max-h-[calc(100dvh-2rem)] tw-flex-col tw-overflow-hidden tw-rounded-vm-lg tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-shadow-[0_28px_80px_rgba(15,23,42,0.24)] tw-animate-vm-modal-enter",
          widthClassName,
        )}
      >
        <header className="tw-flex tw-min-w-0 tw-shrink-0 tw-items-start tw-justify-between tw-gap-4 tw-border-0 tw-border-b tw-border-solid tw-border-vm-slate-100 tw-px-5 tw-py-4">
          <div className="tw-min-w-0 tw-flex-1">
            <div className="tw-flex tw-flex-wrap tw-items-center tw-gap-x-4 tw-gap-y-2">
              <h3 id={titleId} className="tw-m-0 tw-text-[1.1rem] tw-font-black tw-text-vm-slate-900">
                {title}
              </h3>
              {headerExtra}
            </div>
            {description ? <p className="tw-mb-0 tw-mt-1.5 tw-max-w-[38rem] tw-text-[0.82rem] tw-font-semibold tw-leading-6 tw-text-vm-slate-500">{description}</p> : null}
          </div>
          <button
            className="tw-inline-flex tw-h-[34px] tw-w-[34px] tw-flex-shrink-0 tw-items-center tw-justify-center tw-rounded-vm-md tw-border-0 tw-bg-transparent tw-text-vm-slate-600 tw-transition hover:tw-bg-vm-slate-100 hover:tw-text-vm-slate-900 focus-visible:tw-outline-none focus-visible:tw-shadow-vm-focus"
            type="button"
            aria-label="Đóng"
            onClick={onClose}
          >
            <i className="fas fa-times" />
          </button>
        </header>
        <div className="tw-min-h-0 tw-min-w-0 tw-overflow-x-hidden tw-overflow-y-auto tw-px-5 tw-py-4">{children}</div>
        {actions ? <footer className="tw-shrink-0 tw-border-0 tw-border-t tw-border-solid tw-border-vm-slate-100 tw-bg-vm-slate-25 tw-px-5 tw-py-4">{actions}</footer> : null}
      </section>
    </div>,
    document.body,
  );
}
