import { expect, test, type Page } from "@playwright/test";

test.setTimeout(45_000);

async function setup(page: Page, own = false) {
  await page.clock.install({ time: new Date("2026-12-21T01:00:00Z") });
  const shift = { shiftId: "shift-1", parkingLotId: "lot-1", shiftDate: own ? "2026-12-21" : "2026-12-22", shiftCode: "CA-SANG", name: "Ca sáng", shiftType: "MORNING", targetStaffCount: 1,
    startTime: own ? "2026-12-21T00:00:00Z" : "2026-12-22T00:00:00Z", endTime: own ? "2026-12-21T07:00:00Z" : "2026-12-22T07:00:00Z", status: own ? "OPEN" : "DRAFT" };
  const employees = [{ employeeId: "employee-a", employeeCode: "NV-A", fullName: "Nhân viên A" }, { employeeId: "employee-b", employeeCode: "NV-B", fullName: "Nhân viên B" }];
  const state = { shift, shifts: [shift], assignments: [] as any[], available: [...employees], writes: [] as { path: string; body: any }[], reads: [] as string[], errors: [] as string[] };
  page.on("pageerror", error => state.errors.push(error.message));
  await page.route("**/*", async route => {
    const req = route.request();
    if (!["fetch", "xhr"].includes(req.resourceType())) return route.continue();
    const path = new URL(req.url()).pathname;
    const method = req.method();
    if (method === "GET") state.reads.push(path);
    const body = req.postData() ? req.postDataJSON() : null;
    if (method !== "GET") state.writes.push({ path, body });
    let data: unknown = [];
    if (path.endsWith("/public/application-time")) data = { timeZone: "Asia/Ho_Chi_Minh" };
    else if (path.endsWith("/available-employees")) data = state.available;
    else if (path.endsWith("/shift-assignments/me")) data = [{ shiftAssignmentId: "own-assignment", shiftId: shift.shiftId, parkingLotId: "lot-1", parkingLotName: "Bãi thử", shiftCode: "CA-SANG", startTime: shift.startTime, endTime: shift.endTime, shiftStatus: shift.status, status: shift.status === "OPEN" ? "ACTIVE" : "SCHEDULED" }];
    else if (path.endsWith("/shift-assignments")) data = state.assignments;
    else if (path.endsWith("/assignments") && method === "POST") {
      const entry = { shiftAssignmentId: `assignment-${body.employeeId}`, shiftId: "shift-1", employeeId: body.employeeId, status: "DRAFT" };
      state.assignments.push(entry); state.available = state.available.filter(item => item.employeeId !== body.employeeId); data = entry;
    } else if (path.includes("/shift-assignments/") && method === "DELETE") {
      const item = state.assignments.find(item => path.endsWith(item.shiftAssignmentId)); item.status = "REMOVED";
      state.available.push(employees.find(employee => employee.employeeId === item.employeeId)!);
    } else if (path.endsWith("/cancel")) { shift.status = "CANCELLED"; state.assignments.forEach(item => { item.status = "REMOVED"; }); data = shift; }
    else if (path.endsWith("/close")) { shift.status = "CLOSED"; data = shift; }
    else if (path.endsWith("/generate-draft-week")) data = [shift];
    else if (path.endsWith("/approve")) { shift.status = "SCHEDULED"; data = shift; }
    else if (path.endsWith("/shifts")) data = state.shifts;
    else if (path.endsWith("/employees")) data = employees.map(item => ({ ...item, status: "ACTIVE", userProfile: { fullName: item.fullName } }));
    else if (path.endsWith("/parking-lots")) data = [{ parkingLotId: "lot-1", organizationId: "org-1", code: "LOT-1", name: "Bãi thử" }];
    else if (path.endsWith("/shift-templates")) data = [];
    await route.fulfill({ json: { success: true, data, message: "Thành công", timestamp: new Date().toISOString() } });
  });
  await page.goto(`/tests/catalog-pricing-harness.html?page=shifts&actor=${own ? "shift-employee" : "shift-manager"}&parkingLotId=lot-1`, { waitUntil: "domcontentloaded" });
  await expect(page.getByRole("heading", { name: own ? "Ca trực của tôi" : "Ca trực & Phân công", exact: true })).toBeVisible();
  return state;
}

test("generate drafts never requests automatic assignment or roster rules", async ({ page }) => {
  const state = await setup(page);
  await page.getByRole("button", { name: /Sinh lịch tuần/ }).click();
  await expect.poll(() => state.writes.length).toBe(1);
  expect(state.writes[0].path).toMatch(/generate-draft-week$/);
  expect(state.reads.some(path => /roster|auto-assign/.test(path))).toBe(false);
  await expect(page.getByRole("button", { name: "Quy tắc phân công", exact: true })).toHaveCount(0);
  expect(state.assignments).toEqual([]);
  expect(state.errors).toEqual([]);
});

