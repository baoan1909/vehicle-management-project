import { expect, test, type Page, type WebSocketRoute } from "@playwright/test";

const accessUrl = "**/vehicle-management/api/iam/accounts/current-access";
const profileUrl = "**/vehicle-management/api/iam/accounts/onboarding";
const notificationsUrl = "**/vehicle-management/api/notifications**";
const actorA = "00000000-0000-0000-0000-0000000000a1";
const actorB = "00000000-0000-0000-0000-0000000000b2";

type AccessOverrides = Partial<{
  accountId: string;
  accountStatus: string;
  accessRevision: string;
  accessState: string;
  customerContext: boolean;
  customerApprovalStatus: string | null;
  customerStatus: string | null;
  onboardingRequired: boolean;
  permissionCodes: string[];
  requiredAction: string | null;
  roleCode: string;
  username: string;
}>;

function envelope(data: unknown) {
  return { data, message: "ok", success: true, timestamp: new Date().toISOString() };
}

function access(overrides: AccessOverrides = {}) {
  return {
    accountId: actorA,
    accountStatus: "ACTIVE",
    accessRevision: "revision-1",
    accessState: "ACTIVE",
    onboardingRequired: false,
    permissionCodes: ["DASHBOARD_READ_ALL"],
    requiredAction: null,
    roleCode: "CUSTOM_OPERATIONS",
    username: "actor-a",
    ...overrides,
  };
}

function token(accountId = actorA, username = "actor-a") {
  const encode = (value: object) => Buffer.from(JSON.stringify(value)).toString("base64url");
  return `${encode({ alg: "none" })}.${encode({
    account_id: accountId,
    exp: Math.floor(Date.now() / 1000) + 3600,
    preferred_username: username,
  })}.signature`;
}

async function seedToken(page: Page, accountId = actorA, username = "actor-a", refreshToken?: string) {
  await page.addInitScript(({ accessToken, subject, preferredUsername, storedRefreshToken }) => {
    const authority = "http://localhost:8081/realms/vehicle-management";
    const clientId = "vehicle-management-frontend";
    const storedUser = {
      access_token: accessToken,
      expires_at: Math.floor(Date.now() / 1000) + 3600,
      profile: {
        aud: clientId,
        exp: Math.floor(Date.now() / 1000) + 3600,
        iat: Math.floor(Date.now() / 1000),
        iss: authority,
        preferred_username: preferredUsername,
        sub: subject,
      },
      scope: "openid profile email roles",
      token_type: "Bearer",
    };
    if (storedRefreshToken) Object.assign(storedUser, { refresh_token: storedRefreshToken });
    sessionStorage.setItem(`oidc.user:${authority}:${clientId}`, JSON.stringify(storedUser));
  }, {
    accessToken: token(accountId, username),
    preferredUsername: username,
    storedRefreshToken: refreshToken,
    subject: accountId,
  });
}

async function mockOidcRefresh(
  page: Page,
  onTokenRequest: () => void,
  renewedAccessToken = token(actorA, "actor-a-renewed"),
) {
  const authority = "http://localhost:8081/realms/vehicle-management";
  await page.route(`${authority}/.well-known/openid-configuration`, (route) => route.fulfill({
    contentType: "application/json",
    headers: { "Access-Control-Allow-Origin": "*" },
    body: JSON.stringify({
      authorization_endpoint: `${authority}/protocol/openid-connect/auth`,
      end_session_endpoint: `${authority}/protocol/openid-connect/logout`,
      issuer: authority,
      jwks_uri: `${authority}/protocol/openid-connect/certs`,
      token_endpoint: `${authority}/protocol/openid-connect/token`,
    }),
  }));
  await page.route(`${authority}/protocol/openid-connect/token`, (route) => {
    onTokenRequest();
    return route.fulfill({
      contentType: "application/json",
      headers: { "Access-Control-Allow-Origin": "*" },
      body: JSON.stringify({
        access_token: renewedAccessToken,
        expires_in: 3600,
        refresh_token: "refresh-b",
        scope: "openid profile email roles",
        token_type: "Bearer",
      }),
    });
  });
}

async function mockProfile(page: Page, status = 200) {
  await page.route(profileUrl, (route) => route.fulfill({
    contentType: "application/json",
    status,
    body: JSON.stringify(status === 200
      ? envelope({ onboardingRequired: false, profile: { fullName: "Presentation name" } })
      : { message: "profile failed" }),
  }));
}

async function mockAccess(page: Page, value: ReturnType<typeof access>, status = 200) {
  await page.route(accessUrl, (route) => route.fulfill({
    contentType: "application/json",
    status,
    body: JSON.stringify(status === 200 ? envelope(value) : { message: "access failed" }),
  }));
}

