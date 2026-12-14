import { expect, test, type Page } from "@playwright/test";

async function fixture(page: Page, options: { self?: boolean; targetRole?: string; status?: string } = {}) {
  const state = { status: options.status ?? "PENDING", writes: [] as string[], unexpected: [] as string[] };
  const ticket = { supportTicketId: "support-1", title: "Phản ánh kiểm thử", content: "Nội dung kiểm thử", status: "IN_PROGRESS", priority: "NORMAL", assignedTo: options.self ? "actor-1" : "assignee-1", requesterAccountId: "customer-1", requesterNameSnapshot: "Khách kiểm thử", requesterRoleCode: "CUSTOMER", createdAt: "2026-12-14T01:00:00Z" };
  page.on("pageerror", (error) => state.unexpected.push(`JS: ${error.message}`));
  await page.route("**/*", async (route) => {
    const request = route.request();
    if (!["fetch", "xhr"].includes(request.resourceType())) return route.continue();
    const path = new URL(request.url()).pathname, method = request.method();
    let data: unknown;
    if (method !== "GET") {
      state.writes.push(`${method} ${path}`);
      if (!/\/(approve|reject)$/.test(path)) {
        state.unexpected.push(`${method} ${path}`);
        return route.fulfill({ status: 404, json: { success: false, message: "Unexpected write" } });
      }
      state.status = path.endsWith("/approve") ? "APPROVED" : "REJECTED";
      data = {};
    } else if (path.endsWith("/support-tickets")) {
      data = [ticket];
    } else if (path.endsWith("/support-tickets/support-1")) {
      data = ticket;
    } else if (path.endsWith("/support-ticket-escalations")) {
      data = [{ escalationId: "escalation-1", supportTicketId: "support-1", status: state.status, reasonCode: "UNRESOLVED", description: "Cần người khác xem xét", requestedBy: "customer-1", currentAssigneeId: ticket.assignedTo }];
    } else if (path.endsWith("/onboarding-summary")) {
      data = { totalPending: 1, systemAdminPending: 1, internalEmployeePending: 1, parkingManagerPending: 1, employeePending: 0, customerPending: 1 };
    } else if (/\/approval-requests\/(internal-employee|system-admin|customer)-onboarding$/.test(path)) {
      data = [{ account: { accountId: options.self ? "actor-1" : "subject-1", roleCode: options.targetRole ?? "PARKING_MANAGER", accountStatus: "PENDING", username: "subject", email: "subject@example.test" },
        profile: { fullName: "Hồ sơ kiểm thử", phoneNumber: "0900000000" },
        request: { approvalRequestId: "request-1", approvalRequestStatus: state.status, reviewRevision: 1, requestedBy: "subject-1" } }];
    } else if (path.endsWith("/iam/partner-registrations")) {
      data = [{ approvalRequestId: "request-1", status: state.status, reviewRevision: 1, submittedAt: "2026-12-14T01:00:00Z", applicantFullName: "Đối tác kiểm thử", applicantPhoneNumber: "0900000000", applicantEmail: "partner@example.test", organizationCode: "TEST", organizationName: "Đơn vị kiểm thử", organizationAddressDisplay: "Hà Nội" }];
    } else if (path.endsWith("/avatar-approvals")) {
      data = [{ approvalRequestId: "request-1", avatarId: "avatar-1", userProfileId: "profile-1", ownerAccountId: "subject-1", approvalStatus: state.status, submittedAt: "2026-12-14T01:00:00Z" }];
    } else if (path.endsWith("/subscriptions")) {
      data = [{ subscriptionId: "subscription-1", customerId: "customer-1", customerVehicleId: "vehicle-1", ticketTypeId: "ticket-1", status: state.status, price: 100000, physicalCardRequested: false, createdAt: "2026-12-14T01:00:00Z" }];
    } else if (["/people/customers", "/people/customer-vehicles", "/catalog/ticket-types", "/catalog/vehicle-types", "/cards", "/parking/parking-lots", "/data-exports/catalog", "/support-ticket-categories", "/iam/accounts/provisioned"].some((suffix) => path.endsWith(suffix))) {
      data = [];
    } else {
      state.unexpected.push(`${method} ${path}`);
      return route.fulfill({ status: 404, json: { success: false, message: "Missing fixture" } });
    }
    return route.fulfill({ json: { success: true, data, message: "Thành công" } });
  });
  return state;
}

function url(page: string, permissions: string[], extra: Record<string, string> = {}) {
  return `/tests/approval-workflows-harness.html?${new URLSearchParams({ page, permissions: permissions.join(","), ...extra })}`;
}

