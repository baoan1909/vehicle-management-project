import { useState } from "react";

export function useListSelection(eligibleIds: string[], pageIds: string[], scopeKey: string) {
  const [state, setState] = useState<{ scopeKey: string; ids: Set<string> }>({ scopeKey, ids: new Set() });
  const selectedIds = new Set(eligibleIds.filter((id) => state.scopeKey === scopeKey && state.ids.has(id)));
  const setSelectedIds = (ids: string[]) => setState({ scopeKey, ids: new Set(ids.filter((id) => eligibleIds.includes(id))) });
  const toggle = (id: string) => setState((previous) => {
    const ids = new Set(previous.scopeKey === scopeKey ? previous.ids : []);
    if (ids.has(id)) ids.delete(id); else ids.add(id);
    return { scopeKey, ids };
  });
  const allOnPage = pageIds.length > 0 && pageIds.every((id) => selectedIds.has(id));
  const togglePage = () => setSelectedIds(allOnPage
    ? [...selectedIds].filter((id) => !pageIds.includes(id))
    : [...new Set([...selectedIds, ...pageIds])]);

  return { selectedIds, setSelectedIds, toggle, togglePage, allOnPage,
    someOnPage: !allOnPage && pageIds.some((id) => selectedIds.has(id)), clear: () => setSelectedIds([]) };
}