async function openWithResolvedAccess(page: Page, value = access()) {
  await seedToken(page, value.accountId, value.username);
  await mockProfile(page);
  await mockAccess(page, value);
  await page.goto("/tests/auth-access-harness.html");
  await expect(page.getByTestId("status")).toHaveText("ready");
}

test.beforeEach(async ({ page }) => {
  await page.routeWebSocket("**/ws", (socket) => socket.close());
  await page.route(notificationsUrl, (route) => {
    const pathname = new URL(route.request().url()).pathname;
    const data = pathname.endsWith("/unread/count") ? { unreadCount: 0 } : [];
    return route.fulfill({ contentType: "application/json", body: JSON.stringify(envelope(data)) });
  });
});

for (const roleCode of ["PARKING_MANAGER", "EMPLOYEE"]) {
  test(`${roleCode} sees the parking assignment explanation until assigned`, async ({ page }) => {
    await page.route("**/vehicle-management/api/**", (route) => route.fulfill({
      contentType: "application/json",
      body: JSON.stringify(envelope(new URL(route.request().url()).pathname.includes("/administrative-divisions/") ? [] : null)),
    }));
    await seedToken(page);
    await mockProfile(page);
    await mockAccess(page, access({
      roleCode,
      accessState: "ORGANIZATION_ACCESS_REQUIRED",
      requiredAction: "CONTACT_ORGANIZATION_ADMIN",
      permissionCodes: [],
    }));
    await page.goto("/admin/profile");
    const warning = page.getByRole("status").filter({ hasText: "Bạn chưa được phân công vào bãi xe." });
    await expect(warning).toBeVisible();
    await expect(warning).toContainText("Vui lòng chờ quản trị viên phân công để sử dụng các chức năng.");
    await expect(page.getByLabel("CoParking admin sidebar")).toHaveCount(0);

    await mockAccess(page, access({ roleCode }));
    await page.reload();
    await expect(page.getByRole("heading", { name: "Thông tin tài khoản", exact: true })).toBeVisible();
    await expect(warning).toHaveCount(0);
    await expect(page.getByLabel("CoParking admin sidebar")).toBeVisible();
  });
}

test("pending approval does not show a parking assignment explanation", async ({ page }) => {
  await page.route("**/vehicle-management/api/**", (route) => route.fulfill({
    contentType: "application/json",
    body: JSON.stringify(envelope(new URL(route.request().url()).pathname.includes("/administrative-divisions/") ? [] : null)),
  }));
  await seedToken(page);
  await mockProfile(page);
  await mockAccess(page, access({
    roleCode: "EMPLOYEE",
    accessState: "PENDING_APPROVAL",
    requiredAction: "WAIT_FOR_APPROVAL",
    permissionCodes: [],
  }));
  await page.goto("/admin/profile");
  await expect(page.getByRole("heading", { name: "Thông tin tài khoản", exact: true })).toBeVisible();
  await expect(page.getByText("Bạn chưa được phân công vào bãi xe.", { exact: false })).toHaveCount(0);
});

test("1 fresh login resolves current-access before exposing permissions", async ({ page }) => {
  await mockProfile(page);
  await mockAccess(page, access());
  await page.goto("/tests/auth-access-harness.html");
  await page.getByTestId("fresh-login").click();
  await expect(page.getByTestId("status")).toHaveText("ready");
  await expect(page.getByTestId("permissions")).toHaveText("DASHBOARD_READ_ALL");
});

test("2 reload with a token remains unresolved while current-access is pending", async ({ page }) => {
  await seedToken(page);
  await mockProfile(page);
  let release!: () => void;
  const gate = new Promise<void>((resolve) => { release = resolve; });
  await page.route(accessUrl, async (route) => {
    await gate;
    await route.fulfill({ contentType: "application/json", body: JSON.stringify(envelope(access())) });
  });
  await page.goto("/tests/auth-access-harness.html");
  await expect(page.getByTestId("status")).toHaveText("loading");
  await expect(page.getByTestId("permissions")).toHaveText("unresolved");
  release();
  await expect(page.getByTestId("status")).toHaveText("ready");
});

test("3 empty effective permissions is a resolved state, not a bootstrap error", async ({ page }) => {
  await openWithResolvedAccess(page, access({ permissionCodes: [], accessState: "NO_EFFECTIVE_PERMISSIONS" }));
  await expect(page.getByTestId("error")).toHaveText("none");
  await expect(page.getByTestId("permissions")).toHaveText("");
  await expect(page.getByTestId("can-dashboard")).toHaveText("false");
});

test("4 initial current-access 401 clears the session", async ({ page }) => {
  await seedToken(page);
  await mockProfile(page);
  await mockAccess(page, access(), 401);
  await page.goto("/tests/auth-access-harness.html");
  await expect(page.getByTestId("user")).toHaveText("none");
  await expect(page.getByTestId("token-present")).toHaveText("false");
});

