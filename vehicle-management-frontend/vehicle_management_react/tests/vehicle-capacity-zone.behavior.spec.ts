import { test, expect } from "@playwright/test";
import { fixture } from "./catalog-pricing-fixture";

for (const actor of ["partner", "manager"]) for (const trackingMode of ["CAPACITY", "SPACE"]) test(`${actor} ${trackingMode}: edits separate type limits and retains stopped type data`, async ({ page }, testInfo) => {
  await fixture(page);
  const zone = {
    zoneId: "zone-1", parkingLotId: "lot-1", parkingLevelId: "level-1", code: "ZONE-A", name: "Khu A",
    status: "ACTIVE", trackingMode, capacity: 28, vehicleTypeId: "car", vehicleTypeIds: ["car", "bike"],
    vehicleTypeConfigurations: {
      car: { configuredCapacity: 14, unavailableCapacity: 0, acceptingNew: true },
      bike: { configuredCapacity: 14, unavailableCapacity: 0, acceptingNew: true },
    },
    layoutStatus: trackingMode === "SPACE" ? "PUBLISHED" : "NOT_CONFIGURED", layoutVersion: 1,
  };
  const writes: Record<string, unknown>[] = [];
  await page.route("**/vehicle-management/api/**", async (route) => {
    const path = new URL(route.request().url()).pathname;
    let data: unknown;
    if (path.endsWith("/parking-lots")) data = [{ parkingLotId: "lot-1", organizationId: "org-1", code: "LOT-A", name: "Bãi A", status: "ACTIVE" }];
    else if (path.endsWith("/parking-lots/lot-1")) data = { parkingLotId: "lot-1", organizationId: "org-1", code: "LOT-A", name: "Bãi A", status: "ACTIVE" };
    else if (path.endsWith("/levels")) data = [{ parkingLevelId: "level-1", parkingLotId: "lot-1", code: "GROUND", name: "Tầng trệt", status: "ACTIVE" }];
    else if (path.endsWith("/zones/zone-1")) {
      if (route.request().method() === "PUT") writes.push(route.request().postDataJSON());
      data = zone;
    } else if (path.endsWith("/zones")) data = [zone];
    else if (path.endsWith("/vehicle-types")) data = [
      { vehicleTypeId: "car", code: "CAR", name: "Ô tô", isActive: true },
      { vehicleTypeId: "bike", code: "MOTORBIKE", name: "Xe máy", isActive: true },
    ];
    else if (path.endsWith("/gates") || path.endsWith("/lanes")) data = [];
    else return route.fallback();
    return route.fulfill({ json: { success: true, data } });
  });
  await page.setViewportSize({ width: 1440, height: 1000 });
  await page.goto(`/tests/catalog-pricing-harness.html?page=structure&lotId=lot-1&actor=${actor}`);
  await page.getByRole("button", { name: /Khu A.*ZONE-A|ZONE-A.*Khu A/ }).first().click();
  await page.getByRole("button", { name: "Chỉnh sửa", exact: true }).last().click();
  const dialog = page.getByRole("dialog");
  await expect(dialog.getByRole("spinbutton", { name: "Số lượng Ô tô", exact: true })).toHaveValue("14");
  await dialog.getByRole("spinbutton", { name: "Số lượng Xe máy", exact: true }).fill("20");
  await dialog.getByRole("checkbox", { name: "Phục vụ Ô tô", exact: true }).uncheck();
  await expect(dialog.getByRole("spinbutton", { name: "Số lượng Ô tô", exact: true })).toBeDisabled();
  await expect(dialog.getByText(/Ngừng nhận mới · giữ quyền cũ/)).toBeVisible();
  await page.screenshot({ path: testInfo.outputPath(`quota-${trackingMode}.png`), animations: "disabled" });
  await dialog.getByRole("button", { name: "Lưu khu" }).click();
  await expect.poll(() => writes.length).toBe(1);
  expect(writes[0].vehicleTypeConfigurations).toEqual({
    car: { configuredCapacity: 14, unavailableCapacity: 0, acceptingNew: false },
    bike: { configuredCapacity: 20, unavailableCapacity: 0, acceptingNew: true },
  });
});
