import { expect, test, type Page } from "@playwright/test";
import { readFileSync } from "node:fs";
import { randomUUID } from "node:crypto";
import { fileURLToPath } from "node:url";

const roles = JSON.parse(readFileSync(fileURLToPath(new URL("../../../vehicle-management-backend/vehicle-management/docs/qa/role-permission-audit-2026-11-28/effective-permissions-after-fix.json", import.meta.url)), "utf8")) as Array<{ code: string; permissions: string[] }>;
const envelope = (data: unknown) => ({ data, success: true, message: "ok" });

async function readOnlyActor(page: Page, roleCode: string) {
  const accountId = randomUUID();
  const lot = {
    parkingLotId: randomUUID(), organizationId: randomUUID(), code: "QA-RESPONSIVE",
    name: "Bãi xe kiểm thử responsive với tên dài", status: "ACTIVE",
    managementState: "PARTNER_SUPERVISED", totalCapacity: 0,
    latitude: null, longitude: null, addressDisplay: "Địa chỉ kiểm thử hiển thị trên màn hình nhỏ",
  };
  await page.addInitScript(({ accountId }) => {
    const authority = "http://localhost:8081/realms/vehicle-management";
    const encode = (value: object) => btoa(JSON.stringify(value)).replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
    const exp = Math.floor(Date.now() / 1000) + 3600;
    const profile = { iss: authority, aud: "vehicle-management-frontend", sub: accountId, exp, iat: exp - 3600, preferred_username: "responsive-test" };
    sessionStorage.setItem(`oidc.user:${authority}:vehicle-management-frontend`, JSON.stringify({
      access_token: `${encode({ alg: "none" })}.${encode({ ...profile, account_id: accountId })}.signature`,
      expires_at: exp, profile, scope: "openid profile email roles", token_type: "Bearer",
    }));
  }, { accountId });
  await page.route("**/vehicle-management/api/**", async (route) => {
    const path = new URL(route.request().url()).pathname.replace("/vehicle-management/api", "");
    if (route.request().method() !== "GET") return route.fulfill({ status: 403, json: { message: "Read-only fixture" } });
    let data: unknown = [];
    if (path.endsWith("/accounts/current-access")) data = {
      accountId, accountStatus: "ACTIVE", accessState: "ACTIVE", accessRevision: "responsive-test",
      roleCode, username: "responsive-test", onboardingRequired: false,
      permissionCodes: roles.find((role) => role.code === roleCode)!.permissions,
    };
    else if (path.endsWith("/accounts/onboarding")) data = {
      account: { accountId, accountStatus: "ACTIVE", roleCode, username: "responsive-test", emailVerified: true },
      onboardingRequired: false, profile: { fullName: "QA Responsive", userProfileStatus: "ACTIVE" },
      employee: { employeeStatus: "ACTIVE" },
    };
    else if (path === "/parking/parking-lots") data = [lot, { ...lot, parkingLotId: randomUUID(), code: "QA-SECOND" }];
    else if (path.endsWith("/responsibility")) data = { organizationName: "Đơn vị kiểm thử", managers: [] };
    else if (path.endsWith("/space-summary")) data = { total: 0, available: 0, occupied: 0, reserved: 0, maintenance: 0 };
    else if (path.endsWith("/unread/count")) data = { unreadCount: 0 };
    else if (path.includes("/invoices") && path.endsWith("/summary")) data = { total: 0, unpaid: 0, paid: 0, cancelled: 0 };
    else if (path.endsWith("/invoices/management")) data = { items: [], totalElements: 0, totalPages: 1 };
    else if (path.endsWith("/avatar-status") || path.includes("/deletion/") || path.includes("/active-guide")) data = null;
    await route.fulfill({ json: envelope(data) });
  });
}

async function expectNoDocumentOverflow(page: Page, width: number) {
  await expect.poll(() => page.evaluate(() => window.innerWidth)).toBe(width);
  await expect.poll(() => page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth), {
    message: `Document overflow at viewport ${width}px`,
  }).toBeLessThanOrEqual(2);
}

const screens = [
  { role: "PARTNER_ADMIN", route: "/admin/parking-lots", title: "Mức độ hoàn thiện cấu hình" },
  { role: "PARTNER_ADMIN", route: "/admin/shifts", title: "Ca trực & Phân công" },
  { role: "PARKING_MANAGER", route: "/admin/card", title: "Quản lý thẻ" },
  { role: "PARKING_MANAGER", route: "/admin/invoices", title: "Quản lý hóa đơn" },
  { role: "PARTNER_ADMIN", route: "/admin/invoices", title: "Quản lý hóa đơn" },
];

for (const screen of screens) {
  test(`${screen.role} ${screen.route} keeps desktop content accessible after reload`, async ({ page }) => {
    const desktop = { width: 1280, height: 900 };
    await page.setViewportSize(desktop);
    await readOnlyActor(page, screen.role);
    await page.goto(screen.route);
    await expect(page.getByRole("heading", { name: screen.title, exact: true })).toBeVisible();
    await expect.poll(() => page.evaluate(() => window.innerHeight)).toBe(desktop.height);
    await expectNoDocumentOverflow(page, desktop.width);
    if (screen.route === "/admin/card") {
      const lastTab = page.getByRole("tablist", { name: "Card status tabs" }).getByRole("button", { name: /Ngưng sử dụng/ });
      await lastTab.click();
      await expect(lastTab).toBeInViewport();
    } else if (screen.route === "/admin/shifts") {
      await page.getByRole("button", { name: "Tuần sau", exact: true }).click();
      await expect(page.getByRole("button", { name: "Tuần sau", exact: true })).toBeInViewport();
    } else if (screen.route === "/admin/invoices") {
      await page.getByRole("button", { name: /Làm mới/ }).click();
      const scrollArea = page.locator("table").locator("..");
      await expect(scrollArea).toBeVisible();
      const overflowing = await scrollArea.evaluate((element) => element.scrollWidth > element.clientWidth);
      if (overflowing) {
        await scrollArea.evaluate((element) => { element.scrollLeft = element.scrollWidth; });
        expect(await scrollArea.evaluate((element) => element.scrollLeft)).toBeGreaterThan(0);
      }
    }
    await expectNoDocumentOverflow(page, desktop.width);
    await page.reload();
    await expect(page.getByRole("heading", { name: screen.title, exact: true })).toBeVisible();
    await expectNoDocumentOverflow(page, desktop.width);
  });
}
