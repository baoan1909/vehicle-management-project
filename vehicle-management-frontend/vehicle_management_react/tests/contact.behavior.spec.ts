import { expect, test, type Page } from "@playwright/test";

const apiBase = "**/vehicle-management/api";
const accountId = "00000000-0000-0000-0000-0000000000a1";
const categoryId = "00000000-0000-0000-0000-000000000101";
const ticketId = "00000000-0000-0000-0000-000000000102";
const referenceCode = "GS-0123456789ABCDEF01234567";
const envelope = (data: unknown) => ({ success: true, message: "ok", data });
const category = { categoryId, code: "CUSTOMER_CARD_QR", name: "Thẻ và mã QR", description: "Hỗ trợ chức năng thẻ.", priority: "NORMAL", displayOrder: 1 };
const ticket = { supportTicketId: ticketId, categoryId, categoryName: category.name, title: "Lỗi hiển thị mã QR", content: "Không thể hiển thị mã QR trong trang thẻ.", status: "OPEN", priority: "NORMAL", assignedTo: null, createdAt: null };

test.beforeEach(({ page }) => {
  page.on("pageerror", (error) => console.error("Contact page error:", error.stack));
});

async function mockContact(page: Page, permissions?: string[]) {
  if (permissions) {
    const authority = "http://localhost:8081/realms/vehicle-management";
    const encode = (value: object) => Buffer.from(JSON.stringify(value)).toString("base64url");
    const exp = Math.floor(Date.now() / 1000) + 3600;
    const profile = { iss: authority, aud: "vehicle-management-frontend", sub: accountId, exp, iat: exp - 3600, preferred_username: "contact-customer" };
    await page.addInitScript(({ authority, profile, accessToken }) => {
      sessionStorage.setItem(`oidc.user:${authority}:vehicle-management-frontend`, JSON.stringify({
        access_token: accessToken, expires_at: profile.exp, profile, scope: "openid profile email roles", token_type: "Bearer",
      }));
    }, { authority, profile, accessToken: `${encode({ alg: "none" })}.${encode({ ...profile, account_id: accountId })}.signature` });
  }

  const requests: Array<{ path: string; method: string; body: unknown; authenticated: boolean; idempotencyKey?: string }> = [];
  await page.routeWebSocket("**/vehicle-management/**", () => {});
  await page.route("https://www.google.com/maps**", (route) => route.fulfill({ contentType: "text/html", body: "Map fixture" }));
  await page.route(`${apiBase}/**`, (route) => {
    const request = route.request();
    const path = new URL(request.url()).pathname.replace("/vehicle-management/api", "");
    let body: unknown;
    try { body = request.postDataJSON(); } catch { body = null; }
    requests.push({ path, method: request.method(), body, authenticated: Boolean(request.headers().authorization), idempotencyKey: request.headers()["idempotency-key"] });
    let data: unknown = [];
    if (path === "/public/application-time") data = { timeZone: "Asia/Ho_Chi_Minh" };
    else if (path === "/iam/accounts/current-access") data = {
      accountId, accountStatus: "ACTIVE", accessRevision: "contact-1", accessState: "ACTIVE", roleCode: "CUSTOMER", username: "contact-customer",
      onboardingRequired: false, permissionCodes: permissions ?? [], requiredAction: null, customerContext: true, customerStatus: "ACTIVE", customerApprovalStatus: "APPROVED",
    };
    else if (path === "/iam/accounts/onboarding") data = {
      account: { accountId, accountStatus: "ACTIVE", roleCode: "CUSTOMER", username: "contact-customer", emailVerified: true },
      onboardingRequired: false, profile: { fullName: "Contact Customer", userProfileStatus: "ACTIVE" }, customer: {},
    };
    else if (path.endsWith("/unread/count")) data = { unreadCount: 0, unreadCountByType: {} };
    else if (path.includes("/active-guide") || path.includes("/deletion/") || path.endsWith("/avatar-status")) data = null;
    else if (path === "/public/support/assistant/status") data = { enabled: true, captchaEnabled: false, captchaRequiredForAssistant: false, captchaRequiredForIntake: false };
    else if (path === "/public/support/categories" || path === "/operations/support-ticket-categories/available") data = [category];
    else if (path === "/operations/support-tickets" && request.method() === "POST") data = ticket;
    return route.fulfill({ status: request.method() === "POST" ? 201 : 200, json: envelope(data) });
  });
  return requests;
}

