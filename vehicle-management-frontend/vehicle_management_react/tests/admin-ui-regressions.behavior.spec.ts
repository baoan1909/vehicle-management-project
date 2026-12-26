import { expect, test, type Page } from "@playwright/test";
import { fixture as catalogFixture } from "./catalog-pricing-fixture";

const envelope = (data: unknown) => ({ success: true, data, message: "Thành công" });
const emptyPage = { content: null, page: 0, size: 10, totalPages: 0, totalElements: 0 };
const guide = { guideId: "guide-1", featureId: "feature-1", code: "TEST_GUIDE", status: "DRAFT", displayType: "MODAL", replayPolicy: "MANUAL_ONLY", contextKey: "TEST", priority: 0, displayOrder: 0, currentVersion: 0, lockVersion: 0 };
const version = { guideVersionId: "version-1", guideId: "guide-1", versionNumber: 1, title: "Hướng dẫn kiểm thử", audienceMode: "ALL_AUTHENTICATED", steps: null, audiences: null };
const datasets = ["devices", "parking-reviews", "subscriptions", "avatars", "support-categories", "user-guides", "guide-features", "guide-versions", "ai-models"];

async function mockLists(page: Page, withDraft = false) {
  const state = { published: false, errors: [] as string[], writes: [] as string[] };
  page.on("pageerror", (error) => state.errors.push(error.message));
  await page.route("**/*", async (route) => {
    const request = route.request();
    if (!["fetch", "xhr"].includes(request.resourceType())) return route.continue();
    const path = new URL(request.url()).pathname;
    let data: unknown = [];
    if (request.method() !== "GET") {
      state.writes.push(path);
      if (path.endsWith("/publish")) state.published = true;
      data = { ...guide, currentVersion: 1, status: "PUBLISHED" };
    } else if (path.endsWith("/data-exports/catalog")) {
      data = datasets.map((id) => ({ id, title: id, columns: [{ key: "name", label: "Tên" }] }));
    } else if (path.endsWith("/user-guide-features")) data = { ...emptyPage };
    else if (path.endsWith("/user-guides/counts")) data = { all: 1, draft: state.published ? 0 : 1, published: state.published ? 1 : 0, inactive: 0, archived: 0 };
    else if (path.endsWith("/user-guides")) data = withDraft && !state.published ? { ...emptyPage, content: [guide], totalElements: 1, totalPages: 1 } : { ...emptyPage };
    else if (path.endsWith("/guide-1/versions")) data = [{ ...version, publishedAt: state.published ? "2026-12-19T01:00:00Z" : null }];
    else if (path.endsWith("/parking-lot-reviews")) data = { ...emptyPage, content: [], summary: { averageRating: null, reviewCount: 0, distribution: {} } };
    else if (path.endsWith("/parking-lots")) data = [{ parkingLotId: "lot-1", code: "LOT-4F1131B3D9BD", name: "Bãi xe Trường học A", status: "ACTIVE", organizationId: "org-1" }];
    else if (path.endsWith("/lanes")) data = [{ laneId: "lane-1", code: "LANE-A1FF6B3B4A39", laneCode: "LANE-A1FF6B3B4A39", parkingLotId: "lot-1", gateId: "gate-1", zoneId: "zone-1", defaultVehicleTypeId: "vehicle-1", direction: "IN", status: "ACTIVE" }];
    else if (path.endsWith("/gates")) data = [{ gateId: "gate-1", zoneId: "zone-1", code: "GATE_1", status: "ACTIVE" }];
    else if (path.endsWith("/zones")) data = [{ zoneId: "zone-1", parkingLotId: "lot-1", name: "Khu A", status: "ACTIVE", trackingMode: "CAPACITY" }];
    else if (path.endsWith("/vehicle-types")) data = [{ vehicleTypeId: "vehicle-1", code: "MOTORBIKE", name: "Xe máy", isActive: true }];
    return route.fulfill({ json: envelope(data) });
  });
  return state;
}

