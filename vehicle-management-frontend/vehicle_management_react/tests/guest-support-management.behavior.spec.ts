import { expect, test, type Page } from "@playwright/test";

const api = "**/vehicle-management/api";
const basePath = "/operations/guest-support-requests";
const accountId = "00000000-0000-0000-0000-0000000000a1";
const requestId = "00000000-0000-0000-0000-000000000101";
const envelope = (data: unknown) => ({ success: true, data, message: "ok" });
const guestRequest = (index = 1) => ({
  requestId: index === 1 ? requestId : `00000000-0000-0000-0000-${String(index + 100).padStart(12, "0")}`,
  referenceCode: `GS-ADMIN-${String(index).padStart(4, "0")}`, categoryId: "category-guest", title: `Yêu cầu hỗ trợ số ${index}`,
  content: "Tôi không thể đăng ký tài khoản.\nVui lòng hướng dẫn giúp tôi.", email: `guest${index}@example.com`, phone: "0912345678",
  status: "OPEN", createdAt: "2026-12-22T02:00:00Z", updatedAt: null as string | null,
});

async function fixture(page: Page, permissions = ["SUPPORT_TICKET_READ_ALL", "SUPPORT_TICKET_PROCESS_ALL"]) {
  const authority = "http://localhost:8081/realms/vehicle-management";
  const encode = (value: object) => Buffer.from(JSON.stringify(value)).toString("base64url");
  const exp = Math.floor(Date.now() / 1000) + 3600;
  const profile = { iss: authority, aud: "vehicle-management-frontend", sub: accountId, exp, iat: exp - 3600, preferred_username: "support-staff" };
  await page.addInitScript(({ authority, profile, token }) => sessionStorage.setItem(`oidc.user:${authority}:vehicle-management-frontend`, JSON.stringify({
    access_token: token, expires_at: profile.exp, profile, scope: "openid profile email roles", token_type: "Bearer",
  })), { authority, profile, token: `${encode({ alg: "none" })}.${encode({ ...profile, account_id: accountId })}.signature` });
  await page.routeWebSocket("**/vehicle-management/**", () => {});
  const state = {
    items: [guestRequest()], queries: [] as URL[], patches: [] as unknown[], calls: [] as string[],
    listFailure: false, detailFailure: false, readFailure: false, readDelayMs: 0, conflict: false, readIds: new Set<string>(),
  };
  await page.route(`${api}/**`, async (route) => {
    const request = route.request();
    const url = new URL(request.url());
    const path = url.pathname.replace("/vehicle-management/api", "");
    let data: unknown = [];
    if (path.startsWith(basePath)) {
      state.calls.push(`${request.method()} ${path}`);
      expect(request.headers().authorization).toBeTruthy();
      if (path === basePath) {
        state.queries.push(url);
        if (state.listFailure) return route.fulfill({ status: 503, json: { success: false, message: "Không thể tải danh sách lúc này." } });
        const keyword = url.searchParams.get("keyword")?.toLowerCase() ?? "";
        const status = url.searchParams.get("status");
        const items = state.items.filter((item) => (!status || item.status === status) && [item.referenceCode, item.title, item.content, item.email, item.phone].some((value) => value.toLowerCase().includes(keyword)));
        const pageNumber = Number(url.searchParams.get("page") ?? "0"), size = Number(url.searchParams.get("size") ?? "20");
        const totalPages = Math.ceil(items.length / size);
        data = { content: items.slice(pageNumber * size, (pageNumber + 1) * size), page: pageNumber, size, totalElements: items.length, totalPages, first: pageNumber === 0, last: pageNumber >= totalPages - 1 };
      } else if (path === `${basePath}/unread-count`) {
        data = { unreadCount: state.items.filter((item) => !state.readIds.has(item.requestId)).length };
      } else {
        const id = path.slice(basePath.length + 1).split("/")[0];
        const item = state.items.find((candidate) => candidate.requestId === id);
        if (!item || state.detailFailure) return route.fulfill({ status: 404, json: { success: false, message: "Không tìm thấy yêu cầu hỗ trợ." } });
        if (request.method() === "PUT" && path.endsWith("/read")) {
          if (state.readFailure) return route.fulfill({ status: 503, json: { success: false, message: "Không thể lưu dấu đã xem." } });
          state.readIds.add(id);
          if (state.readDelayMs) await new Promise((resolve) => setTimeout(resolve, state.readDelayMs));
          return route.fulfill({ json: envelope({ unreadCount: state.items.filter((candidate) => !state.readIds.has(candidate.requestId)).length }) });
        }
        if (request.method() === "PATCH") {
          const payload = request.postDataJSON();
          state.patches.push(payload);
          if (state.conflict) {
            item.status = "RESOLVED";
            return route.fulfill({ status: 409, json: { success: false, message: "Yêu cầu đã được cập nhật. Vui lòng tải lại trước khi đổi trạng thái." } });
          }
          expect(payload.expectedStatus).toBe(item.status);
          expect(["IN_PROGRESS", "RESOLVED"]).toContain(payload.status);
          item.status = payload.status;
          item.updatedAt = "2026-12-22T03:00:00Z";
        }
        data = item;
      }
    } else if (path === "/public/application-time") data = { timeZone: "Asia/Ho_Chi_Minh" };
    else if (path === "/iam/accounts/current-access") data = {
      accountId, accountStatus: "ACTIVE", accessRevision: "guest-support-admin-1", accessState: "ACTIVE", roleCode: "CUSTOM_CSKH", username: "support-staff",
      onboardingRequired: false, permissionCodes: permissions, requiredAction: null, customerContext: false, employeeStatus: "ACTIVE",
    };
    else if (path === "/iam/accounts/onboarding") data = {
      account: { accountId, accountStatus: "ACTIVE", roleCode: "CUSTOM_CSKH", username: "support-staff", emailVerified: true },
      onboardingRequired: false, profile: { fullName: "Nhân viên CSKH", userProfileStatus: "ACTIVE" }, employee: { employeeStatus: "ACTIVE" },
    };
    else if (path.endsWith("/unread/count")) data = { unreadCount: 0, unreadCountByType: {} };
    else if (path.includes("/deletion/") || path.endsWith("/avatar-status")) data = null;
    return route.fulfill({ json: envelope(data) });
  });
  return state;
}

