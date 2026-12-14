import { expect, test } from "@playwright/test";
import { fixture, plan } from "./catalog-pricing-fixture";

test("catalog multi-selection confirms in project popup and reports partial failures", async ({ page }) => {
  const state = await fixture(page, { failSecondVehicle: true });
  const nativeDialogs: string[] = []; page.on("dialog", async (dialog) => { nativeDialogs.push(dialog.message()); await dialog.dismiss(); });
  await page.goto("/tests/catalog-pricing-harness.html?page=vehicles", { waitUntil: "domcontentloaded" });
  await page.getByRole("button", { name: "Xem nháp", exact: true }).click();
  await page.getByRole("checkbox", { name: "Chọn Xe máy", exact: true }).check();
  const all = page.getByRole("checkbox", { name: "Chọn tất cả loại phương tiện trong trang" });
  await expect(all).toHaveJSProperty("indeterminate", true);
  await all.check();
  await expect(page.getByText("Đã chọn 2 mục", { exact: true })).toBeVisible();
  await page.getByRole("button", { name: "Kích hoạt đã chọn", exact: true }).click();
  const dialog = page.getByRole("dialog", { name: "Kích hoạt các loại phương tiện đã chọn" });
  await dialog.getByRole("button", { name: "Hủy", exact: true }).click();
  expect(state.writes).toHaveLength(0);
  await page.getByRole("button", { name: "Kích hoạt đã chọn", exact: true }).click();
  await page.getByRole("dialog", { name: "Kích hoạt các loại phương tiện đã chọn" }).getByRole("button", { name: "Xác nhận", exact: true }).click();
  await expect(page.getByRole("status").filter({ hasText: "Hoàn tất một phần" })).toBeVisible();
  await expect(page.getByRole("status").filter({ hasText: "Hoàn tất một phần" })).toHaveCount(1);
  await expect(page.getByText("1 mục thành công, 1 mục chưa xử lý được. Bạn có thể thử lại các mục còn chọn.", { exact: true })).toBeVisible();
  await expect(page.getByText(/^Kết quả:/)).toHaveCount(0);
  expect(state.enabledVehicles).toEqual(["vehicle-1"]);
  await expect(page.getByRole("checkbox", { name: "Chọn Ô tô", exact: true })).toBeChecked();
  expect(nativeDialogs).toEqual([]);
  expect(state.unexpected).toEqual([]);
});