test("5 initial current-access 403 fails closed without onboarding fallback", async ({ page }) => {
  await seedToken(page);
  let profileCalls = 0;
  await page.route(profileUrl, (route) => { profileCalls += 1; return route.abort(); });
  await mockAccess(page, access(), 403);
  await page.goto("/tests/auth-access-harness.html");
  await expect(page.getByTestId("status")).toHaveText("error");
  await expect(page.getByTestId("error")).toHaveText("forbidden");
  expect(profileCalls).toBe(0);
});

test("6 initial current-access timeout exposes a retryable error", async ({ page }) => {
  await seedToken(page);
  await mockProfile(page);
  await page.route(accessUrl, async (route) => {
    await new Promise((resolve) => setTimeout(resolve, 9_000));
    await route.fulfill({ contentType: "application/json", body: JSON.stringify(envelope(access())) }).catch(() => {});
  });
  await page.goto("/tests/auth-access-harness.html");
  await expect(page.getByTestId("error")).toHaveText("timeout", { timeout: 10_000 });
});

test("7 initial offline failure does not create an empty permission snapshot", async ({ page }) => {
  await seedToken(page);
  await mockProfile(page);
  await page.route(accessUrl, (route) => route.abort("internetdisconnected"));
  await page.goto("/tests/auth-access-harness.html");
  await expect(page.getByTestId("error")).toHaveText("offline");
  await expect(page.getByTestId("permissions")).toHaveText("unresolved");
});

test("8 initial 5xx is retryable and retry can recover", async ({ page }) => {
  await seedToken(page);
  await mockProfile(page);
  let calls = 0;
  await page.route(accessUrl, (route) => {
    calls += 1;
    return route.fulfill({ contentType: "application/json", status: calls === 1 ? 503 : 200,
      body: JSON.stringify(calls === 1 ? { message: "down" } : envelope(access())) });
  });
  await page.goto("/tests/auth-access-harness.html");
  await expect(page.getByTestId("status")).toHaveText("error");
  await page.getByTestId("retry").click();
  await expect(page.getByTestId("status")).toHaveText("ready");
});

test("9 malformed current-access fails closed as invalid-response", async ({ page }) => {
  await seedToken(page);
  await mockProfile(page);
  await page.route(accessUrl, (route) => route.fulfill({ contentType: "application/json",
    body: JSON.stringify(envelope({ permissionCodes: null })) }));
  await page.goto("/tests/auth-access-harness.html");
  await expect(page.getByTestId("error")).toHaveText("invalid-response");
});

test("10 non-auth profile failure preserves successful authorization", async ({ page }) => {
  await seedToken(page);
  await mockProfile(page, 500);
  await mockAccess(page, access());
  await page.goto("/tests/auth-access-harness.html");
  await expect(page.getByTestId("status")).toHaveText("ready");
  await expect(page.getByTestId("can-dashboard")).toHaveText("true");
});

test("11 profile 401 ends the session even after current-access succeeds", async ({ page }) => {
  await seedToken(page);
  await mockProfile(page, 401);
  await mockAccess(page, access());
  await page.goto("/tests/auth-access-harness.html");
  await expect(page.getByTestId("user")).toHaveText("none");
  await expect(page.getByTestId("token-present")).toHaveText("false");
});

test("12 logout aborts an in-flight bootstrap and prevents stale state publication", async ({ page }) => {
  await seedToken(page);
  await mockProfile(page);
  await page.route(accessUrl, async (route) => {
    await new Promise((resolve) => setTimeout(resolve, 500));
    await route.fulfill({ contentType: "application/json", body: JSON.stringify(envelope(access())) }).catch(() => {});
  });
  await page.goto("/tests/auth-access-harness.html");
  await page.getByTestId("logout").click();
  await page.waitForTimeout(650);
  await expect(page.getByTestId("user")).toHaveText("none");
  await expect(page.getByTestId("permissions")).toHaveText("unresolved");
});

test("13 responses arriving for an old user cannot overwrite a newer user", async ({ page }) => {
  await seedToken(page);
  await mockProfile(page);
  let calls = 0;
  await page.route(accessUrl, async (route) => {
    calls += 1;
    if (calls === 2) {
      await route.fulfill({ contentType: "application/json", body: JSON.stringify(envelope(access({
        accountId: actorB, username: "actor-b", accessRevision: "revision-b",
      }))) });
      return;
    }
    await new Promise((resolve) => setTimeout(resolve, 500));
    await route.fulfill({ contentType: "application/json", body: JSON.stringify(envelope(access())) }).catch(() => {});
  });
  await page.goto("/tests/auth-access-harness.html");
  await page.getByTestId("switch-b").click();
  await expect(page.getByTestId("user")).toHaveText("actor-b");
  await expect(page.getByTestId("revision")).toHaveText("revision-b");
  await page.waitForTimeout(600);
  await expect(page.getByTestId("user")).toHaveText("actor-b");
});