async function openGuestTab(page: Page) {
  await page.goto("/admin/support-tickets", { waitUntil: "domcontentloaded" });
  await page.getByRole("tab", { name: "Yêu cầu khách chưa đăng nhập", exact: true }).click();
  return page.getByRole("tabpanel", { name: "Yêu cầu khách chưa đăng nhập", exact: true });
}

for (const mobile of [false, true]) test(`staff can view contacts and persist guest support states (${mobile ? "mobile" : "desktop"})`, async ({ page }, testInfo) => {
  await page.setViewportSize(mobile ? { width: 390, height: 844 } : { width: 1440, height: 1000 });
  const state = await fixture(page);
  const panel = await openGuestTab(page);
  await panel.getByRole("button", { name: "Xem chi tiết GS-ADMIN-0001", exact: true }).click();
  const dialog = page.getByRole("dialog", { name: "Chi tiết yêu cầu khách chưa đăng nhập", exact: true });
  await expect(dialog.getByText(state.items[0].content, { exact: true })).toBeVisible();
  await expect(dialog.getByRole("link", { name: "guest1@example.com", exact: true })).toHaveAttribute("href", "mailto:guest1@example.com");
  await expect(dialog.getByRole("link", { name: "0912345678", exact: true })).toHaveAttribute("href", "tel:0912345678");
  await expect(dialog.getByRole("button", { name: "Tải lại phiếu", exact: true })).toHaveCount(0);
  await expect(dialog.getByRole("button", { name: "Đã giải quyết", exact: true })).toHaveCount(0);
  await dialog.getByRole("button", { name: "Đang xử lý", exact: true }).click();
  await expect(dialog.getByText("Đang xử lý", { exact: true })).toBeVisible();
  await expect(dialog.getByRole("button", { name: "Đang xử lý", exact: true })).toHaveCount(0);
  await dialog.getByRole("button", { name: "Đã giải quyết", exact: true }).click();
  await expect(dialog.getByText("Đã giải quyết", { exact: true })).toBeVisible();
  await expect(dialog.getByRole("button", { name: "Đã giải quyết", exact: true })).toHaveCount(0);
  await expect(dialog.getByRole("button", { name: "Đang xử lý", exact: true })).toHaveCount(0);
  expect(state.patches).toEqual([{ status: "IN_PROGRESS", expectedStatus: "OPEN" }, { status: "RESOLVED", expectedStatus: "IN_PROGRESS" }]);
  await page.screenshot({ path: testInfo.outputPath(`guest-request-detail-${mobile ? "mobile" : "desktop"}.png`), animations: "disabled" });
  await page.keyboard.press("Escape");
  await page.reload();
  await page.getByRole("tab", { name: "Yêu cầu khách chưa đăng nhập", exact: true }).click();
  await expect((mobile ? panel.getByRole("article") : panel.getByRole("table")).getByText("Đã giải quyết", { exact: true })).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth + 1)).toBe(true);
  await page.screenshot({ path: testInfo.outputPath(`guest-request-list-${mobile ? "mobile" : "desktop"}.png`), animations: "disabled" });
});

