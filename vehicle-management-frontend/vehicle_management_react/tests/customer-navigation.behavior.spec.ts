import { expect, test, type Page } from "@playwright/test";

function envelope(data: unknown) {
  return { data, message: "ok", success: true, timestamp: new Date().toISOString() };
}

async function mockClient(page: Page, actor: "customer" | "operator" | "guest" = "customer") {
  await page.routeWebSocket("**/ws", (socket) => socket.close());
  await page.route("**/vehicle-management/api/**", (route) => {
    const path = new URL(route.request().url()).pathname;
    let data: unknown = [];
    if (path.endsWith("/current-access")) data = {
      accountId: "navigation-customer", username: "navigation-customer", accountStatus: "ACTIVE",
      accessRevision: "1", accessState: "ACTIVE", onboardingRequired: false, requiredAction: null,
      roleCode: actor === "operator" ? "CUSTOM_OPERATIONS" : "CUSTOM_PORTAL",
      customerContext: actor === "customer", customerApprovalStatus: "APPROVED", customerStatus: "ACTIVE",
      permissionCodes: actor === "operator" ? ["DASHBOARD_READ_ALL", "PARKING_SCOPE_PARTNER"] : ["PARKING_SESSION_READ_OWN", "USER_PROFILE_READ_OWN", "CUSTOMER_VEHICLE_READ_OWN", "SUBSCRIPTION_READ_OWN"],
    };
    else if (path.endsWith("/onboarding")) data = { onboardingRequired: false, profile: { fullName: "Navigation customer" } };
    else if (path.endsWith("/application-time")) data = { timeZone: "Asia/Ho_Chi_Minh" };
    else if (path.endsWith("/features")) data = { customerParkingMapEnabled: true, publicNearbySearchEnabled: true, geocodingProviderEnabled: false };
    else if (path.endsWith("/count")) data = { unreadCount: 0 };
    return route.fulfill({ contentType: "application/json", body: JSON.stringify(envelope(data)) });
  });
  if (actor === "guest") return;
  const encode = (value: object) => Buffer.from(JSON.stringify(value)).toString("base64url");
  const accessToken = `${encode({ alg: "none" })}.${encode({
    account_id: "navigation-customer", exp: Math.floor(Date.now() / 1000) + 3600, preferred_username: "navigation-customer",
  })}.signature`;
  await page.addInitScript((access_token) => {
    if (window.location.origin !== "http://127.0.0.1:4174") return;
    const authority = "http://localhost:8081/realms/vehicle-management";
    const clientId = "vehicle-management-frontend";
    sessionStorage.setItem(`oidc.user:${authority}:${clientId}`, JSON.stringify({
      access_token, expires_at: Math.floor(Date.now() / 1000) + 3600, token_type: "Bearer", scope: "openid profile email roles",
      profile: { aud: clientId, iss: authority, sub: "navigation-customer", preferred_username: "navigation-customer", exp: Math.floor(Date.now() / 1000) + 3600, iat: Math.floor(Date.now() / 1000) },
    }));
  }, accessToken);
}