for (const name of ["devices", "reviews", "subscriptions", "avatars", "support-categories", "guides", "ai"]) {
  test(`${name}: export aligns with refresh on the right`, async ({ page }) => {
    await page.setViewportSize({ width: 1600, height: 1000 });
    const state = await mockLists(page);
    await page.goto(`/tests/catalog-pricing-harness.html?page=${name}`);
    const exporter = page.getByRole("button", { name: /Xuất dữ liệu/ }).first();
    const refresh = page.getByRole("button", { name: /Làm mới/ }).first();
    await expect(exporter).toBeVisible(); await expect(refresh).toBeVisible();
    const a = (await exporter.boundingBox())!, b = (await refresh.boundingBox())!;
    expect(Math.abs(a.y + a.height / 2 - b.y - b.height / 2)).toBeLessThanOrEqual(6);
    expect(a.x).toBeGreaterThan(800);
    expect(state.errors).toEqual([]);
  });
}

test("publishing the final draft tolerates a null list and keeps the page usable", async ({ page }) => {
  const state = await mockLists(page, true);
  await page.goto("/tests/catalog-pricing-harness.html?page=guides");
  await page.getByRole("button", { name: "Phiên bản", exact: true }).click();
  await page.getByRole("button", { name: "Phát hành", exact: true }).click();
  await page.getByRole("button", { name: "Xác nhận", exact: true }).click();
  await expect.poll(() => state.published).toBe(true);
  await expect(page.getByRole("dialog", { name: "Xác nhận phát hành", exact: true })).toHaveCount(0);
  await page.keyboard.press("Escape");
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await expect(page.getByText("Chưa có hướng dẫn nào phù hợp.", { exact: true })).toBeVisible();
  await page.getByRole("button", { name: /Làm mới/ }).click();
  await expect(page.getByRole("heading", { name: "Hướng dẫn sử dụng", exact: true })).toBeVisible();
  expect(state.errors).toEqual([]);
});

test("staff with a customer record keeps internal onboarding even without effective permissions", async ({ page }) => {
  await page.goto("/tests/catalog-pricing-harness.html?page=probe&actor=staff-customer");
  await expect(page.getByTestId("profile")).toHaveText("/admin/profile");
  await expect(page.getByTestId("landing")).toHaveText("/admin/profile");
  await expect(page.getByTestId("customer-notice")).toHaveText("false");
});

test("card types are absent from platform navigation and blocked by the route policy", async ({ page }) => {
  await page.goto("/tests/catalog-pricing-harness.html?page=probe&actor=platform");
  await expect(page.getByTestId("card-route")).toHaveText("false");
  await expect(page.getByTestId("menu")).not.toContainText("/admin/card-types");
});

for (const actor of ["manager", "readonly"]) test(`${actor} can inspect card types without mutation controls`, async ({ page }) => {
  const state = await catalogFixture(page);
  await page.goto(`/tests/catalog-pricing-harness.html?page=card-types&actor=${actor}`);
  await expect(page.getByText("Thẻ khách vãng lai", { exact: true })).toBeVisible();
  await expect(page.getByRole("button", { name: "Thêm loại thẻ" })).toHaveCount(0);
  await page.getByRole("button", { name: "Chi tiết", exact: true }).click();
  await expect(page.getByRole("dialog").getByRole("button", { name: /Tạo bản nháp|Chỉnh sửa|Ngưng sử dụng/ })).toHaveCount(0);
  expect(state.writes).toEqual([]);
});

