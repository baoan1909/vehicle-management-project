import { useEffect, useRef, useState } from "react";
import { useToast } from "@/shared/components/ui/ToastProvider";

export type BulkActionResult = { id: string; label: string; success: boolean; message: string };

export function useBulkAction() {
  const toast = useToast();
  const [busy, setBusy] = useState(false);
  const running = useRef(false);
  const mounted = useRef(true);
  useEffect(() => { mounted.current = true; return () => { mounted.current = false; }; }, []);

  async function run<T extends { id: string }>(items: T[], label: (item: T) => string, action: (item: T) => Promise<unknown>) {
    if (running.current || items.length === 0) return [];
    running.current = true;
    setBusy(true);
    const next: BulkActionResult[] = [];
    try {
      for (const item of items) {
        if (!mounted.current) break;
        try {
          await action(item);
          next.push({ id: item.id, label: label(item), success: true, message: "Thành công" });
        } catch (error) {
          next.push({ id: item.id, label: label(item), success: false, message: error instanceof Error ? error.message : "Không thể hoàn tất thao tác" });
        }
      }
      if (mounted.current && next.length > 0) {
        const succeeded = next.filter((result) => result.success).length;
        const failed = next.length - succeeded;
        if (failed === 0) {
          toast.success(`Đã xử lý thành công ${succeeded} mục đã chọn.`, "Hoàn tất thao tác");
        } else if (succeeded === 0) {
          toast.error(`Không thể hoàn tất thao tác với ${failed} mục đã chọn. Vui lòng thử lại.`, "Thao tác không thành công");
        } else {
          toast.warning(`${succeeded} mục thành công, ${failed} mục chưa xử lý được. Bạn có thể thử lại các mục còn chọn.`, "Hoàn tất một phần");
        }
      }
      return next;
    } finally {
      running.current = false;
      if (mounted.current) setBusy(false);
    }
  }

  return { busy, run };
}
