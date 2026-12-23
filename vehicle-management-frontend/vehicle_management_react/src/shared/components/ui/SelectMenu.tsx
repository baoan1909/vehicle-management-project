import { type ReactNode, type InputHTMLAttributes, useEffect, useId, useLayoutEffect, useRef, useState } from "react";
import { createPortal } from "react-dom";

import { cn } from "@/lib/cn";

export type SelectMenuOption = {
  label: string;
  value: string;
  disabled?: boolean;
};

export type SelectMenuOptionAction = {
  ariaLabel: string;
  closeMenu?: boolean;
  content: ReactNode;
  disabled?: boolean;
  onSelect: () => void;
  title?: string;
};

type SelectMenuProps = {
  ariaLabel: string;
  className?: string;
  clearValue?: string;
  disabled?: boolean;
  editable?: {
    inputMode?: InputHTMLAttributes<HTMLInputElement>["inputMode"];
    suffix?: ReactNode;
    describedBy?: string;
    invalid?: boolean;
    placeholder?: string;
  };
  getOptionAction?: (option: SelectMenuOption) => SelectMenuOptionAction | undefined;
  label?: string;
  menuClassName?: string;
  name?: string;
  onChange: (value: string) => void;
  optionClassName?: string;
  options: SelectMenuOption[];
  placement?: "bottom" | "top";
  portal?: boolean;
  portalFitContent?: boolean;
  portalViewportPadding?: number;
  searchable?: boolean | "auto";
  searchPlaceholder?: string;
  selectedOptionAdornment?: ReactNode;
  truncateTriggerLabel?: boolean;
  triggerClassName?: string;
  triggerLabel?: string;
  value: string;
};