test("read-only staff see full contact details without status actions", async ({ page }) => {
  const state = await fixture(page, ["SUPPORT_TICKET_READ_ALL"]);
  const panel = await openGuestTab(page);
  await panel.getByRole("button", { name: "Xem chi tiết GS-ADMIN-0001", exact: true }).click();
  const dialog = page.getByRole("dialog", { name: "Chi tiết yêu cầu khách chưa đăng nhập", exact: true });
  await expect(dialog.getByRole("link", { name: "guest1@example.com", exact: true })).toBeVisible();
  await expect(dialog.getByRole("button", { name: "Đang xử lý", exact: true })).toHaveCount(0);
  await expect(dialog.getByRole("button", { name: "Đã giải quyết", exact: true })).toHaveCount(0);
  await expect(page.getByRole("tab", { name: "Yêu cầu khách chưa đăng nhập", exact: true })).toContainText("0");
  expect(state.patches).toEqual([]);
});

test("stale update shows an error and refresh retrieves the actual saved state", async ({ page }) => {
  const state = await fixture(page);
  const panel = await openGuestTab(page);
  await panel.getByRole("button", { name: "Xem chi tiết GS-ADMIN-0001", exact: true }).click();
  const dialog = page.getByRole("dialog", { name: "Chi tiết yêu cầu khách chưa đăng nhập", exact: true });
  state.conflict = true;
  await dialog.getByRole("button", { name: "Đang xử lý", exact: true }).click();
  await expect(dialog.getByRole("alert")).toContainText("Yêu cầu đã được cập nhật");
  await expect(dialog.getByText("Đã tiếp nhận", { exact: true })).toBeVisible();
  await page.keyboard.press("Escape");
  await panel.getByRole("button", { name: "Xem chi tiết GS-ADMIN-0001", exact: true }).click();
  await expect(dialog.getByText("Đã giải quyết", { exact: true })).toBeVisible();
});