test("thirty failed rule submissions produce one concise toast and keep failed items selected", async ({ page }, testInfo) => {
  const state = await fixture(page, { failAllRuleSubmissions: true });
  const template = state.rules[0];
  state.rules.splice(0, state.rules.length, ...Array.from({ length: 30 }, (_, index) => ({ ...template,
    priceRuleId: `rule-${index + 1}`, ruleName: `Quy tắc giá ${index + 1}` })));
  await page.setViewportSize({ width: 1280, height: 900 });
  await page.goto("/tests/catalog-pricing-harness.html?page=rules&actor=manager", { waitUntil: "domcontentloaded" });
  await page.getByRole("button", { name: "Xem nháp", exact: true }).click();
  await page.getByRole("button", { name: "Số dòng mỗi trang", exact: true }).click();
  await page.getByRole("button", { name: "20", exact: true }).click();
  await page.getByRole("checkbox", { name: "Chọn tất cả quy tắc trong trang", exact: true }).check();
  await page.getByRole("button", { name: "2", exact: true }).click();
  await page.getByRole("checkbox", { name: "Chọn tất cả quy tắc trong trang", exact: true }).check();
  const selection = page.getByRole("region", { name: "Thao tác trên các mục đã chọn" });
  await expect(selection.getByText("Đã chọn 30 mục", { exact: true })).toBeVisible();
  await selection.getByRole("button", { name: "Gửi duyệt đã chọn", exact: true }).click();
  await page.getByRole("dialog", { name: "Gửi duyệt quy tắc giá đã chọn", exact: true }).getByRole("button", { name: "Xác nhận", exact: true }).click();
  const toast = page.getByRole("status").filter({ hasText: "Thao tác không thành công" });
  await expect(toast).toHaveCount(1);
  await expect(toast).toContainText("Không thể hoàn tất thao tác với 30 mục đã chọn. Vui lòng thử lại.");
  await expect(page.getByText("Không tìm thấy dữ liệu được yêu cầu.", { exact: true })).toHaveCount(0);
  await expect(page.getByText(/^Kết quả:/)).toHaveCount(0);
  await expect(selection.getByText("Đã chọn 30 mục", { exact: true })).toBeVisible();
  expect(state.writes.filter((request) => request.path.endsWith("/submit"))).toHaveLength(30);
  await page.screenshot({ path: testInfo.outputPath("batch-error-toast-desktop.png"), animations: "disabled", fullPage: true });
  await page.setViewportSize({ width: 390, height: 844 });
  await expect(toast).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(true);
  await page.screenshot({ path: testInfo.outputPath("batch-error-toast-mobile.png"), animations: "disabled", fullPage: true });
  await toast.getByRole("button", { name: "Đóng thông báo", exact: true }).click();
  await expect(toast).toHaveCount(0);
  await expect(selection.getByText("Đã chọn 30 mục", { exact: true })).toBeVisible();
  expect(state.unexpected).toEqual([]);
});
test("selection actions stay at the bottom center of main and close only when selection is cleared", async ({ page }, testInfo) => {
  const state = await fixture(page);
  await page.setViewportSize({ width: 1280, height: 900 });
  await page.goto("/tests/catalog-pricing-harness.html?page=vehicles", { waitUntil: "domcontentloaded" });
  await page.getByRole("button", { name: "Xem nháp", exact: true }).click();
  const main = page.locator("[data-admin-main]");
  await main.evaluate((element) => { element.style.marginLeft = "248px"; element.style.paddingTop = "72px"; });
  const popup = page.getByRole("region", { name: "Thao tác trên các mục đã chọn" });
  await expect(popup).toHaveCount(0);
  const checkbox = page.getByRole("checkbox", { name: "Chọn Xe máy", exact: true });
  await checkbox.check();
  const expectBottomCentered = () => expect.poll(async () => {
    const box = await popup.boundingBox();
    const bounds = await main.boundingBox();
    if (!box || !bounds) return false;
    const viewport = page.viewportSize()!;
    const centerX = (Math.max(0, bounds.x) + Math.min(viewport.width, bounds.x + bounds.width)) / 2;
    const bottom = Math.min(viewport.height, bounds.y + bounds.height) - 32;
    return Math.abs(box.x + box.width / 2 - centerX) < 2 && Math.abs(box.y + box.height - bottom) < 2;
  }).toBe(true);
  await expectBottomCentered();
  await page.getByRole("heading", { name: "Loại phương tiện", exact: true }).click();
  await page.keyboard.press("Escape");
  await expect(popup.getByText("Đã chọn 1 mục", { exact: true })).toBeVisible();
  await page.screenshot({ path: testInfo.outputPath("selection-popup-desktop.png"), fullPage: true });
  await main.evaluate((element) => { element.style.marginLeft = "84px"; });
  await expectBottomCentered();
  await page.setViewportSize({ width: 390, height: 900 });
  await main.evaluate((element) => { element.style.marginLeft = "0"; });
  await expectBottomCentered();
  await expect.poll(async () => {
    const box = await popup.boundingBox();
    return Boolean(box && box.x >= 0 && box.x + box.width <= 390);
  }).toBe(true);
  await page.screenshot({ path: testInfo.outputPath("selection-popup-mobile.png"), fullPage: true });
  await checkbox.uncheck();
  await expect(popup).toHaveCount(0);
  await checkbox.check();
  await popup.getByRole("button", { name: "Bỏ chọn", exact: true }).click();
  await expect(checkbox).not.toBeChecked();
  await expect(popup).toHaveCount(0);
  expect(state.writes).toHaveLength(0);
  expect(state.unexpected).toEqual([]);
});
test("partner publishes its draft without a submit-for-approval action", async ({ page }) => {
  const state = await fixture(page);
  await page.goto("/tests/catalog-pricing-harness.html?page=rules&actor=partner", { waitUntil: "domcontentloaded" });
  await page.getByRole("button", { name: "Xem nháp", exact: true }).click();
  await page.getByRole("checkbox", { name: "Chọn tất cả quy tắc trong trang", exact: true }).check();
  await expect(page.getByRole("button", { name: "Gửi duyệt đã chọn", exact: true })).toHaveCount(0);
  await page.getByRole("cell", { name: "Giá xe máy ban ngày", exact: true }).click();
  await expect(page.getByRole("button", { name: "Xuất bản quy tắc giá", exact: true })).toBeVisible();
  await expect(page.getByRole("button", { name: "Gửi Partner Admin duyệt", exact: true })).toHaveCount(0);
  expect(state.writes).toHaveLength(0);
  expect(state.unexpected).toEqual([]);
});
test("manager submits a draft; partner reviews and publication survives refresh", async ({ page }) => {
  const state = await fixture(page);
  await page.goto("/tests/catalog-pricing-harness.html?page=rules&actor=manager", { waitUntil: "domcontentloaded" });
  await page.getByRole("button", { name: "Xem nháp", exact: true }).click();
  const editRule = page.getByRole("button", { name: "Chỉnh sửa quy tắc Giá xe máy ban ngày", exact: true });
  await editRule.click();
  await page.getByRole("spinbutton", { name: "Ưu tiên", exact: true }).fill("2");
  await page.getByRole("button", { name: "Lưu thay đổi", exact: true }).click();
  await expect.poll(() => state.rules[0].priority).toBe(2);
  await editRule.click();
  await expect(page.getByRole("button", { name: "Xuất bản quy tắc giá", exact: true })).toHaveCount(0);
  const ruleRow = page.getByRole("row").filter({ has: page.getByRole("cell", { name: "Giá xe máy ban ngày", exact: true }) });
  await expect(ruleRow.getByRole("cell", { name: "Chỉ xem", exact: true })).toHaveCount(0);
  await expect(ruleRow.getByRole("cell", { name: "Nháp", exact: true })).toBeVisible();
  await page.getByRole("button", { name: "Gửi Partner Admin duyệt", exact: true }).click();
  await page.getByRole("dialog", { name: "Gửi quy tắc giá để phê duyệt" }).getByRole("button", { name: "Xác nhận", exact: true }).click();
  await expect.poll(() => state.approvals[0]?.status).toBe("PENDING");
  await expect(ruleRow.getByRole("cell", { name: "Chờ duyệt", exact: true })).toBeVisible();
  await expect(ruleRow.getByRole("cell", { name: "Chỉ xem", exact: true })).toHaveCount(0);
  await expect(ruleRow.getByRole("button", { name: "Duyệt và xuất bản quy tắc Giá xe máy ban ngày", exact: true })).toHaveCount(0);
  await expect(editRule).toBeVisible();
  await expect(ruleRow.getByRole("cell", { name: "Nháp", exact: true })).toHaveCount(0);
  expect(state.rules[0].isActive).toBe(false);
  await page.goto("/tests/catalog-pricing-harness.html?page=rules&actor=partner", { waitUntil: "domcontentloaded" });
  await page.getByRole("button", { name: "Chờ duyệt (1)", exact: true }).click();
  await expect(ruleRow.getByRole("cell", { name: "Chờ duyệt", exact: true })).toBeVisible();
  await expect(ruleRow.getByRole("cell", { name: "Chỉ xem", exact: true })).toHaveCount(0);
  await expect(editRule).toBeVisible();
  await ruleRow.getByRole("button", { name: "Duyệt và xuất bản quy tắc Giá xe máy ban ngày", exact: true }).click();
  await page.getByRole("dialog", { name: "Duyệt và xuất bản quy tắc giá" }).getByRole("button", { name: "Xác nhận", exact: true }).click();
  await expect.poll(() => state.rules[0].isActive).toBe(true);
  await page.reload();
  await expect(page.getByRole("cell", { name: "Giá xe máy ban ngày", exact: true })).toBeVisible();
  await expect(page.getByRole("button", { name: "Chờ duyệt (0)", exact: true })).toBeVisible();
  await expect(ruleRow.getByRole("cell", { name: "Chờ duyệt", exact: true })).toHaveCount(0);
  await expect(ruleRow.getByRole("button", { name: "Duyệt và xuất bản quy tắc Giá xe máy ban ngày", exact: true })).toHaveCount(0);
  expect(state.unexpected).toEqual([]);
});

