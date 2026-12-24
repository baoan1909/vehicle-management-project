import { expect, test, type Page } from "@playwright/test";
import { randomUUID } from "node:crypto";
import { mergeProfileDraft } from "../src/shared/utils/mergeProfileDraft";

// Keep fixtures self-contained instead of depending on a local QA export.
const roles = ["SYSTEM_ADMIN", "PARTNER_ADMIN", "PARKING_MANAGER", "EMPLOYEE", "CUSTOMER"].map((code) => ({
  code,
  permissions: ["USER_PROFILE_READ_OWN", "USER_PROFILE_UPDATE_OWN", "SUPPORT_TICKET_READ_OWN",
    ...(code === "SYSTEM_ADMIN" ? ["ACCOUNT_READ_ALL", "ACCOUNT_CREATE_ALL", "ROLE_READ_ALL", "PARKING_SCOPE_PLATFORM"] : []),
    ...(code === "PARTNER_ADMIN" ? ["PARKING_SCOPE_PARTNER"] : []),
    ...(code === "PARKING_MANAGER" || code === "EMPLOYEE" ? ["PARKING_SCOPE_ASSIGNED"] : []),
  ],
}));
const envelope = (data: unknown) => ({ data, success: true, message: "ok", timestamp: new Date().toISOString() });
const png = Buffer.from("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jRZkAAAAASUVORK5CYII=", "base64");
type Stage = "NOT_SUBMITTED" | "PENDING" | "REJECTED" | "APPROVED";