test("server pagination, keyword and status filters stay aligned", async ({ page }) => {
  const state = await fixture(page);
  state.items = Array.from({ length: 25 }, (_, index) => guestRequest(index + 1));
  state.items[24].status = "RESOLVED";
  const panel = await openGuestTab(page);
  const paging = panel.getByRole("navigation", { name: "Phân trang yêu cầu khách chưa đăng nhập", exact: true });
  await paging.getByRole("button").last().click();
  await expect(panel.getByRole("button", { name: "Xem chi tiết GS-ADMIN-0021", exact: true })).toBeVisible();
  await panel.getByRole("textbox", { name: "Tìm yêu cầu khách chưa đăng nhập", exact: true }).fill("guest25@example.com");
  await expect(panel.getByRole("button", { name: "Xem chi tiết GS-ADMIN-0025", exact: true })).toBeVisible();
  expect(state.queries.at(-1)?.searchParams.get("page")).toBe("0");
  await panel.getByRole("button", { name: "Trạng thái yêu cầu khách", exact: true }).click();
  await page.getByRole("button", { name: "Đã giải quyết", exact: true }).click();
  await expect(panel.getByRole("table").getByText("Đã giải quyết", { exact: true })).toBeVisible();
  await expect.poll(() => state.queries.at(-1)?.searchParams.get("status")).toBe("RESOLVED");
  await expect(page.getByRole("tab", { name: "Yêu cầu khách chưa đăng nhập", exact: true })).toContainText("25");
});
test("unread badge decreases once on viewing a request and survives reload", async ({ page }, testInfo) => {
  const state = await fixture(page);
  state.items.push(guestRequest(2));
  const panel = await openGuestTab(page);
  const tab = page.getByRole("tab", { name: "Yêu cầu khách chưa đăng nhập", exact: true });
  const viewFirst = panel.getByRole("button", { name: "Xem chi tiết GS-ADMIN-0001", exact: true });
  await expect(tab).toContainText("2");
  await viewFirst.click();
  await expect(tab).toContainText("1");
  expect(state.readIds.size).toBe(1);
  expect(state.items[0].status).toBe("OPEN");
  await page.keyboard.press("Escape");
  await viewFirst.click();
  await expect(page.getByRole("dialog").getByRole("link", { name: "guest1@example.com", exact: true })).toBeVisible();
  await expect(tab).toContainText("1");
  await page.keyboard.press("Escape");
  await page.reload();
  await tab.click();
  await expect(tab).toContainText("1");
  await expect(panel.getByRole("button", { name: "Xem chi tiết GS-ADMIN-0002", exact: true })).toBeVisible();
  await page.screenshot({ path: testInfo.outputPath("guest-unread-badge.png"), animations: "disabled" });
  state.items.push(guestRequest(3));
  await panel.getByRole("button", { name: "Làm mới danh sách", exact: true }).click();
  await expect(tab).toContainText("2");
  state.items.push(guestRequest(4));
  await page.getByRole("tab", { name: /Yêu cầu hỗ trợ được phân công/ }).click();
  await page.getByRole("button", { name: "Làm mới", exact: true }).click();
  await expect(tab).toContainText("3");
});
test("failed detail or read receipt does not falsely decrease unread count", async ({ page }) => {
  const state = await fixture(page);
  const panel = await openGuestTab(page);
  const tab = page.getByRole("tab", { name: "Yêu cầu khách chưa đăng nhập", exact: true });
  const view = panel.getByRole("button", { name: "Xem chi tiết GS-ADMIN-0001", exact: true });
  const dialog = page.getByRole("dialog", { name: "Chi tiết yêu cầu khách chưa đăng nhập", exact: true });
  state.detailFailure = true;
  await view.click();
  await expect(dialog.getByRole("alert")).toContainText("Không tìm thấy");
  await expect(tab).toContainText("1");
  expect(state.calls.some((call) => call.startsWith("PUT "))).toBe(false);
  await page.keyboard.press("Escape");
  state.detailFailure = false;
  state.readFailure = true;
  await view.click();
  await expect(dialog.getByRole("alert")).toContainText("chưa lưu được dấu đã xem");
  await expect(dialog.getByRole("link", { name: "guest1@example.com", exact: true })).toBeVisible();
  await expect(tab).toContainText("1");
  expect(state.readIds.size).toBe(0);
  await page.keyboard.press("Escape");
  state.readFailure = false;
  await view.click();
  await expect(tab).toContainText("0");
});
test("closing the detail promptly still saves the view and refreshes the badge", async ({ page }) => {
  const state = await fixture(page);
  state.readDelayMs = 500;
  const panel = await openGuestTab(page);
  const tab = page.getByRole("tab", { name: "Yêu cầu khách chưa đăng nhập", exact: true });
  await expect(tab).toContainText("1");
  await panel.getByRole("button", { name: "Xem chi tiết GS-ADMIN-0001", exact: true }).click();
  await expect(page.getByRole("dialog").getByRole("link", { name: "guest1@example.com", exact: true })).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(page.getByRole("dialog")).toHaveCount(0);
  await expect(tab).toContainText("0");
});

test("list and missing-detail errors remain recoverable", async ({ page }) => {
  const state = await fixture(page);
  state.listFailure = true;
  const panel = await openGuestTab(page);
  await expect(panel.getByRole("alert")).toBeVisible();
  state.listFailure = false;
  await panel.getByRole("button", { name: "Thử lại", exact: true }).click();
  await expect(panel.getByRole("button", { name: "Xem chi tiết GS-ADMIN-0001", exact: true })).toBeVisible();
  state.detailFailure = true;
  await panel.getByRole("button", { name: "Xem chi tiết GS-ADMIN-0001", exact: true }).click();
  const dialog = page.getByRole("dialog", { name: "Chi tiết yêu cầu khách chưa đăng nhập", exact: true });
  await expect(dialog.getByRole("alert")).toBeVisible();
  await expect(dialog.getByRole("link", { name: "guest1@example.com", exact: true })).toHaveCount(0);
  state.detailFailure = false;
  await page.keyboard.press("Escape");
  await panel.getByRole("button", { name: "Xem chi tiết GS-ADMIN-0001", exact: true }).click();
  await expect(dialog.getByRole("link", { name: "guest1@example.com", exact: true })).toBeVisible();
});

test("account without management read permission cannot load guest requests", async ({ page }) => {
  const state = await fixture(page, []);
  await page.goto("/admin/support-tickets", { waitUntil: "domcontentloaded" });
  await expect(page.getByRole("tab", { name: "Yêu cầu khách chưa đăng nhập", exact: true })).toHaveCount(0);
  expect(state.calls).toEqual([]);
});
