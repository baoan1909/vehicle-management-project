import { useCallback, useEffect, useRef, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { useAuth } from "@/core/auth/useAuth";
import { hasAnyPermission } from "@/shared/auth/permissions";
import { getCatalogRevisions, type CatalogRevision, type RevisionKind } from "./api/catalogRevisionApi";

export const revisionRowId = (item: CatalogRevision) => `revision:${item.revisionId}`;
export const isRevisionRowId = (id: string) => id.startsWith("revision:");

export function useCatalogRevisionList(kind: RevisionKind) {
  const { user } = useAuth();
  const canRead = hasAnyPermission(user, [`${kind}_READ_ALL`]);
  const [params, setParams] = useSearchParams();
  const [revisions, setRevisions] = useState<CatalogRevision[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const generation = useRef(0);
  const mounted = useRef(false);
  const refresh = useCallback(async () => {
    const request = ++generation.current;
    if (!canRead) { setRevisions([]); setLoading(false); return; }
    setLoading(true); setError("");
    try {
      const response = await getCatalogRevisions(kind);
      if (mounted.current && request === generation.current) setRevisions(response.data);
    } catch (failure) {
      if (mounted.current && request === generation.current) setError(failure instanceof Error ? failure.message : "Không thể tải bản nháp thay thế.");
    } finally {
      if (mounted.current && request === generation.current) setLoading(false);
    }
  }, [kind, canRead]);
  useEffect(() => {
    mounted.current = true;
    void refresh();
    return () => { mounted.current = false; ++generation.current; };
  }, [refresh]);
  const update = (item: CatalogRevision) => {
    ++generation.current;
    setLoading(false);
    setRevisions((current) => [item, ...current.filter((row) => row.revisionId !== item.revisionId)]);
  };
  const open = (id: string) => setParams((current) => {
    const next = new URLSearchParams(current);
    next.set("revisionId", id.replace(/^revision:/, ""));
    return next;
  });
  const close = () => setParams((current) => {
    const next = new URLSearchParams(current); next.delete("revisionId"); return next;
  }, { replace: true });
  return {
    revisions: revisions.filter((item) => item.state !== "PUBLISHED" && item.state !== "CANCELLED"),
    openId: params.get("revisionId"), loading, error, refresh, update, open, close,
    created: (item: CatalogRevision) => { update(item); open(item.revisionId); },
  };
}
