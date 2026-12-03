import { expect, test, type Page } from "@playwright/test";
import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { randomUUID } from "node:crypto";
import { mergeProfileDraft } from "../src/shared/utils/mergeProfileDraft";

const roles = JSON.parse(readFileSync(fileURLToPath(new URL("../../../vehicle-management-backend/vehicle-management/docs/qa/role-permission-audit-2026-11-28/effective-permissions-after-fix.json", import.meta.url)), "utf8")) as Array<{ code: string; permissions: string[] }>;
const envelope = (data: unknown) => ({ data, success: true, message: "ok", timestamp: new Date().toISOString() });
const png = Buffer.from("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jRZkAAAAASUVORK5CYII=", "base64");
type Stage = "NOT_SUBMITTED" | "PENDING" | "REJECTED" | "APPROVED";

async function actor(page: Page, role: string, stage: Stage = "PENDING") {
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
    profile: { userProfileId: randomUUID(), userProfileStatus: "ACTIVE", fullName: serverName, phoneNumber: "0901234567", dateOfBirth: "1995-01-01", gender: "Nam", identifyCard: "079095000123", avatarUrl: "/assets/admin/dist/img/avatar5.png" },
    employee: role === "EMPLOYEE" || role === "PARKING_MANAGER" ? { employeeId: randomUUID(), employeeStatus: stage === "APPROVED" ? "ACTIVE" : "INACTIVE" } : null,
    customer: role === "CUSTOMER" ? { customerId: id, customerStatus: stage === "APPROVED" ? "ACTIVE" : "INACTIVE", customerApprovalStatus: stage === "NOT_SUBMITTED" ? "PENDING" : stage, customerType: "REGISTERED" } : null,
    organization: role === "PARTNER_ADMIN" ? { organizationCode: "QA_ORG", organizationName } : null,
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
    await page.getByRole("button", { name: /Cập nhật hồ sơ chờ duyệt/ }).click();
    await expect(page.getByText(/Hồ sơ đã được cập nhật. Vui lòng tải lại/).first()).toBeVisible();
    await expect(name).toHaveValue("QA Local Draft");
    expect(fixture.writes.find((item) => item.path.endsWith("/accounts/profile"))?.body.expectedReviewRevision).toBe(3);
    await page.reload();
    await expect(name).toHaveValue("QA Remote Edit");
    await name.fill("QA Confirmed Update");
    await page.getByRole("button", { name: /Cập nhật hồ sơ chờ duyệt/ }).click();
    await expect(page.getByText("Đã cập nhật hồ sơ chờ duyệt.", { exact: true })).toBeVisible();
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
      if (stage === "NOT_SUBMITTED") await expect(page.getByRole("button", { name: /Gửi hồ sơ/ })).toBeVisible();
      else if (stage === "REJECTED") await expect(page.getByRole("button", { name: /Gửi duyệt lại/ })).toBeVisible();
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
