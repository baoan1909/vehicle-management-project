import { expect, test, type Page } from "@playwright/test";
import type { RevisionKind } from "../src/features/catalog-revisions/api/catalogRevisionApi";
import { fixture } from "./catalog-pricing-fixture";
const scenarios = [
  { kind: "PRICE_PLAN", page: "plans", label: "Kế hoạch hiện hành", field: "Tên" },
  { kind: "PRICE_RULE", page: "rules", label: "Giá xe máy ban ngày", field: "Tên quy tắc" },
  { kind: "TICKET_TYPE", page: "tickets", label: "Vé ngày", field: "Tên" },
  { kind: "VEHICLE_TYPE", page: "vehicles", label: "Xe máy", field: "Tên" },
  { kind: "VOUCHER", page: "vouchers", label: "Ưu đãi ACTIVE", field: "Tên" },
  { kind: "CARD_TYPE", page: "card-types", label: "Thẻ khách vãng lai", field: "Tên" },
] as const;
type Scenario = typeof scenarios[number];
const drawer = (page: Page) => page.getByRole("dialog", { name: /Bản nháp thay thế/ });
async function create(page: Page, scenario: Scenario, actor = "partner") {
  const state = await fixture(page);
  Object.assign(state.rules[0], { isActive: true, lifecycleStatus: "ACTIVE" });
  Object.assign(state.vehicles[0], { isActive: true, lifecycleStatus: "ACTIVE" });
  state.enabledVehicles.push("vehicle-1");
  await page.goto(`/tests/catalog-pricing-harness.html?page=${scenario.page}&actor=${actor}`);
  if (scenario.page === "plans" || scenario.page === "rules") await page.getByRole("cell", { name: scenario.label, exact: true }).click();
  if (scenario.page === "vouchers") await page.getByRole("button", { name: "PROMO_ACTIVE", exact: true }).click();
  if (scenario.page === "card-types") await page.getByRole("button", { name: "Chi tiết", exact: true }).first().click();
  await page.getByRole("button", { name: "Tạo bản nháp", exact: true }).first().click();
  await expect(drawer(page)).toBeVisible();
  return state;
}
function source(state: Awaited<ReturnType<typeof fixture>>, kind: RevisionKind): any {
  return kind === "PRICE_PLAN" ? state.plan : kind === "PRICE_RULE" ? state.rules[0] : kind === "TICKET_TYPE" ? state.tickets[0] : kind === "VEHICLE_TYPE" ? state.vehicles[0] : kind === "VOUCHER" ? state.vouchers[0] : state.cardTypes[0];
}
async function showAll(page: Page, scenario: Scenario) {
  if (scenario.page === "vouchers") return;
  if (scenario.page === "tickets") { await page.getByRole("button", { name: /^Tất cả\s*\d/ }).click(); return; }
  await page.getByRole("button", { name: "Trạng thái", exact: true }).click();
  await page.locator(".vm-select-menu-panel").getByRole("button", { name: "Tất cả", exact: true }).click();
}
for (const scenario of scenarios) test(`${scenario.kind}: draft shares its list and replaces source only after review`, async ({ page }) => {
  const state = await create(page, scenario);
  const original = source(state, scenario.kind), before = original.name ?? original.ruleName, next = `Bản thay thế ${scenario.kind}`;
  const panel = drawer(page);
  await expect(panel.getByRole("textbox", { name: scenario.field, exact: true })).toHaveValue(before);
  await panel.getByRole("textbox", { name: scenario.field, exact: true }).fill(next);
  await expect(panel.getByRole("button", { name: "Gửi duyệt", exact: true })).toBeDisabled();
  await panel.getByRole("button", { name: "Lưu bản nháp", exact: true }).click();
  await expect(panel.getByRole("button", { name: "Lưu bản nháp", exact: true })).toBeDisabled();
  expect(original.name ?? original.ruleName).toBe(before);
  await panel.getByRole("button", { name: "Đóng", exact: true }).last().click();
  await showAll(page, scenario);
  await expect(page.getByText(next, { exact: true }).first()).toBeVisible();
  await expect(page.getByText(before, { exact: true }).first()).toBeVisible();
  expect(new URL(page.url()).searchParams.get("page")).toBe(scenario.page);
  expect(page.url()).not.toContain("/admin/catalog-revisions");
  await page.getByText(next, { exact: true }).first().click();
  await expect(panel.getByRole("textbox", { name: scenario.field, exact: true })).toHaveValue(next);
  await panel.getByRole("button", { name: "Gửi duyệt", exact: true }).click();
  await expect(panel.getByRole("button", { name: "Duyệt và xuất bản", exact: true })).toBeVisible();
  expect(original.name ?? original.ruleName).toBe(before);
  await panel.getByRole("button", { name: "Đóng", exact: true }).last().click();
  await expect(page.getByText("Chờ duyệt", { exact: true }).first()).toBeVisible();
  await page.getByText(next, { exact: true }).first().click();
  await panel.getByRole("button", { name: "Duyệt và xuất bản", exact: true }).click();
  await expect(panel).toHaveCount(0);
  await expect(page.getByText(next, { exact: true }).first()).toBeVisible();
  expect(state.revisions[0].state).toBe("PUBLISHED");
  if (scenario.kind === "PRICE_RULE") { expect(original.ruleName).toBe(before); expect(original.isActive).toBe(false); expect(state.rules.at(-1)?.ruleName).toBe(next); }
  else expect(original.name).toBe(next);
  expect(state.writes.map((write) => write.body.expectedRevision)).toEqual([undefined, 1, 2, 3]);
  expect(state.unexpected).toEqual([]);
});
test("assigned sender edits pending replacement without publication permission", async ({ page }) => {
  const state = await create(page, scenarios[1], "manager"); const panel = drawer(page);
  await panel.getByRole("button", { name: "Gửi duyệt", exact: true }).click();
  await expect(panel.getByText("Chờ duyệt", { exact: true })).toBeVisible();
  await panel.getByRole("textbox", { name: "Tên quy tắc", exact: true }).fill("Bản chờ duyệt mới nhất");
  await panel.getByRole("button", { name: "Lưu bản nháp", exact: true }).click();
  await expect(panel.getByRole("button", { name: "Lưu bản nháp", exact: true })).toBeDisabled();
  await expect(panel.getByRole("button", { name: "Duyệt và xuất bản", exact: true })).toHaveCount(0);
  expect(state.revisions[0].state).toBe("PENDING"); expect(state.rules[0].ruleName).toBe("Giá xe máy ban ngày");
  expect(state.writes.map((write) => write.body.expectedRevision)).toEqual([undefined, 1, 2]);
});
test("stale review stays blocked until explicit detail reload", async ({ page }) => {
  const state = await create(page, scenarios[1]); const panel = drawer(page);
  await panel.getByRole("button", { name: "Gửi duyệt", exact: true }).click();
  await expect(panel.getByRole("button", { name: "Duyệt và xuất bản", exact: true })).toBeVisible();
  state.revisions[0].revision++; state.revisions[0].fields.ruleName = "Nội dung vừa được sửa";
  await panel.getByRole("button", { name: "Duyệt và xuất bản", exact: true }).click();
  await expect(panel.getByRole("alert")).toBeVisible();
  await expect(panel.getByRole("button", { name: "Duyệt và xuất bản", exact: true })).toBeDisabled();
  expect(state.rules[0].isActive).toBe(true); expect(state.revisions[0].state).toBe("PENDING");
  const count = state.writes.length;
  await panel.getByRole("button", { name: "Tải lại", exact: true }).click();
  await expect(panel.getByRole("textbox", { name: "Tên quy tắc", exact: true })).toHaveValue("Nội dung vừa được sửa");
  expect(state.writes).toHaveLength(count);
  await panel.getByRole("button", { name: "Duyệt và xuất bản", exact: true }).click();
  await expect(panel).toHaveCount(0); expect(state.rules.at(-1)?.ruleName).toBe("Nội dung vừa được sửa");
});
test("refresh reopens the same pending revision while original remains active", async ({ page }) => {
  const state = await create(page, scenarios[0]); const panel = drawer(page);
  await panel.getByRole("textbox", { name: "Tên", exact: true }).fill("Kế hoạch chờ thay thế");
  await panel.getByRole("button", { name: "Lưu bản nháp", exact: true }).click();
  await expect(panel.getByRole("button", { name: "Gửi duyệt", exact: true })).toBeEnabled();
  await panel.getByRole("button", { name: "Gửi duyệt", exact: true }).click();
  await expect(panel.getByText("Chờ duyệt", { exact: true })).toBeVisible(); await page.reload();
  await expect(panel.getByRole("textbox", { name: "Tên", exact: true })).toHaveValue("Kế hoạch chờ thay thế");
  await expect(panel.getByText("Chờ duyệt", { exact: true })).toBeVisible();
  expect(state.plan.name).toBe("Kế hoạch hiện hành"); expect(state.revisions).toHaveLength(1);
});
test("reader can inspect replacement but cannot edit or approve", async ({ page }) => {
  const state = await create(page, scenarios[5]);
  await drawer(page).getByRole("button", { name: "Gửi duyệt", exact: true }).click();
  await expect(drawer(page).getByText("Chờ duyệt", { exact: true })).toBeVisible();
  await page.goto("/tests/catalog-pricing-harness.html?page=card-types&actor=readonly&revisionId=revision-1");
  await expect(drawer(page).getByRole("textbox", { name: "Tên", exact: true })).toBeDisabled();
  await expect(drawer(page).getByRole("button", { name: /Lưu bản nháp|Gửi duyệt|Duyệt và xuất bản|Hủy bản nháp/ })).toHaveCount(0);
  expect(state.writes).toHaveLength(2);
});
for (const width of [390, 1280]) test(`replacement drawer fits at ${width}px`, async ({ page }, testInfo) => {
  await page.setViewportSize({ width, height: 900 }); await create(page, scenarios[4]);
  await expect(drawer(page).getByRole("textbox", { name: "Tên", exact: true })).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(width);
  await page.screenshot({ path: testInfo.outputPath(`inline-revision-${width}.png`), animations: "disabled" });
});


test("replacement rows cannot enter ordinary catalog bulk mutations", async ({ page }) => {
  const state = await create(page, scenarios[0]);
  await drawer(page).getByRole("button", { name: "Đóng", exact: true }).last().click();
  await showAll(page, scenarios[0]);
  await expect(page.getByRole("checkbox", { name: "Chọn VISITOR (bản thay thế)", exact: true })).toBeDisabled();
  await page.getByRole("checkbox", { name: "Chọn tất cả kế hoạch trong trang", exact: true }).check();
  await expect(page.getByText("Đã chọn 1 mục", { exact: true })).toBeVisible();
  await expect(page.getByRole("button", { name: "Sửa đã chọn", exact: true })).toHaveCount(0);
  expect(state.writes).toHaveLength(1);
  expect(state.plan.isActive).toBe(true);
});