test("contact keeps company details and offers an active support entry without submitting automatically", async ({ page }, testInfo) => {
  const requests = await mockContact(page);
  await page.goto("/contact");
  const company = page.getByRole("article").filter({ has: page.getByRole("heading", { name: "Thông tin liên hệ" }) });
  await expect(company.getByText("0912345678", { exact: true })).toBeVisible();
  await expect(company.getByText("10/5 Đường Tỉnh Lộ 19, Phường An Phú Đông, Thành phố Hồ Chí Minh", { exact: true })).toBeVisible();
  await expect(page.getByRole("button", { name: "Gửi yêu cầu hỗ trợ", exact: true })).toBeEnabled();
  await expect(page.getByRole("dialog", { name: "Trợ lý hỗ trợ CoParking", exact: true })).toBeHidden();
  const source = await page.locator('iframe[title="Bản đồ trụ sở CoParking"]').getAttribute("src");
  expect(decodeURIComponent(source ?? "")).toContain("10/5 Đường Tỉnh Lộ 19");
  expect(requests.filter((request) => request.method === "POST")).toEqual([]);
  await expect(page.getByRole("link", { name: "Liên hệ qua email" }).first()).toHaveAttribute("href", "mailto:support@coparking.vn");
  await page.screenshot({ path: testInfo.outputPath("contact-desktop.png"), fullPage: true });
});

