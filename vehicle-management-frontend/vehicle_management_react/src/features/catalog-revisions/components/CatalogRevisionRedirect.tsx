import { Navigate, useSearchParams } from "react-router-dom";
import { useAuth } from "@/core/auth/useAuth";
import { hasAnyPermission } from "@/shared/auth/permissions";
import { revisionKinds, type RevisionKind } from "../api/catalogRevisionApi";

const listPaths: Record<RevisionKind, string> = {
  PRICE_PLAN: "/admin/price-plans", PRICE_RULE: "/admin/price-rules", TICKET_TYPE: "/admin/ticket",
  VEHICLE_TYPE: "/admin/vehicle", VOUCHER: "/admin/vouchers", CARD_TYPE: "/admin/card-types",
};
/** Preserve existing bookmarks without keeping a separate revision workspace. */
export function CatalogRevisionRedirect() {
  const [params] = useSearchParams();
  const { user } = useAuth();
  const allowed = revisionKinds.filter((kind) => hasAnyPermission(user, [`${kind}_READ_ALL`]));
  const requested = params.get("kind") as RevisionKind;
  const kind = allowed.includes(requested) ? requested : allowed[0];
  const next = new URLSearchParams();
  for (const key of ["revisionId", "parkingLotId"]) if (params.get(key)) next.set(key, params.get(key)!);
  return <Navigate replace to={`${kind ? listPaths[kind] : "/admin"}${next.size ? `?${next}` : ""}`} />;
}