test("14 same revision does not replace the authorization snapshot", async ({ page }) => {
  await openWithResolvedAccess(page);
  await expect(page.getByTestId("snapshot-changes")).toHaveText("1");
  const before = await page.getByTestId("snapshot-changes").textContent();
  await page.getByTestId("refresh").click();
  await expect(page.getByTestId("status")).toHaveText("ready");
  await expect(page.getByTestId("snapshot-changes")).toHaveText(before ?? "1");
});

test("15 changed revision atomically replaces permissions", async ({ page }) => {
  await seedToken(page);
  await mockProfile(page);
  let calls = 0;
  await page.route(accessUrl, (route) => {
    calls += 1;
    const value = calls === 1 ? access() : access({ accessRevision: "revision-2", permissionCodes: ["ROLE_READ_ALL"] });
    return route.fulfill({ contentType: "application/json", body: JSON.stringify(envelope(value)) });
  });
  await page.goto("/tests/auth-access-harness.html");
  await expect(page.getByTestId("status")).toHaveText("ready");
  await page.getByTestId("refresh").click();
  await expect(page.getByTestId("permissions")).toHaveText("ROLE_READ_ALL");
  await expect(page.getByTestId("revision")).toHaveText("revision-2");
});

test("16 revoked current permission recalculates route access", async ({ page }) => {
  await seedToken(page);
  await mockProfile(page);
  let calls = 0;
  await page.route(accessUrl, (route) => {
    calls += 1;
    const value = calls === 1 ? access() : access({ accessRevision: "revision-2", permissionCodes: [], accessState: "NO_EFFECTIVE_PERMISSIONS" });
    return route.fulfill({ contentType: "application/json", body: JSON.stringify(envelope(value)) });
  });
  await page.goto("/tests/auth-access-harness.html");
  await expect(page.getByTestId("can-dashboard")).toHaveText("true");
  await page.getByTestId("refresh").click();
  await expect(page.getByTestId("can-dashboard")).toHaveText("false");
  await expect(page.getByTestId("landing")).toHaveText("/admin/profile");
});

test("17 locked account refresh moves to a safe route with no permission", async ({ page }) => {
  await seedToken(page);
  await mockProfile(page);
  let calls = 0;
  await page.route(accessUrl, (route) => {
    calls += 1;
    const value = calls === 1 ? access() : access({ accountStatus: "LOCKED", accessRevision: "locked",
      accessState: "ACCOUNT_LOCKED", requiredAction: "CONTACT_ADMIN", permissionCodes: [] });
    return route.fulfill({ contentType: "application/json", body: JSON.stringify(envelope(value)) });
  });
  await page.goto("/tests/auth-access-harness.html");
  await expect(page.getByTestId("status")).toHaveText("ready");
  await page.getByTestId("refresh").click();
  await expect(page.getByTestId("landing")).toHaveText("/admin/profile");
  await expect(page.getByTestId("permissions")).toHaveText("");
});

test("18 transient background refresh failure keeps last-known permissions as stale", async ({ page }) => {
  await seedToken(page);
  await mockProfile(page);
  let calls = 0;
  await page.route(accessUrl, (route) => {
    calls += 1;
    return route.fulfill({ contentType: "application/json", status: calls === 1 ? 200 : 503,
      body: JSON.stringify(calls === 1 ? envelope(access()) : { message: "temporary" }) });
  });
  await page.goto("/tests/auth-access-harness.html");
  await expect(page.getByTestId("status")).toHaveText("ready");
  await page.getByTestId("refresh").click();
  await expect(page.getByTestId("status")).toHaveText("stale");
  await expect(page.getByTestId("permissions")).toHaveText("DASHBOARD_READ_ALL");
});

test("19 access-affecting mutation invalidates and refreshes immediately", async ({ page }) => {
  await seedToken(page);
  await mockProfile(page);
  let calls = 0;
  await page.route(accessUrl, (route) => {
    calls += 1;
    const value = calls === 1 ? access() : access({ accessRevision: "post-mutation", permissionCodes: ["ROLE_READ_ALL"] });
    return route.fulfill({ contentType: "application/json", body: JSON.stringify(envelope(value)) });
  });
  await page.goto("/tests/auth-access-harness.html");
  await expect(page.getByTestId("status")).toHaveText("ready");
  await page.getByTestId("invalidate").click();
  await expect(page.getByTestId("revision")).toHaveText("post-mutation");
  expect(calls).toBe(2);
});

test("20 custom role with effective permission receives the same route access", async ({ page }) => {
  await openWithResolvedAccess(page, access({ roleCode: "CUSTOM_FLEET_OPERATOR" }));
  await expect(page.getByTestId("can-dashboard")).toHaveText("true");
  await expect(page.getByTestId("landing")).toHaveText("/admin/dashboard");
});

