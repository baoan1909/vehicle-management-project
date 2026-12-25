import { expect, test, type Page } from "@playwright/test";
import type { CurrentAccountAccessResponse } from "../src/features/iam/api/currentAccountAccessApi";

const accountId = "00000000-0000-0000-0000-0000000000e1";
const internalDetail = "INTERNAL_ERROR_TOKEN_DO_NOT_DISPLAY";
const aboutModule = "**/src/features/customer-portal/pages/AboutPage.tsx*";
const envelope = (data: unknown) => ({ success: true, message: "ok", data, timestamp: new Date().toISOString() });

async function mockApplication(page: Page, overrides?: Partial<CurrentAccountAccessResponse>) {
  await page.routeWebSocket("**/vehicle-management/api/ws", () => {});
  if (overrides) {
    const encode = (value: object) => Buffer.from(JSON.stringify(value)).toString("base64url");
    const authority = "http://localhost:8081/realms/vehicle-management";
    const exp = Math.floor(Date.now() / 1000) + 3600;
    const profile = { iss: authority, aud: "vehicle-management-frontend", sub: accountId, exp, iat: exp - 3600, preferred_username: "page-error-user" };
    await page.addInitScript(({ authority, profile, accessToken }) => {
      sessionStorage.setItem(`oidc.user:${authority}:vehicle-management-frontend`, JSON.stringify({
        access_token: accessToken, expires_at: profile.exp, profile,
        scope: "openid profile email roles", token_type: "Bearer",
      }));
    }, {
      authority, profile,
      accessToken: `${encode({ alg: "none" })}.${encode({ ...profile, account_id: accountId })}.signature`,
    });
  }

  const requests: string[] = [];
  await page.route("**/vehicle-management/api/**", async (route) => {
    const path = new URL(route.request().url()).pathname.replace("/vehicle-management/api", "");
    requests.push(path);
    let data: unknown = [];
    if (path === "/public/application-time") data = { timeZone: "Asia/Ho_Chi_Minh" };
    else if (path === "/iam/accounts/current-access") data = {
      accountId, accountStatus: "ACTIVE", accessRevision: "page-errors-1", accessState: "ACTIVE",
      roleCode: "CUSTOM_OPERATIONS", username: "page-error-user", onboardingRequired: false,
      permissionCodes: ["DASHBOARD_READ_ALL"], requiredAction: null, ...overrides,
    };
    else if (path === "/iam/accounts/onboarding") data = {
      account: { accountId, accountStatus: "ACTIVE", roleCode: overrides?.roleCode ?? "CUSTOM_OPERATIONS", username: "page-error-user", emailVerified: true },
      onboardingRequired: false, profile: { fullName: "Page Error User", userProfileStatus: "ACTIVE" },
    };
    else if (path.endsWith("/unread/count")) data = { unreadCount: 0 };
    else if (path.includes("/active-guide") || path.includes("/deletion/") || path.endsWith("/avatar-status")) data = null;
    return route.fulfill({ json: envelope(data) });
  });
  // Keep recovery tests focused on routing, independently of home-page business APIs.
  await page.route(aboutModule, (route) => route.fulfill({
    contentType: "application/javascript", body: 'export function AboutPage() { return "Trang chủ đã tải"; }',
  }));
  return requests;
}

for (const path of ["/khong-ton-tai", "/admin/khong-ton-tai", "/customer/khong-ton-tai", "/api/khong-ton-tai", "/admin/swipe/khong-ton-tai", "/customerTicket/khong-ton-tai"]) {
  test(`unknown URL ${path} stays visible without protected layout or business requests`, async ({ page }, testInfo) => {
    const requests = await mockApplication(page);
    await page.goto(`${path}?private=${internalDetail}`);
    const heading = page.getByRole("heading", { name: "Không tìm thấy trang", exact: true });
    await expect(heading).toBeVisible();
    await expect(heading).toBeFocused();
    await expect(page).toHaveTitle("Không tìm thấy trang | CoParking");
    expect(new URL(page.url()).pathname).toBe(path);
    await expect(page.getByRole("link", { name: "Về trang chủ", exact: true })).toHaveAttribute("href", "/");
    await expect(page.getByRole("button", { name: "Tải lại trang" })).toHaveCount(0);
    await expect(page.locator(".vm-client-shell, .main-sidebar")).toHaveCount(0);
    await expect(page.locator("body")).not.toContainText(internalDetail);
    expect(requests).toEqual(["/public/application-time"]);
    if (path === "/khong-ton-tai") await page.screenshot({ path: testInfo.outputPath("404-desktop.png") });
  });
}

