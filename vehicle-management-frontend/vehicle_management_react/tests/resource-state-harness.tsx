import { useCallback, useState } from "react";
import { createRoot } from "react-dom/client";
import { apiClient } from "@/core/api/apiClient";
import { useApiResource } from "@/hooks/useApiResource";
import { DataState, ApiErrorState } from "@/shared/components/ui/DataState";

function ResourceProbe() {
  const [owner, setOwner] = useState("account-a");
  const load = useCallback((signal: AbortSignal) => apiClient<{ owner: string }>(`/public/resource-probe/${owner}`, { signal, skipAuth: true, timeoutMs: 5000 }), [owner]);
  const resource = useApiResource(load, owner);
  return <>
    <button type="button" onClick={() => setOwner("account-b")}>Chuyển tài khoản</button>
    <button type="button" onClick={resource.retry}>Tải lại dữ liệu</button>
    {resource.loading ? <DataState kind="loading" title="Đang tải dữ liệu tài khoản" /> : null}
    <ApiErrorState error={resource.error} fallback="Không tải được dữ liệu tài khoản" onRetry={resource.retry} />
    {resource.ready ? <output aria-label="Dữ liệu tài khoản">{resource.data?.owner}</output> : null}
  </>;
}
createRoot(document.getElementById("root")!).render(<ResourceProbe />);