for (const width of [1280, 1920]) {
  test(`customer header opens public pages without a sidebar and profile menu returns to the portal at ${width}px`, async ({ page }, testInfo) => {
    test.setTimeout(45_000);
    await page.setViewportSize({ width, height: 1000 });
    await mockClient(page);
    const errors: string[] = [];
    page.on("pageerror", (error) => errors.push(error.message));
    await page.goto("/customer/parking-history");
    const sidebar = page.getByRole("complementary", { name: "Chức năng khách hàng" });
    await expect(sidebar).toBeVisible();
    await expect(sidebar.getByRole("link", { name: "Lịch sử gửi xe" })).toHaveAttribute("aria-current", "page");
    // Restoring the layout must preserve permission filtering.
    await expect(sidebar.getByRole("link", { name: "Ví của tôi" })).toHaveCount(0);
    await expect(page.getByRole("button", { name: /thanh điều hướng khách hàng/ })).toHaveCount(0);
    for (const [label, path] of [["Giới thiệu", "/"], ["Tìm bãi", "/parking-lots/nearby"], ["Bảng giá", "/pricing"], ["Hướng dẫn", "/guide"], ["Liên hệ", "/contact"]]) {
      await page.getByRole("navigation", { name: "Điều hướng chính", exact: true }).getByRole("link", { name: label, exact: true }).click();
      await expect(page).toHaveURL(new RegExp(`${path.replaceAll("/", "\\/")}$`));
      await expect(sidebar).toHaveCount(0);
      await expect(page.locator(".vm-customer-mobile-nav")).toHaveCount(0);
      await expect(page.getByRole("button", { name: /thanh điều hướng khách hàng/ })).toHaveCount(0);
      expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
      await page.getByRole("button", { name: "Mở hồ sơ Navigation customer" }).click();
      await page.getByRole("dialog", { name: "Menu hồ sơ" }).getByRole("link", { name: /Tổng quan/ }).click();
      await expect(page).toHaveURL(/\/customer\/dashboard$/);
      await expect(sidebar).toBeVisible();
      await expect(sidebar.getByRole("link", { name: "Tổng quan", exact: true })).toHaveAttribute("aria-current", "page");
      await sidebar.getByRole("link", { name: "Lịch sử gửi xe" }).click();
      await expect(page).toHaveURL(/\/customer\/parking-history$/);
      await expect(sidebar.getByRole("link", { name: "Lịch sử gửi xe" })).toHaveAttribute("aria-current", "page");
      await expect(sidebar.getByRole("link", { name: "Ví của tôi" })).toHaveCount(0);
    }
    await page.screenshot({ path: testInfo.outputPath("customer-portal-sidebar.png"), fullPage: false });
    await expect(sidebar).toHaveCount(1);
    await expect(page.locator(".vm-customer-mobile-nav")).toHaveCount(1);
    expect(errors).toEqual([]);
  });
}

test("customer mobile navigation stays in the portal and the public header menu still works", async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await mockClient(page);
  await page.goto("/customer/parking-history");
  await expect(page.getByRole("navigation", { name: "Điều hướng khách hàng trên di động" })).toBeVisible();
  await page.getByRole("button", { name: "Mở menu điều hướng", exact: true }).click();
  await page.getByRole("navigation", { name: "Khám phá CoParking", exact: true }).getByRole("link", { name: "Liên hệ" }).click();
  await expect(page).toHaveURL(/\/contact$/);
  await expect(page.getByRole("navigation", { name: "Điều hướng khách hàng trên di động" })).toHaveCount(0);
  await expect(page.getByRole("dialog", { name: "Khám phá CoParking" })).toHaveCount(0);
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
  await page.getByRole("button", { name: "Mở hồ sơ Navigation customer" }).click();
  await page.getByRole("dialog", { name: "Menu hồ sơ" }).getByRole("link", { name: /Tổng quan/ }).click();
  await expect(page).toHaveURL(/\/customer\/dashboard$/);
  await expect(page.getByRole("navigation", { name: "Điều hướng khách hàng trên di động" })).toBeVisible();
  await page.getByRole("button", { name: "Mở thêm chức năng khách hàng" }).click();
  await page.getByRole("dialog", { name: "Truy cập nhanh" }).getByRole("link", { name: "Lịch sử", exact: true }).click();
  await expect(page).toHaveURL(/\/customer\/parking-history$/);
});

for (const actor of ["guest", "operator"] as const) {
  test(`${actor} retains the public layout without customer navigation`, async ({ page }) => {
    await mockClient(page, actor);
    await page.goto("/contact");
    if (actor === "operator") await expect(page.getByRole("button", { name: "Mở hồ sơ Navigation customer" })).toBeVisible();
    else await expect(page.getByRole("button", { name: "Đăng nhập", exact: true })).toBeVisible();
    await expect(page.getByRole("complementary", { name: "Chức năng khách hàng" })).toHaveCount(0);
    await expect(page.locator(".vm-customer-mobile-nav")).toHaveCount(0);
  });
}
