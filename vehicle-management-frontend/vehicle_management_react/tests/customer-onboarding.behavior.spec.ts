import { expect, test } from "@playwright/test";

test("a signed-in customer without onboarding can browse pricing and open the customer profile", async ({ page }) => {
  test.setTimeout(45_000);
  const accountId = "00000000-0000-0000-0000-0000000000c1";
  const encode = (value: object) => Buffer.from(JSON.stringify(value)).toString("base64url");
  const expires = Math.floor(Date.now() / 1000) + 3600;
  const token = `${encode({ alg: "none" })}.${encode({ sub: accountId, account_id: accountId, exp: expires, preferred_username: "customer", email_verified: true })}.signature`;
  await page.addInitScript(({ accountId, token, expires }) => {
    const authority = "http://localhost:8081/realms/vehicle-management";
    const clientId = "vehicle-management-frontend";
    sessionStorage.setItem(`oidc.user:${authority}:${clientId}`, JSON.stringify({
      access_token: token, expires_at: expires, scope: "openid profile email roles", token_type: "Bearer",
      profile: { sub: accountId, preferred_username: "customer", iss: authority, aud: clientId, exp: expires, iat: expires - 3600, email_verified: true },
    }));
  }, { accountId, token, expires });
  const unexpected: string[] = [];
  const errors: string[] = [];
  page.on("pageerror", (error) => errors.push(error.message));
  await page.route("**/*", async (route) => {
    const request = route.request();
    if (!["fetch", "xhr"].includes(request.resourceType())) return route.continue();
    const path = new URL(request.url()).pathname;
    let data: unknown;
    if (path.endsWith("/iam/accounts/current-access")) data = { accountId, username: "customer", roleCode: "CUSTOMER", accountStatus: "ACTIVE", customerContext: true,
      customerStatus: null, customerApprovalStatus: null, onboardingRequired: true, permissionCodes: [], accessState: "ONBOARDING_REQUIRED", requiredAction: "COMPLETE_PROFILE", accessRevision: "customer-pre-onboarding" };
    else if (path.endsWith("/iam/accounts/onboarding")) data = { onboardingRequired: true, profile: null, customer: null, employee: null, pendingReview: null,
      account: { accountId, username: "customer", email: "customer@example.test", accountStatus: "ACTIVE" }, role: { roleCode: "CUSTOMER", permissionCodes: [] } };
    else if (path.endsWith("/public/application-time")) data = { timeZone: "Asia/Ho_Chi_Minh" };
    else if (path.endsWith("/notifications/unread/count")) data = { unreadCount: 0 };
    else if (path.endsWith("/operations/approval-requests/customer-onboarding/me") || path.endsWith("/iam/accounts/profile/avatar-status")) data = null;
    else if (path.endsWith("/public/parking-lots/telemetry/geolocation")) data = null;
    else if (path.endsWith("/broadcast-announcements/active") || path.endsWith("/public/parking-lots/directory") || path.includes("/public/pricing/") || path.endsWith("/public/administrative-divisions/current/provinces") || path.endsWith("/notifications") || path.endsWith("/user-guides/resolve") || path.endsWith("/catalog/vouchers/promotions")) data = [];
    else { unexpected.push(`${request.method()} ${path}`); return route.fulfill({ status: 404, json: { success: false, message: "Unexpected test request" } }); }
    return route.fulfill({ json: { success: true, data, message: "Thành công", timestamp: new Date().toISOString() } });
  });
  await page.goto("/");
  await expect(page.getByRole("link", { name: "Hoàn tất hồ sơ", exact: true })).toBeVisible();
  await page.getByRole("link", { name: "Bảng giá", exact: true }).first().click();
  await expect(page).toHaveURL(/\/pricing$/);
  await expect(page.getByRole("link", { name: "Hoàn tất hồ sơ", exact: true })).toBeVisible();
  await page.getByRole("link", { name: "Hoàn tất hồ sơ", exact: true }).click();
  await expect(page).toHaveURL(/\/customer\/profile$/);
  await expect(page.getByRole("heading", { name: "customer", exact: true })).toBeVisible();
  await expect(page.getByRole("link", { name: "Bảng giá", exact: true }).first()).toBeVisible();
  expect(errors).toEqual([]);
  expect(unexpected).toEqual([]);
});