test("custom-role onboarding reviewer sees review action and can approve", async ({ page }) => {
  const state = await fixture(page);
  await page.goto(url("onboarding", ["ONBOARDING_APPROVAL_REVIEW_PARKING_MANAGER_OWN"], { kind: "internal-employee" }), { waitUntil: "domcontentloaded" });
  await expect(page.getByRole("button", { name: /Duyệt Parking Manager/ })).toBeVisible();
  await page.getByRole("button", { name: "Xét duyệt", exact: true }).click();
  await page.getByRole("dialog").getByRole("button", { name: "Duyệt", exact: true }).click();
  await expect.poll(() => state.writes.length).toBe(1);
  expect(state.writes[0]).toMatch(/internal-employee-onboarding\/request-1\/approve$/);
  expect(state.unexpected).toEqual([]);
});

test("onboarding category permission does not grant review of another target category", async ({ page }) => {
  const state = await fixture(page, { targetRole: "EMPLOYEE" });
  await page.goto(url("onboarding", ["ONBOARDING_APPROVAL_REVIEW_PARKING_MANAGER_OWN"], { kind: "internal-employee", role: "PARTNER_ADMIN" }), { waitUntil: "domcontentloaded" });
  await page.getByRole("button", { name: "Chỉ xem", exact: true }).click();
  await expect(page.getByRole("dialog").getByRole("button", { name: /^(Duyệt|Từ chối)$/ })).toHaveCount(0);
  expect(state.writes).toEqual([]);
  expect(state.unexpected).toEqual([]);
});

test("onboarding self-review stays read-only even with review permission", async ({ page }) => {
  const state = await fixture(page, { self: true, targetRole: "SYSTEM_ADMIN" });
  await page.goto(url("onboarding", ["ONBOARDING_APPROVAL_REVIEW_SYSTEM_ADMIN_ALL"], { kind: "system-admin" }), { waitUntil: "domcontentloaded" });
  await page.getByRole("button", { name: "Chỉ xem", exact: true }).click();
  await expect(page.getByRole("dialog").getByRole("button", { name: "Duyệt", exact: true })).toHaveCount(0);
  expect(state.writes).toEqual([]);
  expect(state.unexpected).toEqual([]);
});

for (const workflow of ["partners", "avatars"] as const) {
  const permission = workflow === "partners" ? "ORGANIZATION_REGISTRATION_REVIEW_ALL" : "AVATAR_APPROVAL_REVIEW_ALL";
  const readPermissions = workflow === "partners" ? [] : ["AVATAR_APPROVAL_READ_ALL"];
  test(`${workflow}: custom role with review permission can approve`, async ({ page }) => {
    const state = await fixture(page);
    await page.goto(url(workflow, [...readPermissions, permission]), { waitUntil: "domcontentloaded" });
    if (workflow === "partners") await page.getByRole("button", { name: "Xét duyệt", exact: true }).click();
    await page.getByRole("button", { name: workflow === "partners" ? "Duyệt & kích hoạt" : "Duyệt", exact: true }).click();
    await expect.poll(() => state.writes.length).toBe(1);
    expect(state.writes[0]).toMatch(/request-1\/approve$/);
    expect(state.unexpected).toEqual([]);
  });
  test(`${workflow}: privileged role name without review permission only reads`, async ({ page }) => {
    const state = await fixture(page);
    await page.goto(url(workflow, readPermissions, { role: "SYSTEM_ADMIN" }), { waitUntil: "domcontentloaded" });
    await expect(page.getByText("Chỉ xem", { exact: true })).toBeVisible();
    if (workflow === "partners") await page.getByRole("button", { name: "Chỉ xem", exact: true }).click();
    await expect(page.getByRole("button", { name: /^(Duyệt|Duyệt & kích hoạt|Từ chối)$/ })).toHaveCount(0);
    expect(state.writes).toEqual([]);
    expect(state.unexpected).toEqual([]);
  });
}