for (const actor of ["manager", "partner"]) {
  test(`active price rules have read-only detail and no edit actions for ${actor}`, async ({ page }) => {
    const state = await fixture(page);
    Object.assign(state.rules[0], { isActive: true, lifecycleStatus: "ACTIVE" });
    await page.goto(`/tests/catalog-pricing-harness.html?page=rules&actor=${actor}`, { waitUntil: "domcontentloaded" });
    const row = page.getByRole("row").filter({ has: page.getByRole("cell", { name: "Giá xe máy ban ngày", exact: true }) });
    await expect(row).toBeVisible();
    await expect(row.getByRole("button", { name: "Chỉnh sửa quy tắc Giá xe máy ban ngày", exact: true })).toHaveCount(0);
    await page.getByRole("checkbox", { name: "Chọn tất cả quy tắc trong trang", exact: true }).check();
    await expect(page.getByRole("button", { name: "Sửa đã chọn", exact: true })).toHaveCount(0);
    await page.getByRole("cell", { name: "Giá xe máy ban ngày", exact: true }).click();
    await expect(page.getByRole("textbox", { name: "Tên quy tắc", exact: true })).toBeDisabled();
    await expect(page.getByRole("spinbutton", { name: "Ưu tiên", exact: true })).toBeDisabled();
    await expect(page.getByRole("button", { name: "Lưu thay đổi", exact: true })).toHaveCount(0);
    await expect(page.getByText("Đang áp dụng · Chỉ xem", { exact: true })).toBeVisible();
    expect(state.writes).toEqual([]);
    expect(state.unexpected).toEqual([]);
  });
}

test("published price plans expose read-only fields and no bulk edit action", async ({ page }) => {
  const state = await fixture(page);
  await page.goto("/tests/catalog-pricing-harness.html?page=plans&actor=partner", { waitUntil: "domcontentloaded" });
  await page.getByRole("checkbox", { name: "Chọn tất cả kế hoạch trong trang", exact: true }).check();
  await expect(page.getByRole("button", { name: "Sửa đã chọn", exact: true })).toHaveCount(0);
  await page.getByRole("cell", { name: "Kế hoạch hiện hành", exact: true }).click();
  await expect(page.getByRole("textbox", { name: "Tên kế hoạch", exact: true })).toBeDisabled();
  await expect(page.getByRole("button", { name: "Lưu thay đổi", exact: true })).toHaveCount(0);
  await expect(page.getByText("Đang áp dụng · Chỉ xem", { exact: true })).toBeVisible();
  expect(state.writes).toEqual([]);
  expect(state.unexpected).toEqual([]);
});

test("plan bulk editing rejects mixed lifecycles and allows only the draft selection", async ({ page }) => {
  const state = await fixture(page);
  state.extraPlans.push({ ...state.plan, pricePlanId: "plan-2", code: "DRAFT_PLAN", name: "Kế hoạch nháp", isActive: false, lifecycleStatus: "DRAFT" });
  await page.goto("/tests/catalog-pricing-harness.html?page=plans&actor=partner", { waitUntil: "domcontentloaded" });
  await expect(page.getByRole("cell", { name: "Kế hoạch hiện hành", exact: true })).toBeVisible();
  await page.getByRole("button", { name: "Trạng thái", exact: true }).click();
  await page.locator(".vm-select-menu-panel").getByRole("button", { name: "Tất cả", exact: true }).click();
  await expect(page.getByRole("cell", { name: "Kế hoạch nháp", exact: true })).toBeVisible();
  await page.getByRole("checkbox", { name: "Chọn tất cả kế hoạch trong trang", exact: true }).check();
  await expect(page.getByRole("button", { name: "Sửa đã chọn", exact: true })).toHaveCount(0);
  await page.getByRole("checkbox", { name: "Chọn VISITOR", exact: true }).uncheck();
  await page.getByRole("button", { name: "Sửa đã chọn", exact: true }).click();
  await expect(page.getByRole("dialog", { name: "Sửa hàng loạt 1 kế hoạch giá", exact: true })).toBeVisible();
  expect(state.writes).toEqual([]);
  expect(state.unexpected).toEqual([]);
});

for (const kind of ["tickets", "vehicles"] as const) {
  test(`${kind}: published master cannot be edited individually or in mixed selections`, async ({ page }) => {
    const state = await fixture(page);
    if (kind === "tickets") state.tickets.push({ ...state.tickets[0], ticketTypeId: "ticket-2", code: "MONTHLY", name: "Vé tháng nháp", status: "DRAFT", durationDays: 30 });
    else Object.assign(state.vehicles[0], { isActive: true, lifecycleStatus: "ACTIVE" });
    await page.goto(`/tests/catalog-pricing-harness.html?page=${kind}&actor=partner`, { waitUntil: "domcontentloaded" });
    if (kind === "tickets") await page.getByRole("button", { name: /^Tất cả/ }).first().click();
    else {
      await page.getByRole("button", { name: "Trạng thái", exact: true }).click();
      await page.locator(".vm-select-menu-panel").getByRole("button", { name: "Tất cả", exact: true }).click();
    }
    if (kind === "tickets") await page.getByRole("cell", { name: "Vé ngày", exact: true }).click();
    else await page.getByRole("group", { name: "Xe máy", exact: true }).getByRole("button", { name: "Xe máy", exact: true }).click();
    await expect(page.getByRole("button", { name: /Cập nhật$/ })).toHaveCount(0);
    await page.getByRole("checkbox", { name: kind === "tickets" ? "Chọn tất cả loại vé trong trang" : "Chọn tất cả loại phương tiện trong trang", exact: true }).check();
    await expect(page.getByRole("button", { name: "Sửa đã chọn", exact: true })).toHaveCount(0);
    await page.getByRole("checkbox", { name: kind === "tickets" ? "Chọn Vé ngày" : "Chọn Xe máy", exact: true }).uncheck();
    await page.getByRole("button", { name: "Sửa đã chọn", exact: true }).click();
    await expect(page.getByRole("dialog", { name: kind === "tickets" ? "Sửa hàng loạt 1 loại vé" : "Sửa hàng loạt 1 loại phương tiện", exact: true })).toBeVisible();
    expect(state.writes).toEqual([]);
    expect(state.unexpected).toEqual([]);
  });
}