async function actor(page: Page, role: string, stage: Stage = "PENDING", options: { missingBirth?: boolean; missingGender?: boolean; noAvatar?: boolean } = {}) {
  const id = randomUUID(), requestId = randomUUID();
  const permissions = roles.find((item) => item.code === role)!.permissions;
  let revision = 3, serverName = "QA Initial", organizationName = "QA Organization";
  let avatarFails = false, createFails = false;
  const writes: Array<{ path: string; body: Record<string, unknown> }> = [];
  const errors: string[] = [];
  page.on("pageerror", (error) => errors.push(error.message));
  const profile = () => ({
    onboardingRequired: stage === "NOT_SUBMITTED" || (role === "PARTNER_ADMIN" && stage !== "APPROVED"),
    account: { accountId: id, roleCode: role, accountStatus: "ACTIVE", username: "qa-profile", email: "qa@qa.invalid", emailVerified: true, permissionCodes: permissions },
    profile: { userProfileId: randomUUID(), userProfileStatus: "ACTIVE", fullName: serverName, phoneNumber: "0901234567", dateOfBirth: options.missingBirth ? "" : "1995-01-01", gender: options.missingGender ? "" : "Nam", identifyCard: "079095000123", avatarUrl: options.noAvatar ? undefined : "/assets/admin/dist/img/avatar5.png", provinceCode: "79", wardCode: "26734", addressDetail: "12 Đường A" },
    employee: role === "EMPLOYEE" || role === "PARKING_MANAGER" ? { employeeId: randomUUID(), employeeStatus: stage === "APPROVED" ? "ACTIVE" : "INACTIVE" } : null,
    customer: role === "CUSTOMER" ? { customerId: id, customerStatus: stage === "APPROVED" ? "ACTIVE" : "INACTIVE", customerApprovalStatus: stage === "NOT_SUBMITTED" ? "PENDING" : stage, customerType: "REGISTERED" } : null,
    organization: role === "PARTNER_ADMIN" ? { organizationCode: "QA_ORG", organizationName, provinceCode: "79", wardCode: "26734", addressDetail: "25 Đường B" } : null,
    partnerApplication: role === "PARTNER_ADMIN" && stage !== "NOT_SUBMITTED" ? { approvalRequestId: requestId, approvalStatus: stage } : null,
    pendingReview: stage === "PENDING" ? { approvalRequestId: requestId, reviewRevision: revision } : null,
  });
  const approval = () => ({ request: { approvalRequestId: requestId, approvalRequestStatus: stage, reviewRevision: revision, note: stage === "REJECTED" ? "Bổ sung thông tin" : null } });
  await page.addInitScript(({ id }) => {
    const authority = "http://localhost:8081/realms/vehicle-management";
    const encode = (value: object) => btoa(JSON.stringify(value)).replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
    const exp = Math.floor(Date.now() / 1000) + 3600;
    const profile = { iss: authority, aud: "vehicle-management-frontend", sub: id, exp, iat: exp - 3600, preferred_username: "qa-profile" };
    sessionStorage.setItem(`oidc.user:${authority}:vehicle-management-frontend`, JSON.stringify({ access_token: `${encode({ alg: "none" })}.${encode({ ...profile, account_id: id })}.signature`, expires_at: exp, profile, scope: "openid profile email roles", token_type: "Bearer" }));
  }, { id });
  await page.route("**/vehicle-management/api/**", async (route) => {
    const request = route.request();
    const path = new URL(request.url()).pathname.replace("/vehicle-management/api", "");
    let data: unknown = [];
    if (request.method() !== "GET") {
      const body = request.headers()["content-type"]?.includes("application/json") ? request.postDataJSON() : {};
      writes.push({ path, body });
      if (path.endsWith("/profile/avatar")) {
        if (avatarFails) return route.fulfill({ status: 503, json: { success: false, message: "Upload failed" } });
        data = profile();
      } else if (path.endsWith("/accounts/profile")) {
        if (stage === "PENDING" && body.expectedReviewRevision !== revision) return route.fulfill({ status: 409, json: { success: false, message: "Hồ sơ đã được cập nhật. Vui lòng tải lại." } });
        serverName = body.fullName ?? serverName;
        organizationName = body.organizationName ?? organizationName;
        if (stage === "PENDING") revision++;
        data = profile();
      } else if (path.endsWith("/accounts/onboarding") || path.endsWith("/me/resubmit")) {
        stage = "PENDING";
        data = path.endsWith("/accounts/onboarding") ? profile() : approval();
      } else if (path.endsWith("/provisioned")) {
        if (createFails) return route.fulfill({ status: 409, json: { success: false, message: "Username already exists" } });
        data = { account: { accountId: randomUUID(), username: body.username, email: body.email, accountStatus: "ACTIVE" }, role: null, lifecycle: { operationalAccessState: "ROLE_DISABLED" } };
      } else return route.fulfill({ status: 403, json: { message: "Unexpected write in test" } });
    } else if (path.endsWith("/accounts/current-access")) {
      data = { accountId: id, accountStatus: "ACTIVE", roleCode: role, username: "qa-profile", permissionCodes: permissions, onboardingRequired: stage === "NOT_SUBMITTED", accessState: stage === "APPROVED" ? "ACTIVE" : "PENDING_APPROVAL", accessRevision: "qa-access", requiredAction: null,
        customerStatus: role === "CUSTOMER" ? (stage === "APPROVED" ? "ACTIVE" : "INACTIVE") : null,
        customerApprovalStatus: role === "CUSTOMER" ? (stage === "NOT_SUBMITTED" ? "PENDING" : stage) : null };
    } else if (path.endsWith("/accounts/onboarding")) data = profile();
    else if (path.includes("/approval-requests/") && path.endsWith("/me")) {
      if (stage === "NOT_SUBMITTED") return route.fulfill({ status: 404, json: { message: "No request" } });
      data = approval();
    } else if (path.endsWith("/partner-registrations/me")) {
      if (stage === "NOT_SUBMITTED") return route.fulfill({ status: 404, json: { message: "No request" } });
      data = { approvalRequestId: requestId, status: stage, reviewRevision: revision, organizationCode: "QA_ORG", organizationName, submittedAt: "2026-12-01T00:00:00Z" };
    } else if (path.endsWith("/unread/count")) data = { unreadCount: 0 };
    else if (path.endsWith("/avatar-status")) data = null;
    else if (path.includes("/active-guide") || path.includes("/deletion/")) data = null;
    return route.fulfill({ json: envelope(data) });
  });
  return { writes, errors, requestId, get revision() { return revision; }, remoteEdit() { revision++; serverName = "QA Remote Edit"; }, failAvatar() { avatarFails = true; }, failCreate() { createFails = true; }, setStage(value: Stage) { stage = value; } };
}