test("partner can create and deactivate a card type using the shared forms", async ({ page }) => {
  const state = await catalogFixture(page);
  await page.goto("/tests/catalog-pricing-harness.html?page=card-types");
  await page.getByRole("button", { name: "Thêm loại thẻ" }).click();
  await page.getByRole("textbox", { name: "Mã loại thẻ", exact: true }).fill("VIP");
  await page.getByRole("textbox", { name: "Tên loại thẻ", exact: true }).fill("Thẻ VIP");
  await page.getByRole("button", { name: "Lưu loại thẻ", exact: true }).click();
  await expect(page.getByRole("cell", { name: "Thẻ VIP", exact: true })).toBeVisible();
  await page.getByRole("row").filter({ has: page.getByRole("cell", { name: "Thẻ VIP", exact: true }) }).getByRole("button", { name: "Chi tiết" }).click();
  await page.getByRole("button", { name: "Ngưng sử dụng", exact: true }).click();
  await page.getByRole("dialog", { name: "Ngưng sử dụng loại thẻ?" }).getByRole("button", { name: "Ngưng sử dụng", exact: true }).click();
  await expect.poll(() => state.cardTypes.find((item) => item.code === "VIP")?.isActive).toBe(false);
  await expect(page.getByRole("row").filter({ has: page.getByRole("cell", { name: "Thẻ VIP", exact: true }) })).toContainText("Ngưng sử dụng");
  expect(state.writes.map((write) => write.method)).toEqual(["POST", "DELETE"]);
  expect(state.unexpected).toEqual([]);
});

for (const width of [1280, 1920]) test(`operation dropdowns and RFID fit their borders at ${width}px`, async ({ page }, testInfo) => {
  await page.setViewportSize({ width, height: 1000 });
  const state = await mockLists(page);
  await page.goto("/tests/catalog-pricing-harness.html?page=swipe");
  const reader = page.getByRole("textbox", { name: "Mã đầu đọc RFID", exact: true });
  await expect(reader).toBeVisible();
  for (const label of ["Chọn bãi xe vận hành", "Chọn làn xe", "Chọn camera", "Chọn loại xe check-in"]) {
    const trigger = page.getByRole("button", { name: label, exact: true }).first();
    await expect(trigger).toBeVisible();
    for (const candidate of await page.getByRole("button", { name: label, exact: true }).all()) {
      const fits = await candidate.evaluate((element) => {
      let parent = element.parentElement;
      while (parent && Number.parseFloat(getComputedStyle(parent).borderTopWidth) === 0) parent = parent.parentElement;
      if (!parent) return false;
      const frame = parent.getBoundingClientRect(), inner = element.getBoundingClientRect();
      return inner.top >= frame.top && inner.bottom <= frame.bottom;
    });
      expect(fits).toBe(true);
    }
  }
  const inputBox = (await reader.boundingBox())!, vehicleBox = (await page.getByRole("button", { name: "Chọn loại xe check-in", exact: true }).boundingBox())!;
  expect(Math.abs(inputBox.y + inputBox.height / 2 - vehicleBox.y - vehicleBox.height / 2)).toBeLessThanOrEqual(2);
  await page.screenshot({ path: testInfo.outputPath(`operation-${width}.png`), animations: "disabled" });
  expect(state.errors).toEqual([]);
});