test("active vouchers keep status controls but only draft vouchers expose edit", async ({ page }) => {
  const state = await fixture(page);
  await page.goto("/tests/catalog-pricing-harness.html?page=vouchers&actor=partner", { waitUntil: "domcontentloaded" });
  const active = page.getByRole("row").filter({ hasText: "PROMO_ACTIVE" });
  const draft = page.getByRole("row").filter({ hasText: "PROMO_DRAFT" });
  await expect(active).toBeVisible();
  await expect(active.getByRole("button", { name: "Sửa", exact: true })).toHaveCount(0);
  await expect(active.getByRole("button", { name: "Tạm dừng", exact: true })).toBeVisible();
  await draft.getByRole("button", { name: "Sửa", exact: true }).click();
  await expect(page.getByRole("dialog", { name: "Cập nhật voucher", exact: true })).toBeVisible();
  expect(state.writes).toEqual([]);
  expect(state.unexpected).toEqual([]);
});

test("fee list exposes edit only for drafts with the update permission", async ({ page }) => {
  const state = await fixture(page);
  await page.goto("/tests/catalog-pricing-harness.html?page=fees&actor=partner", { waitUntil: "domcontentloaded" });
  await expect(page.getByRole("cell", { name: "FEE_ACTIVE", exact: true })).toBeVisible();
  await expect(page.getByRole("button", { name: "Sửa phí FEE_ACTIVE", exact: true })).toHaveCount(0);
  await expect(page.getByRole("button", { name: "Sửa phí FEE_DRAFT", exact: true })).toBeVisible();
  expect(state.writes).toEqual([]);
  expect(state.unexpected).toEqual([]);
});

test("mixed selection cannot edit active rules and becomes editable when the active rule is removed", async ({ page }) => {
  const state = await fixture(page);
  state.rules.push({ ...state.rules[0], priceRuleId: "rule-2", ruleName: "Giá xe máy chờ duyệt" });
  Object.assign(state.rules[0], { isActive: true, lifecycleStatus: "ACTIVE" });
  state.approvals = [{ approvalRequestId: "approval-2", priceRuleId: "rule-2", status: "PENDING", note: null }];
  await page.goto("/tests/catalog-pricing-harness.html?page=rules&actor=partner", { waitUntil: "domcontentloaded" });
  await expect(page.getByRole("cell", { name: "Giá xe máy ban ngày", exact: true })).toBeVisible();
  await page.getByRole("button", { name: "Trạng thái", exact: true }).click();
  await page.locator(".vm-select-menu-panel").getByRole("button", { name: "Tất cả", exact: true }).click();
  await expect(page.getByRole("cell", { name: "Giá xe máy chờ duyệt", exact: true })).toBeVisible();
  await page.getByRole("checkbox", { name: "Chọn tất cả quy tắc trong trang", exact: true }).check();
  await expect(page.getByRole("button", { name: "Sửa đã chọn", exact: true })).toHaveCount(0);
  await page.getByRole("checkbox", { name: "Chọn Giá xe máy ban ngày", exact: true }).uncheck();
  await page.getByRole("button", { name: "Sửa đã chọn", exact: true }).click();
  await expect(page.getByRole("dialog", { name: "Sửa hàng loạt 1 quy tắc giá", exact: true })).toBeVisible();
  expect(state.writes).toEqual([]);
  expect(state.unexpected).toEqual([]);
});

test("manager edits a pending rule and the refreshed version can be approved", async ({ page }) => {
  const state = await fixture(page);
  state.approvals = [{ approvalRequestId: "approval-1", priceRuleId: "rule-1", status: "PENDING", note: null }];
  await page.goto("/tests/catalog-pricing-harness.html?page=rules&actor=manager", { waitUntil: "domcontentloaded" });
  await page.getByRole("button", { name: "Xem nháp", exact: true }).click();
  await page.getByRole("button", { name: "Chỉnh sửa quy tắc Giá xe máy ban ngày", exact: true }).click();
  await expect(page.getByText(/Mỗi lần lưu sẽ thay thế bản chờ duyệt/)).toBeVisible();
  await expect(page.getByRole("button", { name: "Gửi Partner Admin duyệt", exact: true })).toHaveCount(0);
  await page.getByRole("spinbutton", { name: "Ưu tiên", exact: true }).fill("8");
  await page.getByRole("button", { name: "Lưu thay đổi", exact: true }).click();
  await expect.poll(() => state.approvals[0].approvalRequestId).not.toBe("approval-1");
  await expect(page.getByRole("cell", { name: "Chờ duyệt", exact: true })).toBeVisible();
  expect(state.rules[0].priority).toBe(8);
  expect(state.rules[0].isActive).toBe(false);
  expect(state.reads.slice(0, 2).map((path) => path.split("/").at(-1))).toEqual(["approvals", "price-rules"]);
  await page.goto("/tests/catalog-pricing-harness.html?page=rules&actor=partner", { waitUntil: "domcontentloaded" });
  await page.getByRole("button", { name: "Chờ duyệt (1)", exact: true }).click();
  await page.getByRole("button", { name: "Duyệt và xuất bản quy tắc Giá xe máy ban ngày", exact: true }).click();
  await page.getByRole("dialog", { name: "Duyệt và xuất bản quy tắc giá" }).getByRole("button", { name: "Xác nhận", exact: true }).click();
  await expect.poll(() => state.rules[0].isActive).toBe(true);
  expect(state.writes.at(-1)?.body.approvalRequestId).toBe(state.approvals[0].approvalRequestId);
  expect(state.unexpected).toEqual([]);
});