for (const roleCode of ["SYSTEM_ADMIN", "CUSTOM_PLATFORM"]) {
  test(`platform scope prioritizes admin landing over customer grants for ${roleCode}`, async ({ page }) => {
    await openWithResolvedAccess(page, access({ roleCode, customerContext: true,
      permissionCodes: ["PARKING_SCOPE_PLATFORM", "DASHBOARD_READ_ALL", "ACCOUNT_READ_ALL",
        "USER_PROFILE_READ_ALL", "CUSTOMER_VEHICLE_READ_ALL", "SUBSCRIPTION_READ_ALL"] }));
    await expect(page.getByTestId("can-dashboard")).toHaveText("true");
    await expect(page.getByTestId("can-customer-vehicles")).toHaveText("true");
    await expect(page.getByTestId("landing")).toHaveText("/admin/dashboard");
    await expect(page.getByTestId("profile-route")).toHaveText("/admin/profile");
    await page.reload();
    await expect(page.getByTestId("landing")).toHaveText("/admin/dashboard");
  });
}

test("platform scope keeps admin landing even with an approved customer profile", async ({ page }) => {
  await openWithResolvedAccess(page, access({ roleCode: "CUSTOM_PLATFORM", customerContext: true,
    customerStatus: "ACTIVE", customerApprovalStatus: "APPROVED",
    permissionCodes: ["PARKING_SCOPE_PLATFORM", "DASHBOARD_READ_ALL", "USER_PROFILE_READ_ALL",
      "CUSTOMER_VEHICLE_READ_ALL", "SUBSCRIPTION_READ_ALL"] }));
  await expect(page.getByTestId("landing")).toHaveText("/admin/dashboard");
  await expect(page.getByTestId("profile-route")).toHaveText("/admin/profile");
});

test("21 role labels never grant missing permission or missing partner scope", async ({ page }) => {
  await openWithResolvedAccess(page, access({ roleCode: "SYSTEM_ADMIN", permissionCodes: [], accessState: "NO_EFFECTIVE_PERMISSIONS" }));
  await expect(page.getByTestId("can-dashboard")).toHaveText("false");

  await page.unroute(accessUrl);
  await mockAccess(page, access({ roleCode: "PARTNER_ADMIN", permissionCodes: [], accessState: "ORGANIZATION_ACCESS_REQUIRED",
    requiredAction: "CONTACT_ORGANIZATION_ADMIN", accessRevision: "partner-no-scope" }));
  await page.getByTestId("invalidate").click();
  await expect(page.getByTestId("revision")).toHaveText("partner-no-scope");
  await expect(page.getByTestId("can-dashboard")).toHaveText("false");
});

test("22 concurrent 401 responses share one OIDC refresh operation", async ({ page }) => {
  await seedToken(page, actorA, "actor-a", "refresh-a");
  await mockProfile(page);
  await mockAccess(page, access());
  let tokenRequests = 0;
  const renewedAccessToken = token(actorA, "actor-a-renewed");
  await mockOidcRefresh(page, () => { tokenRequests += 1; }, renewedAccessToken);
  let apiRequests = 0;
  await page.route("**/vehicle-management/api/test-renew", (route) => {
    apiRequests += 1;
    const authorization = route.request().headers().authorization ?? "";
    const renewed = authorization === `Bearer ${renewedAccessToken}`;
    return route.fulfill({
      contentType: "application/json",
      status: renewed ? 200 : 401,
      body: JSON.stringify(renewed ? { ok: true } : { message: "expired" }),
    });
  });
  await page.goto("/tests/auth-access-harness.html");
  await expect(page.getByTestId("status")).toHaveText("ready");
  await page.getByTestId("request-twice").click();
  await expect(page.getByTestId("request-result")).toHaveText("success");
  expect(tokenRequests).toBe(1);
  expect(apiRequests).toBe(4);
});

test("23 a request is retried at most once after successful renewal", async ({ page }) => {
  await seedToken(page, actorA, "actor-a", "refresh-a");
  await mockProfile(page);
  await mockAccess(page, access());
  let tokenRequests = 0;
  await mockOidcRefresh(page, () => { tokenRequests += 1; });
  let apiRequests = 0;
  await page.route("**/vehicle-management/api/test-renew", (route) => {
    apiRequests += 1;
    return route.fulfill({ contentType: "application/json", status: 401, body: JSON.stringify({ message: "denied" }) });
  });
  await page.goto("/tests/auth-access-harness.html");
  await expect(page.getByTestId("status")).toHaveText("ready");
  await page.getByTestId("request-once").click();
  await expect(page.getByTestId("request-result")).toHaveText("error:401");
  expect(tokenRequests).toBe(1);
  expect(apiRequests).toBe(2);
});

