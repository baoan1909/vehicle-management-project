import type { CatalogRevision } from "./api/catalogRevisionApi";
import { revisionRowId } from "./useCatalogRevisionList";

export function withRevisionRows<T extends { id: string }>(sources: T[], revisions: CatalogRevision[], project: (source: T, item: CatalogRevision) => T): T[] {
  const sourceById = new Map(sources.map((source) => [source.id, source]));
  const proposals = revisions.flatMap((item) => {
    const source = sourceById.get(item.sourceId);
    return source ? [project(source, item)] : [];
  });
  return [...proposals, ...sources];
}
export function namedRevisionRow<T extends { id: string; code: string; name: string; description: string; status: string }>(source: T, item: CatalogRevision): T & { revision: CatalogRevision } {
  return { ...source, id: revisionRowId(item), code: item.fields.code ?? source.code, name: item.fields.name ?? source.name,
    description: item.fields.description ?? "", status: "draft", revision: item };
}