for (const role of ["SYSTEM_ADMIN", "PARTNER_ADMIN", "PARKING_MANAGER", "EMPLOYEE", "CUSTOMER"]) {
  const path = role === "CUSTOMER" ? "/customer/profile" : "/admin/profile";
  test(`${role}: avatar preserves draft, pending update rejects stale version and saves after reload`, async ({ page }) => {
    const fixture = await actor(page, role);
    await page.goto(path);
    const name = page.getByLabel("Họ và tên", { exact: true });
    await expect(name).toHaveValue("QA Initial");
    await name.fill("QA Local Draft");
    if (role === "PARTNER_ADMIN") await page.getByLabel("Tên đơn vị", { exact: true }).fill("QA Organization Draft");
    fixture.remoteEdit();
    await page.locator('input[type="file"]').first().setInputFiles({ name: "avatar.png", mimeType: "image/png", buffer: png });
    await expect(page.getByText(/Ảnh đại diện đã được gửi duyệt/).first()).toBeVisible();
    await expect(name).toHaveValue("QA Local Draft");
    if (role === "PARTNER_ADMIN") await expect(page.getByLabel("Tên đơn vị", { exact: true })).toHaveValue("QA Organization Draft");
    await page.getByRole("button", { name: /Cập nhật hồ sơ chờ duyệt/ }).first().click();
    await expect(page.getByText(/Hồ sơ đã được cập nhật. Vui lòng tải lại/).first()).toBeVisible();
    await expect(name).toHaveValue("QA Local Draft");
    expect(fixture.writes.find((item) => item.path.endsWith("/accounts/profile"))?.body.expectedReviewRevision).toBe(3);
    await page.reload();
    await expect(name).toHaveValue("QA Remote Edit");
    await name.fill("QA Confirmed Update");
    await page.getByRole("button", { name: /Cập nhật hồ sơ chờ duyệt/ }).first().click();
    await expect(page.getByText("Đã cập nhật hồ sơ chờ duyệt.", { exact: true }).first()).toBeVisible();
    expect(fixture.revision).toBe(5);
    expect(fixture.writes.filter((item) => item.path.endsWith("/accounts/onboarding") || item.path.endsWith("/me/resubmit"))).toHaveLength(0);
    expect(fixture.errors).toEqual([]);
  });

  test(`${role}: upload failure retains draft and existing profile actions remain available`, async ({ page }) => {
    const fixture = await actor(page, role);
    await page.goto(path);
    const name = page.getByLabel("Họ và tên", { exact: true });
    await expect(name).toHaveValue("QA Initial");
    await name.fill("QA Retained Draft");
    fixture.failAvatar();
    await page.locator('input[type="file"]').first().setInputFiles({ name: "avatar.png", mimeType: "image/png", buffer: png });
    await expect(page.getByText("Hệ thống đang gặp sự cố. Vui lòng thử lại sau.", { exact: true }).first()).toBeVisible();
    await expect(name).toHaveValue("QA Retained Draft");
    for (const stage of ["NOT_SUBMITTED", "REJECTED", "APPROVED"] as Stage[]) {
      fixture.setStage(stage);
      await page.reload();
      await expect(name).toHaveValue("QA Initial");
      await expect(page.getByRole("button", { name: /Cập nhật hồ sơ chờ duyệt/ })).toHaveCount(0);
      if (stage === "NOT_SUBMITTED") await expect(page.getByRole("button", { name: /Gửi hồ sơ/ }).first()).toBeVisible();
      else if (stage === "REJECTED") await expect(page.getByRole("button", { name: /Gửi duyệt lại/ }).first()).toBeVisible();
      else await expect(page.getByRole("button", { name: role === "CUSTOMER" ? /Lưu thay đổi/ : /Lưu hồ sơ/ })).toBeVisible();
    }
    expect(fixture.errors).toEqual([]);
  });
}

test("successful account creation with a null role never reports creation failure or submits twice", async ({ page }) => {
  const fixture = await actor(page, "SYSTEM_ADMIN", "APPROVED");
  await page.goto("/admin/account");
  await page.getByRole("button", { name: /Tạo tài khoản/ }).click();
  await page.getByLabel("Username", { exact: true }).fill("QA_CREATED");
  await page.getByLabel("Email", { exact: true }).fill("created@qa.invalid");
  await page.getByLabel("Họ và tên", { exact: true }).fill("QA Created");
  await page.getByRole("button", { name: /Tạo tài khoản/ }).last().click();
  await expect(page.getByText("Tạo tài khoản thành công", { exact: true })).toBeVisible();
  await expect(page.getByText("Không thể tạo tài khoản", { exact: true })).toHaveCount(0);
  expect(fixture.writes.filter((item) => item.path.endsWith("/provisioned"))).toHaveLength(1);
  expect(fixture.errors).toEqual([]);
});

test("failed account creation preserves entered fields and reports the actual failure", async ({ page }) => {
  const fixture = await actor(page, "SYSTEM_ADMIN", "APPROVED");
  fixture.failCreate();
  await page.goto("/admin/account");
  await page.getByRole("button", { name: /Tạo tài khoản/ }).click();
  await page.getByLabel("Username", { exact: true }).fill("QA_EXISTING");
  await page.getByLabel("Email", { exact: true }).fill("existing@qa.invalid");
  await page.getByLabel("Họ và tên", { exact: true }).fill("QA Existing");
  await page.getByRole("button", { name: /Tạo tài khoản/ }).last().click();
  await expect(page.getByText("Không thể tạo tài khoản", { exact: true })).toBeVisible();
  await expect(page.getByLabel("Username", { exact: true })).toHaveValue("QA_EXISTING");
  await expect(page.getByText("Tạo tài khoản thành công", { exact: true })).toHaveCount(0);
  expect(fixture.writes.filter((item) => item.path.endsWith("/provisioned"))).toHaveLength(1);
});

