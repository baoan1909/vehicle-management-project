import { useState } from "react";
import { Button, useToast } from "@/components/ui";
import { useAuth } from "@/core/auth/useAuth";
import { hasAnyPermission } from "@/shared/auth/permissions";
import { createCatalogRevision, type CatalogRevision, type RevisionKind } from "../api/catalogRevisionApi";

export function CreateRevisionButton({ kind, sourceId, parkingLotId, active = true, onCreated }: { kind: RevisionKind; sourceId: string; parkingLotId?: string | null; active?: boolean; onCreated: (item: CatalogRevision) => void }) {
  const { user } = useAuth();
  const toast = useToast();
  const [busy, setBusy] = useState(false);
  const permission = (code: string) => hasAnyPermission(user, [code]);
  const scope = kind === "CARD_TYPE" || kind === "VOUCHER" || permission("PARKING_SCOPE_PARTNER") || ((kind === "PRICE_RULE" || kind === "VEHICLE_TYPE") && permission("PARKING_SCOPE_ASSIGNED"));
  if (!active || !scope || !["READ", "CREATE", "UPDATE"].every((action) => permission(`${kind}_${action}_ALL`))) return null;
  return <Button size="sm" variant="secondary" disabled={busy} className="tw-whitespace-nowrap" onClick={async (event) => {
    event.stopPropagation();
    setBusy(true);
    try {
      const { data } = await createCatalogRevision(kind, sourceId, parkingLotId);
      onCreated(data);
    } catch (error) {
      toast.error(error instanceof Error ? error.message : "Không thể tạo bản nháp. Vui lòng thử lại.");
    } finally { setBusy(false); }
  }}>{busy ? "Đang tạo..." : "Tạo bản nháp"}</Button>;
}