export function SelectMenu({
  ariaLabel,
  className,
  clearValue = "all",
  disabled = false,
  editable,
  getOptionAction,
  label,
  menuClassName,
  name,
  onChange,
  optionClassName,
  options,
  placement = "bottom",
  portal = false,
  portalFitContent = false,
  portalViewportPadding = 8,
  searchable = "auto",
  searchPlaceholder = "Tìm kiếm...",
  selectedOptionAdornment,
  truncateTriggerLabel = false,
  triggerClassName,
  triggerLabel,
  value,
}: SelectMenuProps) {
  const [open, setOpen] = useState(false);
  const [portalPosition, setPortalPosition] = useState({ left: 0, top: 0, width: 0 });
  const [searchTerm, setSearchTerm] = useState("");
  const [activeIndex, setActiveIndex] = useState(-1);
  const inputRef = useRef<HTMLInputElement | null>(null);
  const menuId = useId();
  const triggerId = `${menuId}-trigger`;
  const menuRef = useRef<HTMLDivElement | null>(null);
  const rootRef = useRef<HTMLDivElement | null>(null);
  const selected = options.find((option) => option.value === value) ?? options[0];
  const canClear = !disabled && value !== clearValue && options.some((option) => option.value === clearValue);
  const shouldShowSearch = !editable && (searchable === "auto" ? options.length >= 8 : searchable);
  const normalizedSearch = searchTerm.trim().toLowerCase();
  const visibleOptions = normalizedSearch
    ? options.filter((option) =>
        [option.label, option.value].some((text) => text.toLowerCase().includes(normalizedSearch)),
      )
    : options;

  useEffect(() => {
    if (disabled) setOpen(false);
  }, [disabled]);

  useEffect(() => {
    if (!open) return undefined;

    const handlePointerDown = (event: MouseEvent) => {
      const target = event.target as Node;
      if (
        !rootRef.current?.contains(target) &&
        !menuRef.current?.contains(target)
      ) {
        setOpen(false);
      }
    };

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        event.preventDefault();
        event.stopImmediatePropagation();
        setOpen(false);
      }
    };

    window.addEventListener("mousedown", handlePointerDown);
    window.addEventListener("keydown", handleKeyDown);

    return () => {
      window.removeEventListener("mousedown", handlePointerDown);
      window.removeEventListener("keydown", handleKeyDown);
    };
  }, [open]);

  useEffect(() => {
    if (!open) {
      setSearchTerm("");
    }
  }, [open]);

  useLayoutEffect(() => {
    if (!open || !portal) return undefined;

    const updatePosition = () => {
      const trigger = rootRef.current;
      if (!trigger) return;

      const viewportPadding = portalViewportPadding;
      const gap = 6;
      const triggerRect = trigger.getBoundingClientRect();
      const menuHeight =
        menuRef.current?.offsetHeight ??
        Math.min(240, options.length * 44 + 12);
      const longestOptionLabelLength = Math.max(0, ...options.map((option) => option.label.length));
      const selectedAdornmentWidth = selectedOptionAdornment ? 84 : 0;
      const contentWidth = portalFitContent
        ? Math.max(triggerRect.width, Math.min(440, longestOptionLabelLength * 8.4 + 68 + selectedAdornmentWidth))
        : triggerRect.width;
      const width = Math.min(contentWidth, window.innerWidth - viewportPadding * 2);
      const left = Math.min(
        Math.max(viewportPadding, triggerRect.left),
        window.innerWidth - width - viewportPadding,
      );
      const bottomTop = triggerRect.bottom + gap;
      const topTop = triggerRect.top - menuHeight - gap;
      const hasBottomSpace = bottomTop + menuHeight <= window.innerHeight - viewportPadding;
      const top =
        placement === "top" || !hasBottomSpace
          ? Math.max(viewportPadding, topTop)
          : bottomTop;

      setPortalPosition({ left, top, width });
    };

    updatePosition();
    window.addEventListener("resize", updatePosition);
    window.addEventListener("scroll", updatePosition, true);

    return () => {
      window.removeEventListener("resize", updatePosition);
      window.removeEventListener("scroll", updatePosition, true);
    };
  }, [open, options, placement, portal, portalFitContent, portalViewportPadding, selectedOptionAdornment]);

  const menu = open ? (
    <div
      id={menuId}
      role={editable ? "listbox" : undefined}
      aria-label={editable ? `Gợi ý ${ariaLabel}` : undefined}
      className={cn(
        "vm-select-menu-panel tw-z-[2500] tw-max-h-60 tw-overflow-y-auto tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-shadow-[0_10px_26px_rgba(15,23,42,0.14)] tw-[scrollbar-width:none] tw-[-ms-overflow-style:none] [&::-webkit-scrollbar]:tw-hidden",
        shouldShowSearch ? "tw-pb-[0.35rem] tw-pt-0" : "tw-py-[0.35rem]",
        portal
          ? "tw-fixed"
          : "tw-absolute tw-left-0 tw-w-full",
        !portal && (placement === "top" ? "tw-bottom-[calc(100%+6px)]" : "tw-top-[calc(100%+6px)]"),
        menuClassName,
      )}
      ref={menuRef}
      style={
        portal
          ? {
              left: portalPosition.left,
              top: portalPosition.top,
              width: portalPosition.width,
            }
          : undefined
      }
    >
      {editable ? <div role="presentation" className="tw-border-0 tw-border-b tw-border-solid tw-border-vm-slate-100 tw-px-[0.85rem] tw-py-2 tw-text-xs tw-font-bold tw-text-vm-slate-500">Gợi ý</div> : null}
      {shouldShowSearch ? (
        <div className="tw-sticky tw-top-0 tw-z-[1] tw-border-0 tw-border-b tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-p-2">
          <label className="tw-flex tw-h-9 tw-items-center tw-gap-2 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-vm-slate-25 tw-px-2.5">
            <i className="fas fa-search tw-text-[0.78rem] tw-text-vm-slate-500" />
            <input
              aria-label={`Tìm kiếm ${ariaLabel}`}
              className="tw-min-w-0 tw-flex-1 tw-border-0 tw-bg-transparent tw-text-[0.84rem] tw-font-semibold tw-text-vm-slate-900 tw-outline-none placeholder:tw-text-vm-slate-400"
              placeholder={searchPlaceholder}
              value={searchTerm}
              onChange={(event) => setSearchTerm(event.target.value)}
              onClick={(event) => event.stopPropagation()}
            />
          </label>
        </div>
      ) : null}

      {visibleOptions.map((option, index) => {
        const selectedOption = option.value === value;
        const optionAction = getOptionAction?.(option);

        if (optionAction) {
          return (
            <div
              className={cn(
                "vm-select-menu-option tw-group tw-flex tw-min-h-[38px] tw-w-full tw-items-stretch tw-transition hover:tw-bg-vm-slate-25",
                selectedOption ? "tw-text-[#111827]" : "tw-text-vm-slate-700",
              )}
              key={option.value}
            >
              <button
                id={editable ? `${menuId}-${index}` : undefined}
                role={editable ? "option" : undefined}
                aria-selected={editable ? selectedOption : undefined}
                disabled={disabled || option.disabled}
                className={cn(
                  "tw-flex tw-min-w-0 tw-flex-1 tw-items-center tw-gap-[0.65rem] tw-border-0 tw-bg-transparent tw-px-[0.85rem] tw-py-[0.55rem] tw-text-left tw-text-[0.9rem] tw-font-semibold tw-text-inherit tw-transition group-hover:tw-text-vm-primary",
                  selectedOption ? "tw-font-extrabold" : "",
                  optionClassName,
                )}
                type="button"
                onMouseDown={(event) => { if (editable) event.preventDefault(); }}
                onClick={() => {
                  onChange(option.value);
                  setOpen(false);
                }}
              >
                {!editable ? <span
                  className={cn(
                    "tw-inline-flex tw-h-4 tw-w-4 tw-flex-shrink-0 tw-items-center tw-justify-center tw-rounded-full tw-border-2 tw-border-solid",
                    selectedOption
                      ? "tw-border-vm-primary tw-bg-vm-primary"
                      : "tw-border-vm-slate-400 tw-bg-white tw-shadow-[inset_0_0_0_2px_rgba(15,23,42,0.04)]",
                  )}
                >
                  {selectedOption ? <span className="tw-h-1.5 tw-w-1.5 tw-rounded-full tw-bg-white" /> : null}
                </span> : null}
                <span className="tw-min-w-0 tw-flex-1 tw-whitespace-normal tw-break-words tw-leading-5">{option.label}</span>
                {selectedOption ? selectedOptionAdornment : null}
              </button>
              <button
                aria-label={optionAction.ariaLabel}
                className="tw-mr-2 tw-my-1 tw-inline-flex tw-min-w-8 tw-flex-shrink-0 tw-items-center tw-justify-center tw-rounded-vm-sm tw-border-0 tw-bg-transparent tw-px-1.5 tw-text-[0.72rem] tw-font-extrabold tw-text-amber-600 tw-transition hover:tw-bg-amber-50 disabled:tw-cursor-default disabled:hover:tw-bg-transparent"
                disabled={disabled || option.disabled || optionAction.disabled}
                title={optionAction.title}
                type="button"
                onClick={() => {
                  optionAction.onSelect();
                  if (optionAction.closeMenu !== false) setOpen(false);
                }}
              >
                {optionAction.content}
              </button>
            </div>
          );
        }

        return (
          <button
            id={editable ? `${menuId}-${index}` : undefined}
            role={editable ? "option" : undefined}
            aria-selected={editable ? selectedOption : undefined}
            disabled={disabled || option.disabled}
            className={cn(
              "vm-select-menu-option tw-flex tw-min-h-[38px] tw-w-full tw-items-center tw-gap-[0.65rem] tw-border-0 tw-bg-transparent tw-px-[0.85rem] tw-py-[0.55rem] tw-text-left tw-text-[0.9rem] tw-font-semibold tw-text-vm-slate-700 tw-transition hover:tw-bg-vm-slate-25 hover:tw-text-vm-primary",
              !editable && selectedOption ? "tw-font-extrabold tw-text-[#111827]" : "",
              option.disabled ? "tw-cursor-not-allowed tw-opacity-50" : "",
              editable && activeIndex === index ? "tw-bg-brand-50 tw-text-vm-primary" : "",
              optionClassName,
            )}
            key={option.value}
            type="button"
            onMouseDown={(event) => { if (editable) event.preventDefault(); }}
            onClick={() => {
              onChange(option.value);
              setOpen(false);
              setActiveIndex(-1);
            }}
          >
            {!editable ? <span
              className={cn(
                "tw-inline-flex tw-h-4 tw-w-4 tw-flex-shrink-0 tw-items-center tw-justify-center tw-rounded-full tw-border-2 tw-border-solid",
                selectedOption
                  ? "tw-border-vm-primary tw-bg-vm-primary"
                  : "tw-border-vm-slate-400 tw-bg-white tw-shadow-[inset_0_0_0_2px_rgba(15,23,42,0.04)]",
              )}
            >
              {selectedOption ? <span className="tw-h-1.5 tw-w-1.5 tw-rounded-full tw-bg-white" /> : null}
            </span> : null}
            <span className="tw-min-w-0 tw-flex-1 tw-whitespace-normal tw-break-words tw-leading-5">{option.label}</span>
            {selectedOption ? selectedOptionAdornment : null}
          </button>
        );
      })}

      {visibleOptions.length === 0 ? (
        <div className="tw-px-3 tw-py-4 tw-text-center tw-text-[0.84rem] tw-font-semibold tw-text-vm-slate-500">
          Không có kết quả phù hợp
        </div>
      ) : null}
    </div>
  ) : null;

  return (
    <div className={cn("tw-relative tw-min-w-0 tw-w-full", className)} ref={rootRef}>
      {label ? <label className="tw-mb-[0.35rem] tw-block tw-text-[0.78rem] tw-font-bold tw-text-vm-slate-500" htmlFor={triggerId}>{label}</label> : null}
      {name ? <input type="hidden" name={name} value={value} disabled={disabled} /> : null}
      {editable ? (
        <div className={cn(
          "vm-select-menu-trigger tw-flex tw-h-[42px] tw-w-full tw-items-center tw-gap-2 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white tw-px-4 tw-transition focus-within:tw-border-vm-primary focus-within:tw-shadow-vm-focus",
          disabled && "tw-cursor-not-allowed tw-bg-vm-slate-25 tw-opacity-50",
          triggerClassName,
        )} onClick={() => { if (!disabled) { inputRef.current?.focus(); setOpen(true); } }}>
          <input id={triggerId} ref={inputRef} type="text" role="combobox" autoComplete="off" disabled={disabled}
            aria-label={ariaLabel} aria-autocomplete="list" aria-expanded={open} aria-controls={open ? menuId : undefined}
            aria-activedescendant={open && activeIndex >= 0 ? `${menuId}-${activeIndex}` : undefined}
            aria-invalid={editable.invalid} aria-describedby={editable.describedBy}
            inputMode={editable.inputMode} placeholder={editable.placeholder} value={value}
            className="tw-h-full tw-w-full tw-min-w-0 tw-flex-1 !tw-rounded-none !tw-border-0 tw-bg-transparent !tw-p-0 tw-text-sm tw-font-bold tw-text-vm-slate-900 !tw-outline-0 !tw-shadow-none !tw-ring-0"
            onFocus={() => { setActiveIndex(-1); setOpen(true); }}
            onBlur={(event) => {
              const target = event.relatedTarget as Node | null;
              if (!rootRef.current?.contains(target) && !menuRef.current?.contains(target)) setOpen(false);
            }}
            onChange={(event) => { onChange(event.target.value); setActiveIndex(-1); setOpen(true); }}
            onKeyDown={(event) => {
              if (event.key === "ArrowDown" || event.key === "ArrowUp") {
                event.preventDefault();
                const enabledIndices = visibleOptions.flatMap((option, index) => option.disabled ? [] : [index]);
                if (!enabledIndices.length) return;
                const current = open ? enabledIndices.indexOf(activeIndex) : -1;
                const next = current < 0 ? (event.key === "ArrowDown" ? 0 : enabledIndices.length - 1)
                  : (current + (event.key === "ArrowDown" ? 1 : -1) + enabledIndices.length) % enabledIndices.length;
                setActiveIndex(enabledIndices[next]);
                setOpen(true);
              } else if (event.key === "Enter") {
                if (open && activeIndex >= 0 && visibleOptions[activeIndex] && !visibleOptions[activeIndex].disabled) {
                  event.preventDefault();
                  onChange(visibleOptions[activeIndex].value);
                }
                setOpen(false);
                setActiveIndex(-1);
              } else if (event.key === "Tab") setOpen(false);
            }} />
          {editable.suffix ? <span className="tw-shrink-0 tw-text-xs tw-font-bold tw-text-vm-slate-500">{editable.suffix}</span> : null}
        </div>
      ) : <button
        id={triggerId}
        aria-expanded={open}
        aria-label={ariaLabel}
        className={cn(
          "vm-select-menu-trigger tw-group tw-flex !tw-h-auto tw-min-h-[42px] tw-w-full tw-items-center tw-justify-between tw-gap-2 tw-rounded-vm-md tw-border tw-border-solid tw-border-vm-slate-100 tw-bg-white !tw-py-2 tw-pl-[0.95rem] tw-pr-[0.8rem] tw-text-left tw-text-[0.92rem] tw-font-semibold tw-text-[#111827] tw-shadow-[0_4px_10px_rgba(15,23,42,0.025)] tw-transition focus-visible:tw-outline-none",
          truncateTriggerLabel ? "tw-min-w-0 tw-overflow-hidden" : "",
          "hover:tw-border-vm-slate-200 hover:tw-shadow-[0_0_0_3px_rgba(148,163,184,0.08)] focus-visible:tw-border-brand-200 focus-visible:tw-shadow-[0_0_0_3px_rgba(37,99,235,0.08)]",
          disabled ? "tw-cursor-not-allowed tw-bg-vm-slate-25 tw-text-vm-slate-500 hover:tw-border-vm-slate-100 hover:tw-shadow-none" : "",
          open ? "tw-border-brand-200 tw-shadow-[0_0_0_3px_rgba(37,99,235,0.08)]" : "",
          triggerClassName,
        )}
        disabled={disabled}
        type="button"
        onClick={() => {
          if (disabled) return;
          setOpen((current) => !current);
        }}
      >
        <span title={truncateTriggerLabel ? (triggerLabel ?? selected?.label) : undefined} className={cn(
          "tw-min-w-0 tw-flex-1 tw-leading-5",
          truncateTriggerLabel ? "tw-truncate" : "tw-whitespace-normal tw-break-words",
        )}>{triggerLabel ?? selected?.label}</span>
        {canClear ? (
          <span
            className="tw-ml-auto tw-inline-flex tw-h-[18px] tw-w-[18px] tw-flex-shrink-0 tw-scale-90 tw-items-center tw-justify-center tw-rounded-full tw-bg-slate-900/15 tw-text-[0.62rem] tw-text-vm-slate-700 tw-opacity-0 tw-transition hover:tw-bg-slate-900/25 hover:tw-text-vm-slate-900 group-hover:tw-scale-100 group-hover:tw-opacity-100 focus-visible:tw-scale-100 focus-visible:tw-opacity-100 focus-visible:tw-outline-none"
            role="button"
            tabIndex={0}
            aria-label={`Bỏ chọn ${ariaLabel}`}
            onClick={(event) => {
              event.stopPropagation();
              onChange(clearValue);
              setOpen(false);
            }}
            onKeyDown={(event) => {
              if (event.key === "Enter" || event.key === " ") {
                event.preventDefault();
                event.stopPropagation();
                onChange(clearValue);
                setOpen(false);
              }
            }}
          >
            <i className="fas fa-times" />
          </span>
        ) : null}
        <i className={cn("fas fa-chevron-down tw-text-[0.78rem] tw-text-vm-slate-700 tw-transition", disabled ? "tw-text-vm-slate-400" : "", open ? "tw-rotate-180 tw-text-vm-primary" : "")} />
      </button>}

      {portal && typeof document !== "undefined"
        ? createPortal(menu, document.body)
        : menu}
    </div>
  );
}