test("404 recovery works with keyboard on a narrow screen", async ({ page }, testInfo) => {
  await mockApplication(page);
  await page.setViewportSize({ width: 320, height: 568 });
  await page.goto("/khong-ton-tai");
  await expect(page.getByRole("heading", { name: "Không tìm thấy trang" })).toBeFocused();
  await page.keyboard.press("Tab");
  await expect(page.getByRole("link", { name: "Về trang chủ" })).toBeFocused();
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
  await page.screenshot({ path: testInfo.outputPath("404-mobile.png") });
  await page.keyboard.press("Enter");
  await expect(page).toHaveURL("/");
  await expect(page.getByText("Trang chủ đã tải", { exact: true })).toBeVisible();
  await expect(page).toHaveTitle("Giới thiệu CoParking");
});

for (const actor of [
  { name: "custom role with dashboard permission", access: { roleCode: "CUSTOM_OPERATIONS", permissionCodes: ["DASHBOARD_READ_ALL"] }, target: "/admin/dashboard" },
  { name: "system admin label without permissions", access: { roleCode: "SYSTEM_ADMIN", accessState: "NO_EFFECTIVE_PERMISSIONS" as const, permissionCodes: [] }, target: "/admin/profile" },
  { name: "customer with own vehicle permission", access: { roleCode: "CUSTOM_CUSTOMER", customerContext: true, customerStatus: "ACTIVE", customerApprovalStatus: "APPROVED", permissionCodes: ["CUSTOMER_VEHICLE_READ_OWN"] }, target: "/customer/vehicles" },
  { name: "account awaiting approval", access: { accessState: "PENDING_APPROVAL" as const, requiredAction: "WAIT_FOR_APPROVAL" as const }, target: "/admin/profile" },
]) {
  test(`404 recovery follows authoritative access for ${actor.name}`, async ({ page }) => {
    const requests = await mockApplication(page, actor.access);
    await page.goto("/admin/khong-ton-tai");
    await expect(page.getByRole("heading", { name: "Không tìm thấy trang" })).toBeVisible();
    await expect(page.getByRole("link", { name: "Về khu vực của tôi" })).toHaveAttribute("href", actor.target);
    // Account-state providers keep their existing personal-notification lifecycle.
    const unexpectedRequests = requests.filter((path) => ![
      "/public/application-time", "/iam/accounts/current-access", "/iam/accounts/onboarding", "/notifications",
    ].includes(path) && !path.startsWith("/notifications/"));
    expect(unexpectedRequests).toEqual([]);
  });
}

test("404 uses the public destination until current-access resolves", async ({ page }) => {
  await mockApplication(page, {});
  let releaseAccess!: () => void;
  const accessGate = new Promise<void>((resolve) => { releaseAccess = resolve; });
  await page.route("**/vehicle-management/api/iam/accounts/current-access", async (route) => {
    await accessGate;
    await route.fallback();
  });
  await page.goto("/missing");
  try {
    await expect(page.getByRole("link", { name: "Về trang chủ" })).toHaveAttribute("href", "/");
    await expect(page.getByRole("link", { name: "Về khu vực của tôi" })).toHaveCount(0);
  } finally {
    releaseAccess();
  }
  await expect(page.getByRole("link", { name: "Về khu vực của tôi" })).toHaveAttribute("href", "/admin/dashboard");
});

test("failed access resolution never creates a privileged recovery link", async ({ page }) => {
  await mockApplication(page, { roleCode: "SYSTEM_ADMIN" });
  await page.route("**/vehicle-management/api/iam/accounts/current-access", (route) => route.fulfill({ status: 403, json: { message: "Forbidden" } }));
  const accessResponse = page.waitForResponse("**/vehicle-management/api/iam/accounts/current-access");
  await page.goto("/missing");
  await accessResponse;
  await expect(page.getByRole("heading", { name: "Không tìm thấy trang" })).toBeVisible();
  await expect(page.getByRole("link", { name: "Về trang chủ" })).toHaveAttribute("href", "/");
  await expect(page.locator('a[href^="/admin/"]')).toHaveCount(0);
});

for (const path of ["/admin/dashboard", "/customer/vehicles", "/customer/support/chat"]) {
  test(`known protected route ${path} still requires login`, async ({ page }) => {
    const requests = await mockApplication(page);
    await page.goto(path);
    await expect(page).toHaveURL("/login");
    await expect(page.getByRole("heading", { name: "Không tìm thấy trang" })).toHaveCount(0);
    expect(requests.some((value) => /dashboard|customer-vehicles|support\/tickets/.test(value))).toBe(false);
  });
}