test("background profile refresh preserves edited address fields and accepts untouched server fields", () => {
  const baseline = { name: "Old", address: { province: "79", ward: "001", detail: "Saved" } };
  const draft = { name: "Draft", address: { province: "79", ward: "001", detail: "Typed address" } };
  const saved = { name: "Old", address: { province: "79", ward: "002", detail: "Saved" } };
  expect(mergeProfileDraft(draft, baseline, saved)).toEqual({ name: "Draft", address: { province: "79", ward: "002", detail: "Typed address" } });
});

test("a save response does not replace edits typed after submission", () => {
  const submitted = { name: "Submitted", phone: "0901234567" };
  const draft = { name: "New typing", phone: "0901234567" };
  const saved = { name: "Submitted", phone: "+84901234567" };
  expect(mergeProfileDraft(draft, submitted, saved)).toEqual({ name: "New typing", phone: "+84901234567" });
});

for (const width of [1280, 390]) {
  test(`partner profile marks required fields and provides update actions below the form at ${width}px`, async ({ page }, testInfo) => {
    await page.setViewportSize({ width, height: 900 });
    const fixture = await actor(page, "PARTNER_ADMIN", "PENDING", { noAvatar: true });
    await page.goto("/admin/profile");
    await expect(page.getByLabel("Họ và tên", { exact: true })).toHaveValue("QA Initial");
    for (const field of ["fullName", "phoneNumber", "dateOfBirth", "gender", "identifyCard", "structuredAddress", "organizationCode", "organizationName", "organizationAddress"]) {
      await expect(page.locator(`[data-profile-field="${field}"]`).getByText("*", { exact: true }).first()).toHaveCount(1);
    }
    const footer = page.getByRole("region", { name: "Thao tác hồ sơ" });
    await page.getByLabel("Họ và tên", { exact: true }).fill("QA Completed Profile");
    const submit = footer.getByRole("button", { name: "Cập nhật hồ sơ chờ duyệt", exact: true });
    await submit.scrollIntoViewIfNeeded();
    await expect(submit).toBeInViewport();
    await page.screenshot({ path: testInfo.outputPath(`profile-footer-${width}.png`) });
    await submit.click();
    await expect(footer.getByRole("status")).toHaveText("Đã cập nhật hồ sơ chờ duyệt.");
    expect(fixture.writes.filter((write) => write.path.endsWith("/accounts/profile"))).toHaveLength(1);
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
    expect(fixture.errors).toEqual([]);
  });
}

test("partner profile blocks incomplete updates before calling the API and focuses the missing date", async ({ page }) => {
  const fixture = await actor(page, "PARTNER_ADMIN", "PENDING", { missingBirth: true });
  await page.goto("/admin/profile");
  await page.getByLabel("Họ và tên", { exact: true }).fill("QA Incomplete Profile");
  const footer = page.getByRole("region", { name: "Thao tác hồ sơ" });
  await footer.getByRole("button", { name: "Cập nhật hồ sơ chờ duyệt", exact: true }).click();
  await expect(footer.getByRole("alert")).toContainText("Vui lòng bổ sung: Ngày sinh.");
  await expect(page.getByRole("button", { name: "Chọn ngày sinh", exact: true })).toBeFocused();
  expect(fixture.writes.filter((write) => write.path.endsWith("/accounts/profile"))).toHaveLength(0);
});

test("partner profile requires an explicit gender selection instead of assuming male", async ({ page }) => {
  const fixture = await actor(page, "PARTNER_ADMIN", "PENDING", { missingGender: true });
  await page.goto("/admin/profile");
  await page.getByLabel("Họ và tên", { exact: true }).fill("QA Gender Required");
  await expect(page.getByRole("button", { name: "Giới tính", exact: true })).toContainText("Chọn giới tính");
  const footer = page.getByRole("region", { name: "Thao tác hồ sơ" });
  await footer.getByRole("button", { name: "Cập nhật hồ sơ chờ duyệt", exact: true }).click();
  await expect(footer.getByRole("alert")).toContainText("Giới tính");
  expect(fixture.writes.filter((write) => write.path.endsWith("/accounts/profile"))).toHaveLength(0);
});

test("first-time onboarding can submit using the button at the end of the form", async ({ page }) => {
  const fixture = await actor(page, "PARTNER_ADMIN", "NOT_SUBMITTED");
  await page.goto("/admin/profile");
  const footer = page.getByRole("region", { name: "Thao tác hồ sơ" });
  const submit = footer.getByRole("button", { name: "Gửi hồ sơ", exact: true });
  await expect(submit).toBeVisible();
  await submit.click();
  await expect.poll(() => fixture.writes.filter((write) => write.path.endsWith("/accounts/onboarding")).length).toBe(1);
});