for (const decision of ["approve", "reject"] as const) {
  test(`stale ${decision} fails after a pending edit and requires reviewing refreshed content`, async ({ page }) => {
    const state = await fixture(page);
    state.approvals = [{ approvalRequestId: "approval-1", priceRuleId: "rule-1", status: "PENDING", note: null }];
    await page.goto("/tests/catalog-pricing-harness.html?page=rules&actor=partner", { waitUntil: "domcontentloaded" });
    await page.getByRole("button", { name: "Chờ duyệt (1)", exact: true }).click();
    if (decision === "approve") await page.getByRole("button", { name: "Duyệt và xuất bản quy tắc Giá xe máy ban ngày", exact: true }).click();
    else {
      await page.getByRole("cell", { name: "Giá xe máy ban ngày", exact: true }).click();
      await page.getByRole("button", { name: "Từ chối", exact: true }).click();
      await page.getByRole("textbox", { name: "Lý do phê duyệt", exact: true }).fill("Cần thay đổi giá");
    }
    state.rules[0].basePrice = 7000;
    state.approvals[0] = { ...state.approvals[0], approvalRequestId: "approval-newest" };
    const dialog = page.getByRole("dialog", { name: decision === "approve" ? "Duyệt và xuất bản quy tắc giá" : "Từ chối quy tắc giá" });
    await dialog.getByRole("button", { name: "Xác nhận", exact: true }).click();
    await expect(page.getByRole("status").filter({ hasText: "Bản chờ duyệt đã thay đổi" })).toBeVisible();
    await expect(dialog).toBeHidden();
    await expect(page.getByRole("row").filter({ hasText: "Giá xe máy ban ngày" })).toContainText("7.000");
    expect(state.rules[0].isActive).toBe(false);
    expect(state.approvals[0].status).toBe("PENDING");
    expect(state.writes.at(-1)?.body.approvalRequestId).toBe("approval-1");
    await page.getByRole("button", { name: "Duyệt và xuất bản quy tắc Giá xe máy ban ngày", exact: true }).click();
    await page.getByRole("dialog", { name: "Duyệt và xuất bản quy tắc giá" }).getByRole("button", { name: "Xác nhận", exact: true }).click();
    await expect.poll(() => state.rules[0].isActive).toBe(true);
    expect(state.writes.at(-1)?.body.approvalRequestId).toBe("approval-newest");
    expect(state.unexpected).toEqual([]);
  });
}

test("rejection requires a reason and lets the manager correct and resubmit", async ({ page }) => {
  const state = await fixture(page);
  state.approvals = [{ approvalRequestId: "approval-1", priceRuleId: "rule-1", status: "PENDING", note: null }];
  await page.goto("/tests/catalog-pricing-harness.html?page=rules&actor=partner", { waitUntil: "domcontentloaded" });
  await page.getByRole("button", { name: "Chờ duyệt (1)", exact: true }).click();
  await page.getByRole("cell", { name: "Giá xe máy ban ngày", exact: true }).click();
  await expect(page.getByRole("button", { name: "Lưu thay đổi", exact: true })).toBeVisible();
  await page.getByRole("button", { name: "Từ chối", exact: true }).click();
  const modal = page.getByRole("dialog", { name: "Từ chối quy tắc giá" });
  await expect(modal.getByRole("button", { name: "Xác nhận", exact: true })).toBeDisabled();
  await modal.getByRole("textbox", { name: "Lý do phê duyệt" }).fill("Điều chỉnh mức giá");
  await modal.getByRole("button", { name: "Xác nhận", exact: true }).click();
  await expect.poll(() => state.approvals[0].status).toBe("REJECTED");
  await page.goto("/tests/catalog-pricing-harness.html?page=rules&actor=manager", { waitUntil: "domcontentloaded" });
  await page.getByRole("button", { name: "Xem nháp", exact: true }).click();
  await page.getByRole("cell", { name: "Giá xe máy ban ngày", exact: true }).click();
  await expect(page.getByText(/Đã từ chối: Điều chỉnh mức giá/)).toBeVisible();
  const rejectedRuleRow = page.getByRole("row").filter({ has: page.getByRole("cell", { name: "Giá xe máy ban ngày", exact: true }) });
  await expect(rejectedRuleRow.getByRole("cell", { name: "Chờ duyệt", exact: true })).toHaveCount(0);
  await expect(rejectedRuleRow.getByRole("cell", { name: "Chỉ xem", exact: true })).toHaveCount(0);
  await expect(rejectedRuleRow.getByRole("button", { name: "Chỉnh sửa quy tắc Giá xe máy ban ngày", exact: true })).toBeVisible();
  await expect(rejectedRuleRow.getByRole("cell", { name: "Nháp", exact: true })).toBeVisible();
  await expect(page.getByRole("button", { name: "Lưu thay đổi", exact: true })).toBeVisible();
  await expect(page.getByRole("button", { name: "Gửi Partner Admin duyệt", exact: true })).toBeVisible();
  expect(state.unexpected).toEqual([]);
});

test("draft plans block creating rules and a read-only manager has no dimmed guide action", async ({ page }) => {
  const state = await fixture(page, { draftPlan: true });
  await page.goto("/tests/catalog-pricing-harness.html?page=rules&actor=manager", { waitUntil: "domcontentloaded" });
  await expect(page.getByText("Partner Admin cần xuất bản kế hoạch giá đang hiệu lực trước khi manager lập quy tắc giá.")).toBeVisible();
  await expect(page.getByRole("button", { name: "Tạo quy tắc", exact: true })).toHaveCount(0);
  await expect(page.getByRole("button", { name: "Khởi tạo bảng giá nháp từ mẫu", exact: true })).toBeDisabled();
  await page.goto("/tests/catalog-pricing-harness.html?page=plans&actor=manager", { waitUntil: "domcontentloaded" });
  await expect(page.getByRole("button", { name: /Mở lại hướng dẫn/ })).toHaveCount(0);
  expect(state.writes).toHaveLength(0);
});

