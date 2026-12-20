import { expect, test } from "@playwright/test";
import { fixture } from "./catalog-pricing-fixture";

const popupName = "Thao tác trên các mục đã chọn";
const ruleName = "Giá xe máy ban ngày";

for (const pending of [false, true]) {
  test(`bulk price rules: ${pending ? "pending approval" : "draft"} exposes and calls only the matching publication action`, async ({ page }) => {
    const state = await fixture(page);
    if (pending) state.approvals.push({ approvalRequestId: "approval-1", priceRuleId: "rule-1", status: "PENDING", note: null });
    if (!pending) await page.route("**/price-rules/rule-1/activate", async (route) => {
      state.writes.push({ path: new URL(route.request().url()).pathname, method: route.request().method(), body: null });
      Object.assign(state.rules[0], { isActive: true, lifecycleStatus: "ACTIVE" });
      await route.fulfill({ json: { success: true, data: state.rules[0], message: "Đã xuất bản" } });
    });
    await page.goto("/tests/catalog-pricing-harness.html?page=rules&actor=partner&parkingLotId=lot-1");
    await page.getByRole("button", { name: "Xem nháp", exact: true }).click();
    await page.getByRole("checkbox", { name: `Chọn ${ruleName}`, exact: true }).check();
    const popup = page.getByRole("region", { name: popupName });
    await expect(popup.getByRole("button", { name: pending ? "Xuất bản đã chọn" : "Duyệt và xuất bản đã chọn", exact: true })).toHaveCount(0);
    await popup.getByRole("button", { name: pending ? "Duyệt và xuất bản đã chọn" : "Xuất bản đã chọn", exact: true }).click();
    await page.getByRole("dialog").getByRole("button", { name: "Xác nhận", exact: true }).click();
    await expect.poll(() => state.writes.length).toBe(1);
    expect(state.writes[0].method).toBe(pending ? "POST" : "PATCH");
    expect(state.writes[0].path).toMatch(pending ? /rule-1\/approve$/ : /rule-1\/activate$/);
    if (pending) expect(state.writes[0].body.approvalRequestId).toBe("approval-1");
    expect(state.unexpected).toEqual([]);
  });
}

for (const missingApprovalId of [false, true]) {
  test(`bulk price rules: ${missingApprovalId ? "missing approval ID" : "mixed draft and pending"} blocks publication`, async ({ page }) => {
    const state = await fixture(page);
    state.approvals.push({ approvalRequestId: missingApprovalId ? "" : "approval-1", priceRuleId: "rule-1", status: "PENDING", note: null });
    if (!missingApprovalId) state.rules.push({ ...state.rules[0], priceRuleId: "rule-2", ruleName: "Giá ô tô nháp" });
    await page.goto("/tests/catalog-pricing-harness.html?page=rules&actor=partner&parkingLotId=lot-1");
    await page.getByRole("button", { name: "Xem nháp", exact: true }).click();
    await page.getByRole("checkbox", { name: `Chọn ${ruleName}`, exact: true }).check();
    if (!missingApprovalId) await page.getByRole("checkbox", { name: "Chọn Giá ô tô nháp", exact: true }).check();
    const popup = page.getByRole("region", { name: popupName });
    await expect(popup).toBeVisible();
    await expect(popup.getByRole("button", { name: /^(Duyệt và xuất bản|Xuất bản) đã chọn$/ })).toHaveCount(0);
    await expect(page.getByText(/Chọn cùng nhóm trạng thái:/)).toBeVisible();
    expect(state.writes).toEqual([]);
    expect(state.unexpected).toEqual([]);
  });
}