for (const source of ["registered-name", "registered-code", "catalog"] as const) {
  test(`registered card displays its actual vehicle type from ${source}`, async ({ page }) => {
    const state = await mockLists(page);
    const registeredCard = {
      cardId: "card-1", cardNumber: "CARD-REGISTERED", uid: "2029a175-e3d0-4bfe-b883-07814ba5ce11", cardTypeId: "registered",
      status: "ASSIGNED", subscriptionStatus: "ACTIVE", effectiveFrom: "2000-01-01", effectiveTo: "2099-12-31",
      registeredVehicleTypeId: source === "catalog" ? "vehicle-1" : "canonical-car",
      registeredVehicleTypeCode: "CAR",
      ...(source === "registered-code" ? {} : { registeredVehicleTypeName: source === "catalog" ? "Xe máy" : "Ô tô" }),
    };
    await page.route("**/vehicle-management/api/**", async (route) => {
      const url = new URL(route.request().url());
      const path = url.pathname;
      if (path.endsWith("/card-types")) return route.fulfill({ json: envelope([
        { cardTypeId: "registered", code: "REGISTERED", name: "Thẻ đăng ký", isActive: true },
      ]) });
      if (path.endsWith("/operation-validation")) return route.fulfill({ json: envelope(registeredCard) });
      if (path.endsWith("/cards")) return route.fulfill({ json: envelope(url.searchParams.get("status") !== "ASSIGNED" ? [] : [registeredCard]) });
      return route.fallback();
    });
    await page.goto("/tests/catalog-pricing-harness.html?page=swipe");
    await page.getByRole("button", { name: "Chọn thẻ có sẵn", exact: true }).click();
    await page.getByRole("button", { name: new RegExp(`CARD-REGISTERED.*${registeredCard.uid}`) }).click();
    const vehicleType = page.getByRole("button", { name: "Chọn loại xe check-in", exact: true });
    await expect(vehicleType).toBeDisabled();
    await expect(vehicleType).toHaveText(source === "catalog" ? "Xe máy" : source === "registered-code" ? "CAR" : "Ô tô");
    expect(state.errors).toEqual([]);
  });
}

test("lane details display and copy the UUID for each reader direction", async ({ page, context }, testInfo) => {
  const state = await mockLists(page);
  await context.grantPermissions(["clipboard-read", "clipboard-write"]);
  const lanes = ["IN", "OUT"].map((direction, index) => ({
    laneId: `00000000-0000-4000-8000-00000000000${index + 1}`, gateId: "gate-1", direction, status: "ACTIVE",
    code: `TEST-${direction}`, name: direction === "IN" ? "Làn vào thử nghiệm" : "Làn ra thử nghiệm",
  }));
  await page.route("**/vehicle-management/api/**", async (route) => {
    const path = new URL(route.request().url()).pathname;
    if (path.endsWith("/levels")) return route.fulfill({ json: envelope([
      { parkingLevelId: "level-1", parkingLotId: "lot-1", code: "GROUND", name: "Tầng trệt", status: "ACTIVE" },
    ]) });
    if (path.endsWith("/zones")) return route.fulfill({ json: envelope([
      { zoneId: "zone-1", parkingLotId: "lot-1", parkingLevelId: "level-1", code: "ZONE-A", name: "Khu A", status: "ACTIVE", trackingMode: "CAPACITY", capacity: 100 },
    ]) });
    if (path.endsWith("/gates")) return route.fulfill({ json: envelope([
      { gateId: "gate-1", zoneId: "zone-1", code: "GATE-A", name: "Cổng thử nghiệm", status: "ACTIVE" },
    ]) });
    if (path.endsWith("/lanes")) return route.fulfill({ json: envelope(lanes) });
    return route.fallback();
  });
  await page.goto("/tests/catalog-pricing-harness.html?page=structure&lotId=lot-1");
  await expect(page.getByText("Cổng thử nghiệm", { exact: true }).first()).toBeVisible();
  const expandGate = page.getByRole("button", { name: "Mở rộng Cổng thử nghiệm", exact: true });
  if (await expandGate.isVisible()) await expandGate.click();
  for (const lane of lanes) {
    await page.getByRole("button", { name: new RegExp(`${lane.code}.*${lane.name}`) }).click();
    await expect(page.getByText(lane.laneId, { exact: true })).toBeVisible();
    await expect(page.getByText(lane.direction === "IN" ? "checkInLaneId" : "checkOutLaneId", { exact: true })).toBeVisible();
    await page.getByRole("button", { name: "Sao chép UUID làn", exact: true }).click();
    await expect.poll(() => page.evaluate(() => navigator.clipboard.readText())).toBe(lane.laneId);
  }
  await page.screenshot({ path: testInfo.outputPath("lane-uuid-details.png"), animations: "disabled" });
  expect(state.errors).toEqual([]);
});