test("24 a 403 response never triggers token renewal", async ({ page }) => {
  await seedToken(page, actorA, "actor-a", "refresh-a");
  await mockProfile(page);
  await mockAccess(page, access());
  let tokenRequests = 0;
  await mockOidcRefresh(page, () => { tokenRequests += 1; });
  let apiRequests = 0;
  await page.route("**/vehicle-management/api/test-renew", (route) => {
    apiRequests += 1;
    return route.fulfill({ contentType: "application/json", status: 403, body: JSON.stringify({ message: "forbidden" }) });
  });
  await page.goto("/tests/auth-access-harness.html");
  await expect(page.getByTestId("status")).toHaveText("ready");
  await page.getByTestId("request-once").click();
  await expect(page.getByTestId("request-result")).toHaveText("error:403");
  expect(tokenRequests).toBe(0);
  expect(apiRequests).toBe(1);
});

test("25 persisted access invalidation refreshes authorization without opening the bell", async ({ page }) => {
  await seedToken(page);
  let profileCalls = 0;
  await page.route(profileUrl, (route) => {
    profileCalls += 1;
    return route.fulfill({
      contentType: "application/json",
      body: JSON.stringify(envelope({
        onboardingRequired: false,
        profile: { fullName: profileCalls === 1 ? "Before approval" : "Updated name" },
      })),
    });
  });
  let accessCalls = 0;
  await page.route(accessUrl, (route) => {
    accessCalls += 1;
    const value = accessCalls === 1
      ? access()
      : access({ accessRevision: "notification-revision", permissionCodes: ["ROLE_READ_ALL"] });
    return route.fulfill({ contentType: "application/json", body: JSON.stringify(envelope(value)) });
  });
  await page.route("**/vehicle-management/api/notifications?**", (route) => route.fulfill({
    contentType: "application/json",
    body: JSON.stringify(envelope([{
      broadcastId: null,
      channel: "WEB",
      createdAt: new Date().toISOString(),
      message: "Quyền truy cập đã thay đổi.",
      notificationId: "00000000-0000-0000-0000-000000000025",
      notificationType: "ACCOUNT_ACCESS_CHANGED",
      readAt: null,
      redirectUrl: null,
      relatedId: actorA,
      relatedSchema: "iam",
      relatedTable: "accounts",
      sentAt: new Date().toISOString(),
      status: "SENT",
      title: "Cập nhật quyền truy cập",
    }])),
  }));

  await page.goto("/tests/auth-access-harness.html");

  await expect(page.getByTestId("revision")).toHaveText("notification-revision");
  await expect(page.getByTestId("permissions")).toHaveText("ROLE_READ_ALL");
  await expect(page.getByTestId("full-name")).toHaveText("Updated name");
  await expect(page.getByTestId("profile-version")).toHaveText("1");
  expect(accessCalls).toBe(2);
  expect(profileCalls).toBeGreaterThanOrEqual(2);

  await page.getByTestId("reload-notifications").click();
  await page.waitForTimeout(100);
  expect(accessCalls).toBe(2);
});

test("26 pending custom-role customer may browse the client with support-only private routes", async ({ page }) => {
  await openWithResolvedAccess(page, access({
    accountStatus: "PENDING",
    accessRevision: "pending-support",
    accessState: "PENDING_APPROVAL",
    customerApprovalStatus: "PENDING",
    customerStatus: "ACTIVE",
    onboardingRequired: true,
    permissionCodes: ["SUPPORT_TICKET_READ_OWN", "CHAT_CONVERSATION_READ_OWN"],
    requiredAction: "WAIT_FOR_APPROVAL",
    roleCode: "CUSTOM_SUPPORT_APPLICANT",
  }));

  await expect(page.getByTestId("landing")).toHaveText("/");
  await expect(page.getByTestId("profile-route")).toHaveText("/customer/profile");
  await expect(page.getByTestId("can-customer-support")).toHaveText("true");
  await expect(page.getByTestId("can-customer-chat")).toHaveText("true");
  await expect(page.getByTestId("can-restricted-customer-support")).toHaveText("true");
  await expect(page.getByTestId("can-restricted-customer-chat")).toHaveText("true");
  await expect(page.getByTestId("can-restricted-customer-vehicles")).toHaveText("false");
  await expect(page.getByTestId("can-customer-vehicles")).toHaveText("false");
  await expect(page.getByTestId("can-customer-wallet")).toHaveText("false");
  await expect(page.getByTestId("can-dashboard")).toHaveText("false");
});