for (const mobile of [false, true]) test(`guest can submit support from contact (${mobile ? "mobile" : "desktop"})`, async ({ page }, testInfo) => {
  if (mobile) await page.setViewportSize({ width: 390, height: 844 });
  const requests = await mockContact(page);
  await page.route(`${apiBase}/public/support/requests`, (route) => route.fulfill({ status: 201, json: envelope({
    referenceCode, capabilityToken: "contact-guest-capability", capabilityExpiresAt: "2030-12-31T00:00:00Z",
    categoryId, title: ticket.title, content: ticket.content, status: "OPEN", maskedContact: "gu***@example.com", createdAt: null,
  }) }));
  await page.goto("/contact");
  if (mobile) {
    await expect(page.getByRole("button", { name: "Gửi yêu cầu hỗ trợ", exact: true })).toBeEnabled();
    await expect(page.locator(".tw-pointer-events-none.tw-transition-opacity[aria-hidden]")).toHaveCSS("opacity", "0");
    await page.screenshot({ path: testInfo.outputPath("contact-mobile.png"), fullPage: true });
  }
  await page.getByRole("button", { name: "Gửi yêu cầu hỗ trợ", exact: true }).click();
  await expect(page).toHaveURL(/\/contact$/);
  await expect(page.getByRole("dialog", { name: "Trợ lý hỗ trợ CoParking", exact: true })).toBeVisible();
  await page.getByRole("button", { name: "Mở thêm tác vụ", exact: true }).click();
  await page.getByRole("button", { name: "Tạo phiếu hỗ trợ", exact: true }).click();
  const dialog = page.getByRole("dialog", { name: "Tạo phiếu hỗ trợ", exact: true });
  await dialog.getByRole("button", { name: "Danh mục", exact: true }).click();
  await page.getByRole("button", { name: category.name, exact: true }).click();
  await dialog.getByRole("textbox", { name: "Tiêu đề", exact: true }).fill(ticket.title);
  await dialog.getByRole("textbox", { name: "Nội dung", exact: true }).fill(ticket.content);
  await dialog.getByRole("textbox", { name: "Email", exact: true }).fill("guest@example.com");
  const sent = page.waitForRequest((request) => request.method() === "POST" && request.url().endsWith("/public/support/requests"));
  await dialog.getByRole("button", { name: "Gửi yêu cầu", exact: true }).click();
  const submitted = await sent;
  expect(submitted.headers().authorization).toBeUndefined();
  expect(submitted.headers()["idempotency-key"]).toMatch(/^[0-9a-f-]{36}$/i);
  expect(submitted.postDataJSON()).toMatchObject({ categoryId, title: ticket.title, content: ticket.content, email: "guest@example.com" });
  await expect(dialog.getByText(`Đã tiếp nhận: ${referenceCode}`)).toBeVisible();
  expect(requests.filter((request) => /^\/(operations|ai)\//.test(request.path))).toEqual([]);
});

test("signed-in customer can navigate from contact and submit an account support request", async ({ page }) => {
  const requests = await mockContact(page, ["SUPPORT_TICKET_READ_OWN", "SUPPORT_TICKET_CREATE_OWN"]);
  await page.goto("/contact");
  await page.getByRole("button", { name: "Gửi yêu cầu hỗ trợ", exact: true }).click();
  await expect(page).toHaveURL(/\/customer\/support$/);
  await page.getByRole("button", { name: /Tạo yêu cầu mới/ }).click();
  const dialog = page.getByRole("dialog", { name: "Tạo yêu cầu hỗ trợ", exact: true });
  await dialog.getByRole("button", { name: "Danh mục hỗ trợ", exact: true }).click();
  await page.getByRole("button", { name: category.name, exact: true }).click();
  await dialog.getByRole("textbox", { name: "Tiêu đề", exact: true }).fill(ticket.title);
  await dialog.getByRole("textbox", { name: "Nội dung", exact: true }).fill(ticket.content);
  await dialog.getByRole("button", { name: "Gửi yêu cầu", exact: true }).click();
  await expect(dialog).toBeHidden();
  const submitted = requests.filter((request) => request.method === "POST");
  expect(submitted).toHaveLength(1);
  expect(submitted[0]).toMatchObject({ path: "/operations/support-tickets", authenticated: true, body: { categoryId, title: ticket.title, content: ticket.content } });
  expect(submitted[0].idempotencyKey).toMatch(/^[0-9a-f-]{36}$/i);
  expect(requests.filter((request) => request.path.startsWith("/public/support/"))).toEqual([]);
});

test("signed-in account without support permission cannot fall back to guest requests", async ({ page }) => {
  const requests = await mockContact(page, []);
  await page.goto("/contact");
  await expect(page.getByText("Hiện chưa thể mở hỗ trợ trực tuyến cho phiên đăng nhập này.", { exact: false })).toBeVisible();
  await expect(page.getByRole("button", { name: "Gửi yêu cầu hỗ trợ", exact: true })).toBeDisabled();
  expect(requests.filter((request) => request.path.startsWith("/public/support/"))).toEqual([]);
});

test("contact waits for account access without offering guest support", async ({ page }) => {
  const requests = await mockContact(page, ["SUPPORT_TICKET_READ_OWN"]);
  let release!: () => void;
  const pending = new Promise<void>((resolve) => { release = resolve; });
  await page.route(`${apiBase}/iam/accounts/current-access`, async (route) => {
    await pending;
    await route.fallback();
  });
  await page.goto("/contact");
  const action = page.getByRole("button", { name: "Gửi yêu cầu hỗ trợ", exact: true });
  await expect(action).toBeDisabled();
  expect(requests.filter((request) => request.path.startsWith("/public/support/"))).toEqual([]);
  release();
  await expect(action).toBeEnabled();
  await action.click();
  await expect(page).toHaveURL(/\/customer\/support$/);
});