test("overview cannot show complete readiness without pricing and activates after it is ready", async ({ page }) => {
  const state = await fixture(page, { missingPricing: true });
  await page.goto("/tests/catalog-pricing-harness.html?page=overview&lotId=lot-1", { waitUntil: "domcontentloaded" });
  await expect(page.getByText("Mức độ hoàn thiện cấu hình", { exact: true })).toBeVisible({ timeout: 30_000 });
  await expect(page.getByText("Bật dịch vụ tại bãi và xuất bản đầy đủ giá đang hiệu lực", { exact: true })).toBeVisible();
  await expect(page.getByText("100%", { exact: true })).toHaveCount(0);
  state.pricingReady = true;
  await page.reload({ waitUntil: "domcontentloaded" });
  await expect(page.getByText("100%", { exact: true })).toBeVisible();
  await page.getByRole("button", { name: "Kích hoạt bãi", exact: true }).click();
  await page.getByRole("dialog").getByRole("button", { name: "Kích hoạt", exact: true }).click();
  await expect.poll(() => state.lot.status).toBe("ACTIVE");
  await page.reload({ waitUntil: "domcontentloaded" });
  await expect(page.getByText("Đang hoạt động", { exact: true }).first()).toBeVisible();
  expect(state.unexpected).toEqual([]);
});

for (const kind of ["vehicle", "ticket"]) {
  test(`overview checks enabled ${kind} types independently of pricing`, async ({ page }, testInfo) => {
    const state = await fixture(page);
    if (kind === "vehicle") state.vehicleTypesReady = false; else state.ticketTypesReady = false;
    await page.goto("/tests/catalog-pricing-harness.html?page=overview&lotId=lot-1", { waitUntil: "domcontentloaded" });
    await expect(page.getByText("Mức độ hoàn thiện cấu hình", { exact: true })).toBeVisible({ timeout: 30_000 });
    const label = kind === "vehicle" ? "Loại phương tiện" : "Loại vé";
    const row = page.getByRole("link").filter({ has: page.getByText(label, { exact: true }) });
    await expect(row).toContainText("Cần công bố/áp dụng tại bãi");
    await expect(row).toHaveAttribute("href", `/admin/${kind === "vehicle" ? "vehicle" : "ticket"}?parkingLotId=lot-1`);
    await expect(page.getByText("100%", { exact: true })).toHaveCount(0);
    await expect(page.getByRole("button", { name: "Kích hoạt bãi", exact: true })).toHaveCount(0);
    await page.screenshot({ path: testInfo.outputPath(`readiness-${kind}.png`), fullPage: true, animations: "disabled" });
    state.vehicleTypesReady = true; state.ticketTypesReady = true;
    await page.reload();
    await expect(page.getByText("100%", { exact: true })).toBeVisible();
    expect(state.unexpected).toEqual([]);
  });
}
test("a customer without a profile stays on the client surface without business grants", async ({ page }) => {
  const state = await fixture(page);
  await page.goto("/tests/catalog-pricing-harness.html?page=customer&actor=customer", { waitUntil: "domcontentloaded" });
  await expect(page.getByTestId("landing")).toHaveText("/");
  await expect(page.getByTestId("profile")).toHaveText("/customer/profile");
  await expect(page.getByTestId("business-grants")).toHaveText("0");
  expect(state.unexpected).toEqual([]);
});

for (const pending of [false, true]) test(`bulk rule edits preserve other fields for selected ${pending ? "pending" : "draft"} rules`, async ({ page }) => {
  const state = await fixture(page);
  state.rules.push({ ...state.rules[0], priceRuleId: "rule-2", ruleName: "Giá xe máy bổ sung", priority: 9 });
  if (pending) state.approvals = state.rules.map((rule, index) => ({ approvalRequestId: `old-approval-${index}`, priceRuleId: rule.priceRuleId, status: "PENDING", note: null }));
  await page.goto("/tests/catalog-pricing-harness.html?page=rules&actor=manager", { waitUntil: "domcontentloaded" });
  await page.getByRole("button", { name: "Xem nháp", exact: true }).click();
  await page.getByRole("checkbox", { name: "Chọn tất cả quy tắc trong trang" }).check();
  await page.getByRole("button", { name: "Sửa đã chọn", exact: true }).click();
  const dialog = page.getByRole("dialog", { name: "Sửa hàng loạt 2 quy tắc giá" });
  await expect(dialog.getByRole("spinbutton", { name: "Giá cơ bản mới (VNĐ)" })).toBeVisible();
  await dialog.getByRole("button", { name: "Trường sẽ thay đổi", exact: true }).click();
  await page.getByRole("button", { name: "Ưu tiên", exact: true }).click();
  await dialog.getByRole("spinbutton", { name: "Ưu tiên mới" }).fill("7");
  await expect(dialog.getByText("Sẽ cập nhật trường “Ưu tiên” cho cả 2 quy tắc giá đã chọn.", { exact: true })).toBeVisible();
  await dialog.getByRole("button", { name: "Cập nhật ưu tiên", exact: true }).click();
  await expect(page.getByRole("status").filter({ hasText: "Đã xử lý thành công 2 mục đã chọn." })).toBeVisible();
  expect(state.rules.map((rule) => rule.priority)).toEqual([7, 7]);
  expect(state.rules.map((rule) => rule.basePrice)).toEqual([5000, 5000]);
  expect(state.writes.filter((request) => request.method === "PUT").map((request) => request.body.vehicleTypeId)).toEqual(["vehicle-1", "vehicle-1"]);
  if (pending) {
    expect(state.approvals.every((approval) => approval.status === "PENDING" && approval.approvalRequestId.startsWith("approval-edited-"))).toBe(true);
    await expect(page.getByRole("cell", { name: "Chờ duyệt", exact: true })).toHaveCount(2);
  }
  expect(state.unexpected).toEqual([]);
});