for (const actor of [
  { path: "/customer/vehicles", access: { roleCode: "CUSTOMER", customerContext: true, customerStatus: "ACTIVE", customerApprovalStatus: "APPROVED", permissionCodes: [] } },
  { path: "/admin/dashboard", access: { roleCode: "SYSTEM_ADMIN", permissionCodes: [] } },
]) {
  test(`known route ${actor.path} still denies missing permissions`, async ({ page }) => {
    const requests = await mockApplication(page, actor.access);
    await page.goto(actor.path);
    await expect(page.getByRole("heading", { name: "Chưa có quyền truy cập" })).toBeVisible();
    await expect(page.getByRole("heading", { name: "Không tìm thấy trang" })).toHaveCount(0);
    expect(requests.filter((path) => /customer-vehicles|dashboard/.test(path))).toEqual([]);
  });
}

for (const failure of ["render", "lazy-import"] as const) {
  test(`route ${failure} failure hides internals and reload recovers`, async ({ page }, testInfo) => {
    await mockApplication(page);
    let failing = true;
    await page.route(aboutModule, (route) => {
      if (failing && failure === "lazy-import") return route.abort("failed");
      if (failing) return route.fulfill({ contentType: "application/javascript", body: `export function AboutPage() { throw new Error("${internalDetail}"); }` });
      return route.fallback();
    });
    await page.goto("/");
    await expect(page.getByRole("heading", { name: "Không thể hiển thị trang", exact: true })).toBeVisible();
    await expect(page).toHaveTitle("Không thể hiển thị trang | CoParking");
    await expect(page.locator("body")).not.toContainText(internalDetail);
    await expect(page.locator("body")).not.toContainText("Unexpected Application Error");
    if (failure === "render") await page.screenshot({ path: testInfo.outputPath("route-error-desktop.png") });
    failing = false;
    await page.getByRole("button", { name: "Tải lại trang" }).click();
    await expect(page.getByText("Trang chủ đã tải", { exact: true })).toBeVisible();
    await expect(page.getByRole("heading", { name: "Không thể hiển thị trang", exact: true })).toHaveCount(0);
  });
}

test("route errors recover to a permissioned destination", async ({ page }) => {
  await mockApplication(page, { permissionCodes: ["PARKING_SESSION_CHECK_IN_ALL"] });
  await page.route("**/src/features/parking/pages/SwipeListPage.tsx*", (route) => route.fulfill({
    contentType: "application/javascript", body: `export function SwipeListPage() { throw new Error("${internalDetail}"); }`,
  }));
  await page.goto("/admin/swipe");
  await expect(page.getByRole("heading", { name: "Không thể hiển thị trang", exact: true })).toBeVisible();
  await expect(page.getByRole("link", { name: "Về khu vực của tôi" })).toHaveAttribute("href", "/admin/swipe");
  await expect(page.locator("body")).not.toContainText(internalDetail);
});

test("a route-level 404 does not expose the response body", async ({ page }) => {
  await mockApplication(page);
  await page.route(aboutModule, (route) => route.fulfill({
    contentType: "application/javascript",
    body: `export function AboutPage() { throw { status: 404, statusText: "Not Found", internal: false, data: "${internalDetail}" }; }`,
  }));
  await page.goto("/");
  await expect(page.getByRole("heading", { name: "Không tìm thấy trang" })).toBeVisible();
  await expect(page.locator("body")).not.toContainText(internalDetail);
});

test("layout render errors use the standalone route fallback", async ({ page }) => {
  await mockApplication(page);
  await page.route("**/src/shared/components/layout/ClientLayout.tsx*", (route) => route.fulfill({
    contentType: "application/javascript", body: `export function ClientLayout() { throw new Error("${internalDetail}"); }`,
  }));
  await page.goto("/");
  await expect(page.getByRole("heading", { name: "Không thể hiển thị trang", exact: true })).toBeVisible();
  await expect(page.getByRole("link", { name: "Về trang chủ" })).toHaveAttribute("href", "/");
  await expect(page.locator("body")).not.toContainText(internalDetail);
});

test("provider render errors recover without auth or router context", async ({ page }) => {
  await mockApplication(page);
  let failing = true;
  await page.route("**/src/app/providers/AppProviders.tsx*", (route) => failing
    ? route.fulfill({ contentType: "application/javascript", body: `export function AppProviders() { throw new Error("${internalDetail}"); }` })
    : route.continue());
  await page.goto("/");
  await expect(page.getByRole("heading", { name: "Không thể hiển thị ứng dụng", exact: true })).toBeFocused();
  await expect(page).toHaveTitle("Không thể hiển thị ứng dụng | CoParking");
  await expect(page.getByRole("link", { name: "Về trang chủ" })).toHaveAttribute("href", "/");
  await expect(page.locator("body")).not.toContainText(internalDetail);
  failing = false;
  await page.getByRole("button", { name: "Tải lại trang" }).click();
  await expect(page.getByText("Trang chủ đã tải", { exact: true })).toBeVisible();
});