test("27 rejected custom-role customer may browse the client and correct their profile", async ({ page }) => {
  await openWithResolvedAccess(page, access({
    accountStatus: "PENDING",
    accessRevision: "rejected-support",
    accessState: "CUSTOMER_APPROVAL_REQUIRED",
    customerApprovalStatus: "REJECTED",
    customerStatus: "ACTIVE",
    onboardingRequired: true,
    permissionCodes: ["SUPPORT_TICKET_READ_OWN", "CHAT_CONVERSATION_READ_OWN"],
    requiredAction: "SUBMIT_FOR_APPROVAL",
    roleCode: "ANOTHER_CUSTOM_SUPPORT_ROLE",
  }));

  await expect(page.getByTestId("landing")).toHaveText("/");
  await expect(page.getByTestId("profile-route")).toHaveText("/customer/profile");
  await expect(page.getByTestId("can-customer-support")).toHaveText("true");
  await expect(page.getByTestId("can-customer-chat")).toHaveText("true");
  await expect(page.getByTestId("can-restricted-customer-support")).toHaveText("true");
  await expect(page.getByTestId("can-restricted-customer-chat")).toHaveText("true");
  await expect(page.getByTestId("can-restricted-customer-vehicles")).toHaveText("false");
  await expect(page.getByTestId("can-customer-vehicles")).toHaveText("false");
  await expect(page.getByTestId("can-customer-wallet")).toHaveText("false");
  await expect(page.getByTestId("can-dashboard")).toHaveText("false");
});

test("notification groups count all role-visible unread beyond the 20 item preview", async ({ page }) => {
  let readAll = false;
  await page.route(notificationsUrl, (route) => {
    const path = new URL(route.request().url()).pathname;
    if (route.request().method() === "PATCH") readAll = true;
    const data = path.endsWith("/unread/count")
      ? { unreadCount: readAll ? 0 : 56, unreadCountByType: readAll ? {} : {
        SUBSCRIPTION_REQUESTED: 22, SUPPORT_TICKET_RESPONDED: 29, ACCOUNT_ACCESS_CHANGED: 5,
      } }
      : Array.from({ length: 20 }, (_, i) => ({
        notificationId: `notification-${i}`, channel: "WEB",
        notificationType: i < 5 ? "SUBSCRIPTION_REQUESTED" : "SUPPORT_TICKET_RESPONDED",
        title: `Visible notification ${i}`, message: "Personal notification", status: readAll ? "READ" : "SENT",
        readAt: readAll ? new Date().toISOString() : null, relatedSchema: null, relatedTable: null,
        relatedId: null, redirectUrl: null, createdAt: new Date().toISOString(),
      }));
    return route.fulfill({ contentType: "application/json", body: JSON.stringify(envelope(data)) });
  });
  await openWithResolvedAccess(page, access({ roleCode: "CUSTOMER", permissionCodes: ["SUPPORT_TICKET_READ_OWN"] }));
  const bell = page.getByRole("button", { name: "Thông báo", exact: true });
  await expect(bell).toHaveText("56");
  await bell.click();
  await expect(page.getByRole("button", { name: /Hệ thống & dịch vụ/ })).toContainText("22");
  await expect(page.getByRole("button", { name: /Vận hành bãi xe/ })).toContainText("29");
  await expect(page.getByRole("button", { name: /Tài khoản & phê duyệt/ })).toContainText("5");
  await page.getByRole("button", { name: "Đã đọc tất cả" }).click();
  await expect(bell).toHaveText("");
  await expect(page.getByText("Tất cả đã đọc", { exact: true })).toBeVisible();
});

test("notification counts refresh when role changes for the same account", async ({ page }) => {
  let customer = false;
  await page.route(accessUrl, (route) => route.fulfill({ contentType: "application/json", body: JSON.stringify(envelope(
    access({ accessRevision: customer ? "customer-revision" : "employee-revision",
      roleCode: customer ? "CUSTOMER" : "EMPLOYEE",
      permissionCodes: customer ? ["SUPPORT_TICKET_READ_OWN"] : ["PARKING_SCOPE_ASSIGNED"],
    }),
  )) }));
  await page.route(notificationsUrl, (route) => {
    const path = new URL(route.request().url()).pathname;
    const data = path.endsWith("/unread/count")
      ? { unreadCount: customer ? 0 : 1, unreadCountByType: customer ? {} : { PRICE_RULE_CHANGED: 1 } }
      : customer ? [] : [{ notificationId: "old-price-notice", notificationType: "PRICE_RULE_CHANGED",
        title: "Internal price notification", message: "Staff only", channel: "WEB", status: "SENT", readAt: null }];
    return route.fulfill({ contentType: "application/json", body: JSON.stringify(envelope(data)) });
  });
  await seedToken(page);
  await mockProfile(page);
  await page.goto("/tests/auth-access-harness.html");
  const bell = page.getByRole("button", { name: "Thông báo", exact: true });
  await expect(bell).toHaveText("1");
  customer = true;
  await page.getByTestId("invalidate").click();
  await expect(page.getByTestId("revision")).toHaveText("customer-revision");
  await expect(bell).toHaveText("");
  await bell.click();
  await expect(page.getByText("Internal price notification", { exact: true })).toHaveCount(0);
});