test("bulk approval rejects a stale version without publishing updated content", async ({ page }) => {
  const state = await fixture(page);
  state.approvals = [{ approvalRequestId: "approval-1", priceRuleId: "rule-1", status: "PENDING", note: null }];
  await page.goto("/tests/catalog-pricing-harness.html?page=rules&actor=partner", { waitUntil: "domcontentloaded" });
  await page.getByRole("button", { name: "Chờ duyệt (1)", exact: true }).click();
  await page.getByRole("checkbox", { name: "Chọn tất cả quy tắc trong trang", exact: true }).check();
  state.rules[0].basePrice = 7000;
  state.approvals[0] = { ...state.approvals[0], approvalRequestId: "approval-newest" };
  await page.getByRole("button", { name: "Duyệt và xuất bản đã chọn", exact: true }).click();
  await page.getByRole("dialog", { name: "Duyệt và xuất bản quy tắc giá đã chọn", exact: true }).getByRole("button", { name: "Xác nhận", exact: true }).click();
  await expect(page.getByRole("status").filter({ hasText: "Không thể hoàn tất thao tác với 1 mục đã chọn." })).toBeVisible();
  expect(state.rules[0].isActive).toBe(false);
  expect(state.approvals[0].status).toBe("PENDING");
  expect(state.writes.at(-1)?.body.approvalRequestId).toBe("approval-1");
  expect(state.unexpected).toEqual([]);
});

for (const scenario of [
  { page: "plans", itemLabel: "kế hoạch giá", count: 2, selectAll: "Chọn tất cả kế hoạch trong trang" },
  { page: "tickets", itemLabel: "loại vé", count: 1, selectAll: "Chọn tất cả loại vé trong trang" },
  { page: "vehicles", itemLabel: "loại phương tiện", count: 2, selectAll: "Chọn tất cả loại phương tiện trong trang" },
]) {
  test(`bulk edit identifies the entity and changing field without listing records for ${scenario.page}`, async ({ page }, testInfo) => {
    const state = await fixture(page, { draftPlan: scenario.page === "plans" });
    if (scenario.page === "tickets") state.tickets[0].status = "DRAFT";
    if (scenario.page === "plans") state.extraPlans.push({ ...plan, pricePlanId: "plan-2", code: "CUSTOMER", name: "Kế hoạch khách đăng ký", isActive: false, lifecycleStatus: "DRAFT" });
    await page.setViewportSize({ width: 1280, height: 900 });
    await page.goto(`/tests/catalog-pricing-harness.html?page=${scenario.page}`, { waitUntil: "domcontentloaded" });
    if (scenario.page !== "tickets") await page.getByRole("button", { name: "Xem nháp", exact: true }).click();
    else await page.getByRole("button", { name: /^Nháp/ }).click();
    await page.getByRole("checkbox", { name: scenario.selectAll, exact: true }).check();
    await page.getByRole("button", { name: "Sửa đã chọn", exact: true }).click();
    const dialog = page.getByRole("dialog", { name: `Sửa hàng loạt ${scenario.count} ${scenario.itemLabel}`, exact: true });
    await expect(dialog.getByRole("list")).toHaveCount(0);
    await expect(dialog.getByRole("button", { name: "Xóa mô tả", exact: true })).toBeVisible();
    await expect(dialog.getByText("Ô nhập đang để trống. Giá trị hiện tại của trường này sẽ được xóa.", { exact: true })).toBeVisible();
    await dialog.getByRole("textbox", { name: "Mô tả mới", exact: true }).fill("Mô tả áp dụng chung");
    await expect(dialog.getByText(`Sẽ cập nhật trường “Mô tả” cho cả ${scenario.count} ${scenario.itemLabel} đã chọn.`, { exact: true })).toBeVisible();
    await expect(dialog.getByRole("button", { name: "Cập nhật mô tả", exact: true })).toBeVisible();
    if (scenario.page === "plans") {
      await dialog.getByRole("button", { name: "Trường sẽ thay đổi", exact: true }).click();
      await dialog.getByRole("button", { name: "Ngày kết thúc hiệu lực", exact: true }).click();
      await expect(dialog.getByRole("button", { name: "Xóa ngày kết thúc hiệu lực", exact: true })).toBeVisible();
      await dialog.getByLabel("Ngày kết thúc hiệu lực mới", { exact: true }).fill("2027-12-31");
      await expect(dialog.getByRole("button", { name: "Cập nhật ngày kết thúc hiệu lực", exact: true })).toBeVisible();
    } else {
      await expect(dialog.getByRole("button", { name: "Trường sẽ thay đổi", exact: true })).toBeDisabled();
    }
    await page.screenshot({ path: testInfo.outputPath(`bulk-edit-${scenario.page}-desktop.png`), fullPage: true, animations: "disabled" });
    await page.setViewportSize({ width: 390, height: 844 });
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(true);
    await expect(dialog.getByRole("button", { name: /^Cập nhật / })).toBeVisible();
    await page.screenshot({ path: testInfo.outputPath(`bulk-edit-${scenario.page}-mobile.png`), fullPage: true, animations: "disabled" });
    await dialog.getByRole("button", { name: "Hủy", exact: true }).click();
    await expect(dialog).toHaveCount(0);
    expect(state.writes).toHaveLength(0);
    expect(state.unexpected).toEqual([]);
  });
}
for (const width of [390, 1280]) {
  test(`catalog controls fit at ${width}px and the active status stays on one line`, async ({ page }, testInfo) => {
    const state = await fixture(page);
    state.vehicles.forEach((vehicle) => Object.assign(vehicle, { lifecycleStatus: "ACTIVE", isActive: true }));
    state.enabledVehicles = ["vehicle-1", "vehicle-2"];
    await page.setViewportSize({ width, height: 900 });
    await page.goto("/tests/catalog-pricing-harness.html?page=vehicles", { waitUntil: "domcontentloaded" });
    await expect(page.getByRole("heading", { name: "Loại phương tiện", exact: true })).toBeVisible();
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(true);
    const label = page.getByRole("button", { name: "Trạng thái", exact: true }).getByText("Đang hoạt động", { exact: true });
    expect(await label.evaluate((element) => {
      const range = document.createRange(); range.selectNodeContents(element);
      return new Set([...range.getClientRects()].map((rect) => Math.round(rect.top))).size;
    })).toBe(1);
    await page.screenshot({ path: testInfo.outputPath(`catalog-${width}.png`), fullPage: true });
    expect(state.unexpected).toEqual([]);
  });
}


