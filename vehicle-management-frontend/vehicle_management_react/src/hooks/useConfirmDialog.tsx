import { useCallback, useEffect, useRef, useState, type ReactNode } from "react";
import { ConfirmDialog } from "@/components/ui";

type Confirmation = {
  title: string;
  message: ReactNode;
  confirmLabel?: string;
  tone?: "default" | "danger";
};

export function useConfirmDialog() {
  const [options, setOptions] = useState<Confirmation | null>(null);
  const resolvePending = useRef<((confirmed: boolean) => void) | null>(null);

  useEffect(() => () => { resolvePending.current?.(false); }, []);

  const finish = useCallback((confirmed: boolean) => {
    resolvePending.current?.(confirmed);
    resolvePending.current = null;
    setOptions(null);
  }, []);

  const confirm = useCallback((next: Confirmation) => new Promise<boolean>((resolve) => {
    resolvePending.current?.(false);
    resolvePending.current = resolve;
    setOptions(next);
  }), []);

  return {
    confirm,
    confirmationDialog: <ConfirmDialog open={options !== null} title={options?.title ?? "Xác nhận"}
      message={options?.message} confirmLabel={options?.confirmLabel ?? "Xác nhận"} cancelLabel="Hủy"
      tone={options?.tone} onCancel={() => finish(false)} onConfirm={() => finish(true)} />,
  };
}