test("replayed realtime notifications do not increment the authoritative unread count", async ({ page }) => {
  let socket: WebSocketRoute | undefined;
  let subscriptionId = "";
  let countRequests = 0;
  await page.routeWebSocket("**/ws", (connected) => {
    socket = connected;
    connected.onMessage((message) => {
      const frame = String(message);
      if (frame.startsWith("CONNECT")) connected.send("CONNECTED\nversion:1.2\nheart-beat:0,0\n\n\u0000");
      if (frame.startsWith("SUBSCRIBE")) subscriptionId = /\nid:([^\n]+)/.exec(frame)?.[1] ?? "";
    });
  });
  await page.route(notificationsUrl, (route) => {
    const counting = new URL(route.request().url()).pathname.endsWith("/unread/count");
    if (counting) countRequests += 1;
    return route.fulfill({ contentType: "application/json", body: JSON.stringify(envelope(counting
      ? { unreadCount: 56, unreadCountByType: { SUPPORT_TICKET_RESPONDED: 56 } } : [])) });
  });
  await openWithResolvedAccess(page);
  const bell = page.getByRole("button", { name: "Thông báo", exact: true });
  await expect(bell).toHaveText("56");
  await expect.poll(() => subscriptionId).not.toBe("");
  const previousRequests = countRequests;
  const notification = { notificationId: "older-unread-already-counted", channel: "WEB",
    notificationType: "SUPPORT_TICKET_RESPONDED", status: "SENT", title: "Older notification",
    message: "Already included in the total", readAt: null };
  for (let i = 0; i < 2; i++) socket!.send(`MESSAGE\nsubscription:${subscriptionId}\nmessage-id:replay-${i}\n\n${JSON.stringify(notification)}\u0000`);
  await expect.poll(() => countRequests).toBeGreaterThan(previousRequests);
  await expect(bell).toHaveText("56");
});

test("28 approval and revoke refresh effective routes without a reload", async ({ page }) => {
  await seedToken(page);
  await mockProfile(page);
  let calls = 0;
  await page.route(accessUrl, (route) => {
    calls += 1;
    const value = calls === 1
      ? access({
        accountStatus: "PENDING",
        accessRevision: "before-approval",
        accessState: "PENDING_APPROVAL",
        customerApprovalStatus: "PENDING",
        customerStatus: "ACTIVE",
        onboardingRequired: true,
        permissionCodes: ["SUPPORT_TICKET_READ_OWN"],
        requiredAction: "WAIT_FOR_APPROVAL",
        roleCode: "CUSTOM_CUSTOMER_ROLE",
      })
      : calls === 2
        ? access({
          accessRevision: "after-approval",
          accessState: "ACTIVE",
          customerApprovalStatus: "APPROVED",
          customerStatus: "ACTIVE",
          onboardingRequired: false,
          permissionCodes: ["SUPPORT_TICKET_READ_OWN", "CUSTOMER_VEHICLE_READ_OWN", "WALLET_READ_OWN"],
          requiredAction: null,
          roleCode: "CUSTOM_CUSTOMER_ROLE",
        })
        : access({
          accessRevision: "after-revoke",
          accessState: "CUSTOMER_INACTIVE",
          customerApprovalStatus: "APPROVED",
          customerStatus: "INACTIVE",
          permissionCodes: [],
          requiredAction: "CONTACT_ADMIN",
          roleCode: "CUSTOM_CUSTOMER_ROLE",
        });
    return route.fulfill({ contentType: "application/json", body: JSON.stringify(envelope(value)) });
  });
  await page.goto("/tests/auth-access-harness.html");

  await expect(page.getByTestId("can-customer-support")).toHaveText("true");
  await expect(page.getByTestId("can-customer-vehicles")).toHaveText("false");
  await page.getByTestId("invalidate").click();
  await expect(page.getByTestId("revision")).toHaveText("after-approval");
  await expect(page.getByTestId("can-customer-vehicles")).toHaveText("true");
  await expect(page.getByTestId("can-customer-wallet")).toHaveText("true");

  await page.getByTestId("invalidate").click();
  await expect(page.getByTestId("revision")).toHaveText("after-revoke");
  await expect(page.getByTestId("landing")).toHaveText("/customer/profile");
  await expect(page.getByTestId("can-customer-support")).toHaveText("false");
  await expect(page.getByTestId("can-restricted-customer-support")).toHaveText("false");
  await expect(page.getByTestId("can-customer-vehicles")).toHaveText("false");
  await expect(page.getByTestId("can-customer-wallet")).toHaveText("false");
});