test("manual picker removes assigned employees, permits extra staff and restores removed employees", async ({ page }) => {
  const state = await setup(page);
  await page.getByRole("button", { name: /Ca sáng/ }).click();
  const dialog = page.getByRole("dialog");
  await expect(dialog.getByRole("status")).toContainText("Còn thiếu 1 người");
  async function choose(name: string) {
    await dialog.getByRole("button", { name: "Nhân viên khả dụng", exact: true }).click();
    await page.getByRole("button", { name, exact: true }).click();
    await dialog.getByRole("button", { name: "Thêm nhân viên", exact: true }).click();
  }
  await expect.poll(() => state.reads.filter(path => path.endsWith("/available-employees")).length).toBeGreaterThan(0);
  await choose("Nhân viên A");
  await expect(dialog.getByRole("status")).toContainText("1/1");
  await dialog.getByRole("button", { name: "Nhân viên khả dụng", exact: true }).click();
  await expect(page.getByRole("button", { name: "Nhân viên A", exact: true })).toHaveCount(0);
  await page.getByRole("button", { name: "Nhân viên B", exact: true }).click();
  await dialog.getByRole("button", { name: "Thêm nhân viên", exact: true }).click();
  await expect(dialog.getByRole("status")).toContainText("2/1");
  expect(state.writes.slice(0, 2).map(item => item.body)).toEqual([{ employeeId: "employee-a" }, { employeeId: "employee-b" }]);
  await dialog.getByRole("button", { name: "Gỡ Nhân viên A", exact: true }).click();
  await expect(dialog.getByRole("button", { name: "Gỡ Nhân viên A", exact: true })).toHaveCount(0);
  await dialog.getByRole("button", { name: "Nhân viên khả dụng", exact: true }).click();
  await expect(page.getByRole("button", { name: "Nhân viên A", exact: true })).toBeVisible();
  expect(state.errors).toEqual([]);
});

test("short staffed draft requires visible confirmation before approval", async ({ page }) => {
  const state = await setup(page);
  await page.getByRole("button", { name: "Duyệt ca", exact: true }).click();
  const dialog = page.getByRole("dialog");
  await expect(dialog).toContainText("0/1 người");
  expect(state.writes).toHaveLength(0);
  await dialog.getByRole("button", { name: "Xác nhận", exact: true }).click();
  await expect.poll(() => state.writes.length).toBe(1);
  expect(state.writes[0].body).toEqual({ acknowledgeStaffShortage: true });
});

test("assigned employee closes an open shift with closing cash", async ({ page }) => {
  const state = await setup(page, true);
  await page.getByRole("button", { name: "Đóng ca trực", exact: true }).click();
  const dialog = page.getByRole("dialog");
  await dialog.getByRole("spinbutton", { name: "Số tiền ca trực" }).fill("150000");
  await dialog.getByRole("button", { name: "Xác nhận đóng ca", exact: true }).click();
  await expect.poll(() => state.writes.length).toBe(1);
  expect(state.writes[0].path).toMatch(/shifts\/shift-1\/close$/);
  expect(state.writes[0].body.closingCash).toBe(150000);
  await expect(page.getByRole("button", { name: "Đóng ca trực", exact: true })).toHaveCount(0);
  expect(state.errors).toEqual([]);
});

for (const action of ["close", "cancel"] as const) {
  test(`manager ${action}s a shift explicitly with the required form`, async ({ page }) => {
    const state = await setup(page);
    if (action === "close") {
      state.shift.status = "OPEN";
      await page.getByRole("button", { name: /Làm mới/ }).click();
      await expect(page.getByRole("button", { name: /Ca sáng/ })).toContainText("Đang mở");
    }
    await page.getByRole("button", { name: /Ca sáng/ }).click();
    const dialog = page.getByRole("dialog");
    await dialog.getByRole("button", { name: action === "close" ? "Đóng ca trực" : "Hủy ca trực", exact: true }).click();
    if (action === "close") await dialog.getByRole("spinbutton", { name: "Số tiền ca trực" }).fill("200000");
    else await dialog.getByRole("textbox", { name: "Lý do hủy ca" }).fill("Thay lịch cũ bị chồng giờ");
    await dialog.getByRole("button", { name: action === "close" ? "Xác nhận đóng ca" : "Xác nhận hủy ca", exact: true }).click();
    await expect.poll(() => state.writes.length).toBe(1);
    expect(state.writes[0].path).toContain(`/shift-1/${action}`);
    if (action === "close") expect(state.writes[0].body.closingCash).toBe(200000);
    else expect(state.writes[0].body.reason).toBe("Thay lịch cũ bị chồng giờ");
    expect(state.errors).toEqual([]);
  });
}

for (const status of ["CANCELLED", "CLOSED"] as const) {
  test(`${status} shifts remain in history without staffing alerts`, async ({ page }) => {
    const state = await setup(page);
    state.shift.status = "SCHEDULED";
    state.assignments.push({ shiftAssignmentId: "active-assignment", shiftId: state.shift.shiftId, employeeId: "employee-a", status: "SCHEDULED" });
    state.shifts.push({ ...state.shift, shiftId: "finished-shift", shiftCode: "CA-CHIEU", name: "Ca chiều lưu trữ", status });
    await page.getByRole("button", { name: /Làm mới/ }).click();
    await expect(page.getByText("Cần xử lý", { exact: true }).locator("..").locator("strong")).toHaveText("0");
    await expect(page.getByText("Ca thiếu người", { exact: true }).locator("..").locator("strong")).toHaveText("0");
    await expect(page.getByText("Không có ca thiếu nhân sự trong dữ liệu tuần này.", { exact: true })).toBeVisible();
    if (status === "CANCELLED") await expect(page.getByText("100%", { exact: true })).toBeVisible();
    const historyCard = page.getByRole("button", { name: /Ca chiều lưu trữ/ });
    await expect(historyCard).not.toContainText("thiếu");
    await historyCard.click();
    const detail = page.getByRole("dialog");
    await expect(detail.getByRole("status")).toContainText(status === "CANCELLED" ? "không yêu cầu phân công" : "Ca đã đóng");
    await expect(detail.getByRole("status")).not.toContainText("Còn thiếu");
    expect(state.errors).toEqual([]);
  });
}