for (const scenario of [
  { page: "plans", kind: "PRICE_PLAN", sourceId: "plan-1" },
  { page: "rules", kind: "PRICE_RULE", sourceId: "rule-1" },
  { page: "tickets", kind: "TICKET_TYPE", sourceId: "ticket-1" },
  { page: "vehicles", kind: "VEHICLE_TYPE", sourceId: "vehicle-1" },
  { page: "vouchers", kind: "VOUCHER", sourceId: "voucher-0" },
]) test(`${scenario.page}: active source creates a separate prefilled revision`, async ({ page }) => {
  const state = await fixture(page);
  Object.assign(state.rules[0], { isActive: true, lifecycleStatus: "ACTIVE" });
  Object.assign(state.vehicles[0], { isActive: true, lifecycleStatus: "ACTIVE" });
  if (scenario.page === "vehicles") state.enabledVehicles.push("vehicle-1");
  await page.goto(`/tests/catalog-pricing-harness.html?page=${scenario.page}&actor=partner`);
  if (scenario.page === "plans" || scenario.page === "rules") {
    const table = page.getByRole("table").first();
    await expect(table.getByRole("button", { name: "Tạo bản nháp", exact: true })).toHaveCount(0);
    await table.getByText(scenario.page === "plans" ? "Kế hoạch hiện hành" : "Giá xe máy ban ngày", { exact: true }).click();
    await page.getByRole("dialog").getByRole("button", { name: "Tạo bản nháp", exact: true }).click();
  } else {
    if (scenario.page === "vouchers") await page.getByRole("button", { name: "PROMO_ACTIVE", exact: true }).click();
    await page.getByRole("button", { name: "Tạo bản nháp", exact: true }).first().click();
  }
  await expect(page.getByRole("dialog", { name: /Bản nháp thay thế/ })).toBeVisible();
  expect(new URL(page.url()).searchParams.get("page")).toBe(scenario.page);
  expect(new URL(page.url()).searchParams.get("revisionId")).toBe("revision-1");
  expect(state.writes).toHaveLength(1);
  expect(state.writes[0].path.slice(state.writes[0].path.indexOf("/api/"))).toBe(`/api/catalog/revisions/${scenario.kind}`);
  expect(state.writes[0].body.sourceId).toBe(scenario.sourceId);
  expect(state.plan.isActive).toBe(true);
  expect(state.rules[0].isActive).toBe(true);
  expect(state.unexpected).toEqual([]);
});


test("assigned setup operator activates ready lot directly without a Partner request", async ({ page }) => {
  const state = await fixture(page);
  Object.assign(state.lot, { activationRequestedAt: "2026-12-01T00:00:00Z", activationRequestedBy: "old-sender" });
  await page.goto("/tests/catalog-pricing-harness.html?page=overview&lotId=lot-1&actor=manager");
  await expect(page.getByText("100%", { exact: true })).toBeVisible();
  await expect(page.getByRole("button", { name: /Yêu cầu kích hoạt|Duyệt & kích hoạt/ })).toHaveCount(0);
  await page.getByRole("button", { name: "Kích hoạt bãi", exact: true }).click();
  const dialog = page.getByRole("dialog");
  await expect(dialog).toContainText("kiểm tra lại toàn bộ điều kiện");
  await expect(dialog).not.toContainText("Partner Admin");
  await dialog.getByRole("button", { name: "Kích hoạt", exact: true }).click();
  await expect.poll(() => state.lot.status).toBe("ACTIVE");
  expect(state.writes).toHaveLength(1);
  expect(state.writes[0].method).toBe("PATCH");
  expect(state.writes[0].path).toMatch(/\/parking-lots\/lot-1\/activate$/);
  expect(state.unexpected).toEqual([]);
});

test("assigned activation stays unavailable without the configuration permission", async ({ page }) => {
  const state = await fixture(page);
  await page.goto("/tests/catalog-pricing-harness.html?page=overview&lotId=lot-1&actor=manager&withoutTopology=1");
  await expect(page.getByText("100%", { exact: true })).toBeVisible();
  await expect(page.getByRole("button", { name: /Kích hoạt bãi|Yêu cầu kích hoạt/ })).toHaveCount(0);
  expect(state.writes).toHaveLength(0);
});

test("assigned activation requires every checklist condition", async ({ page }) => {
  const state = await fixture(page, { missingPricing: true });
  await page.goto("/tests/catalog-pricing-harness.html?page=overview&lotId=lot-1&actor=manager");
  await expect(page.getByText("Mức độ hoàn thiện cấu hình", { exact: true })).toBeVisible();
  await expect(page.getByText("100%", { exact: true })).toHaveCount(0);
  await expect(page.getByRole("button", { name: "Kích hoạt bãi", exact: true })).toHaveCount(0);
  expect(state.writes).toHaveLength(0);
});

test("server rejects assigned activation when readiness changed after preview", async ({ page }) => {
  const state = await fixture(page);
  await page.goto("/tests/catalog-pricing-harness.html?page=overview&lotId=lot-1&actor=manager");
  await expect(page.getByText("100%", { exact: true })).toBeVisible();
  await page.getByRole("button", { name: "Kích hoạt bãi", exact: true }).click();
  state.pricingReady = false;
  await page.getByRole("dialog").getByRole("button", { name: "Kích hoạt", exact: true }).click();
  await expect(page.getByText("Cấu hình đã thay đổi. Vui lòng hoàn tất điều kiện kích hoạt.", { exact: true })).toBeVisible();
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await expect(page.getByRole("button", { name: "Kích hoạt bãi", exact: true })).toHaveCount(0);
  expect(state.lot.status).toBe("SETUP");
  expect(state.writes).toHaveLength(1);
  expect(state.unexpected).toEqual([]);
});
