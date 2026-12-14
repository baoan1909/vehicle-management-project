import { apiClient } from "@/core/api/apiClient";

export const revisionKinds = ["PRICE_PLAN", "PRICE_RULE", "TICKET_TYPE", "VEHICLE_TYPE", "VOUCHER", "CARD_TYPE"] as const;
export type RevisionKind = typeof revisionKinds[number];
export type CatalogRevision = {
  revisionId: string; kind: RevisionKind; sourceId: string; parkingLotId: string | null;
  sourceName: string; state: "DRAFT" | "PENDING" | "PUBLISHED" | "REJECTED" | "CANCELLED"; revision: number;
  fields: Record<string, string | null>; originalFields: Record<string, string | null>;
  requestedBy: string; approvedBy: string | null; createdAt: string; updatedAt: string;
  note: string | null; publishedId: string | null; sourceCurrent: boolean; canEdit: boolean; canPublish: boolean;
};
type Response<T> = { data: T; message: string };
const base = (kind: RevisionKind) => `/catalog/revisions/${kind}`;
const context = (parkingLotId?: string | null) => parkingLotId ? `?parkingLotId=${encodeURIComponent(parkingLotId)}` : "";
export const getCatalogRevisions = (kind: RevisionKind) => apiClient<Response<CatalogRevision[]>>(base(kind));
export const getCatalogRevision = (kind: RevisionKind, id: string) => apiClient<Response<CatalogRevision>>(`${base(kind)}/${id}`);
export const createCatalogRevision = (kind: RevisionKind, sourceId: string, parkingLotId?: string | null) => apiClient<Response<CatalogRevision>>(base(kind), { method: "POST", body: { sourceId, parkingLotId: parkingLotId || null } });
export const saveCatalogRevision = (item: CatalogRevision, fields: CatalogRevision["fields"]) => apiClient<Response<CatalogRevision>>(`${base(item.kind)}/${item.revisionId}${context(item.parkingLotId)}`, { method: "PUT", body: { expectedRevision: item.revision, fields } });
export const transitionCatalogRevision = (item: CatalogRevision, action: "submit" | "publish" | "reject" | "cancel", note?: string) => apiClient<Response<CatalogRevision>>(`${base(item.kind)}/${item.revisionId}/${action}${context(item.parkingLotId)}`, { method: "POST", body: { expectedRevision: item.revision, note: note || null } });
