import React from "react";
import { createRoot } from "react-dom/client";
import { AppProviders } from "@/app/providers/AppProviders";
import { PlatformMonitoringScopeProvider } from "@/shared/monitoring/PlatformMonitoringScope";
import { ListExportButton } from "@/shared/export/ListExportButton";
import "@/app/styles/tailwind.css";
import "@/app/styles/globals.css";

function Probe() {
  return <PlatformMonitoringScopeProvider><main style={{ padding: 24 }}>
    <h1>Danh sách thẻ</h1>
    <ListExportButton source={{ dataset: "cards", pageKeys: ["card-2", "card-1"], context: { parkingLotId: "lot-1" }, query: { keyword: "khach" } }} />
    <table><thead><tr><th>Mã thẻ</th><th>Khách hàng</th></tr></thead><tbody><tr><td>0001</td><td>Nguyễn An</td></tr></tbody></table>
  </main></PlatformMonitoringScopeProvider>;
}
createRoot(document.getElementById("root")!).render(<AppProviders><Probe /></AppProviders>);