for (const decision of ["approve", "reject", "read"] as const) {
  test(`subscriptions: ${decision} uses its own permission in board, table and detail`, async ({ page }) => {
    const state = await fixture(page);
    const permission = decision === "approve" ? "SUBSCRIPTION_APPROVE_ALL" : "SUBSCRIPTION_REJECT_ALL";
    await page.goto(url("subscriptions", ["SUBSCRIPTION_READ_ALL", ...(decision === "read" ? [] : [permission])], { role: decision === "read" ? "PARTNER_ADMIN" : "UNKNOWN" }), { waitUntil: "domcontentloaded" });
    const action = decision === "read" ? "Chỉ xem" : "Xét duyệt";
    await expect(page.getByText(action, { exact: true })).toBeVisible();
    await page.getByRole("button", { name: "Xem bảng", exact: true }).click();
    await page.getByRole("button", { name: action, exact: true }).click();
    await expect(page.getByRole("button", { name: "Duyệt yêu cầu", exact: true })).toHaveCount(decision === "approve" ? 1 : 0);
    await expect(page.getByRole("button", { name: "Từ chối", exact: true })).toHaveCount(decision === "reject" ? 1 : 0);
    if (decision === "approve") {
      await page.getByRole("button", { name: "Duyệt yêu cầu", exact: true }).click();
      await expect.poll(() => state.writes.length).toBe(1);
      expect(state.writes[0]).toMatch(/subscription-1\/approve$/);
    }
    if (decision === "reject") {
      await page.getByRole("textbox", { name: "Lý do từ chối", exact: true }).fill("Cần bổ sung hồ sơ");
      await page.getByRole("button", { name: "Từ chối", exact: true }).click();
      await expect.poll(() => state.writes.length).toBe(1);
      expect(state.writes[0]).toMatch(/subscription-1\/reject$/);
    }
    if (decision === "read") expect(state.writes).toEqual([]);
    expect(state.unexpected).toEqual([]);
  });
}

test("revoking review permission removes decision controls from an open partner dialog", async ({ page }) => {
  const state = await fixture(page);
  await page.goto(url("partners", ["ORGANIZATION_REGISTRATION_REVIEW_ALL"]), { waitUntil: "domcontentloaded" });
  await page.getByRole("button", { name: "Xét duyệt", exact: true }).click();
  await expect(page.getByRole("button", { name: "Duyệt & kích hoạt", exact: true })).toBeVisible();
  await page.evaluate(() => window.dispatchEvent(new Event("test:revoke-permissions")));
  await expect(page.getByRole("button", { name: "Duyệt & kích hoạt", exact: true })).toHaveCount(0);
  expect(state.writes).toEqual([]);
  expect(state.unexpected).toEqual([]);
});

test("completed partner request does not offer another review", async ({ page }) => {
  const state = await fixture(page, { status: "APPROVED" });
  await page.goto(url("partners", ["ORGANIZATION_REGISTRATION_REVIEW_ALL"]), { waitUntil: "domcontentloaded" });
  await page.getByRole("button", { name: "Chi tiết", exact: true }).click();
  await expect(page.getByRole("button", { name: "Duyệt & kích hoạt", exact: true })).toHaveCount(0);
  expect(state.writes).toEqual([]);
  expect(state.unexpected).toEqual([]);
});

for (const self of [false, true]) {
  test(`support review respects permissions and current assignee restriction: self=${self}`, async ({ page }) => {
    const state = await fixture(page, { self });
    await page.goto(url("support", ["SUPPORT_TICKET_READ_ALL", "SUPPORT_TICKET_ASSIGN", "SUPPORT_TICKET_ESCALATION_REVIEW_ALL"]), { waitUntil: "domcontentloaded" });
    await page.getByRole("tab", { name: /Yêu cầu admin xem xét lại/ }).click();
    const action = self ? "Chỉ xem" : "Xét duyệt";
    await expect(page.getByText(action, { exact: true })).toBeVisible();
    await page.getByRole("button").filter({ hasText: "Cần người khác xem xét" }).click();
    await expect(page.getByRole("button", { name: "Giữ người hiện tại", exact: true })).toHaveCount(self ? 0 : 1);
    if (!self) {
      await page.getByPlaceholder("Nhập kết quả xem xét để thông báo cho khách hàng...").fill("Đã kiểm tra và giữ phân công");
      await page.getByRole("button", { name: "Giữ người hiện tại", exact: true }).click();
      await expect.poll(() => state.writes.length).toBe(1);
      expect(state.writes[0]).toMatch(/escalation-1\/approve$/);
    } else expect(state.writes).toEqual([]);
    expect(state.unexpected).toEqual([]);
  });
}

test("support management role without escalation review permission has no review queue", async ({ page }) => {
  const state = await fixture(page);
  await page.goto(url("support", ["SUPPORT_TICKET_READ_ALL", "SUPPORT_TICKET_ASSIGN"], { role: "SYSTEM_ADMIN" }), { waitUntil: "domcontentloaded" });
  await expect(page.getByRole("button").filter({ hasText: "Phản ánh kiểm thử" })).toBeVisible();
  await expect(page.getByRole("tab", { name: /Yêu cầu admin xem xét lại/ })).toHaveCount(0);
  expect(state.writes).toEqual([]);
  expect(state.unexpected).toEqual([]);
});
