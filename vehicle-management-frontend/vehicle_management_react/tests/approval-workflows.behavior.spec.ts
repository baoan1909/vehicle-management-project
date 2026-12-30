import { expect, test, type Page } from "@playwright/test";
import type { InvoiceSummaryResponse } from "../src/features/billing/api/invoicePaymentsApi";
import type { PhysicalCardFulfillmentStatus, SubscriptionApiResponse } from "../src/features/catalog/api/subscriptionApprovalsApi";

async function fixture(page: Page, options: {
  self?: boolean;
  targetRole?: string;
  status?: string;
  physicalCardStatus?: PhysicalCardFulfillmentStatus;
  invoices?: InvoiceSummaryResponse[];
  subscription?: Partial<SubscriptionApiResponse>;
} = {}) {
  const state = {
    status: options.status ?? "PENDING", writes: [] as string[], unexpected: [] as string[],
    cashPayments: [] as { invoiceId: string; amount: number; paymentMethod: string; note: string }[],
  };
  const ticket = { supportTicketId: "support-1", title: "Phản ánh kiểm thử", content: "Nội dung kiểm thử", status: "IN_PROGRESS", priority: "NORMAL", assignedTo: options.self ? "actor-1" : "assignee-1", requesterAccountId: "customer-1", requesterNameSnapshot: "Khách kiểm thử", requesterRoleCode: "CUSTOMER", createdAt: "2026-12-14T01:00:00Z" };
  page.on("pageerror", (error) => state.unexpected.push(`JS: ${error.message}`));
  await page.route("**/*", async (route) => {
    const request = route.request();
    if (!["fetch", "xhr"].includes(request.resourceType())) return route.continue();
    const path = new URL(request.url()).pathname, method = request.method();
    let data: unknown;
    if (method !== "GET") {
      state.writes.push(`${method} ${path}`);
      const paymentMatch = path.match(/\/invoices\/([^/]+)\/payments$/);
      if (method === "POST" && paymentMatch) {
        state.cashPayments.push({ ...request.postDataJSON(), invoiceId: paymentMatch[1] });
        state.status = "ACTIVE";
        return route.fulfill({ json: { success: true, data: { paymentId: "cash-payment-1" } } });
      }
      if (!/\/(approve|reject)$/.test(path)) {
        state.unexpected.push(`${method} ${path}`);
        return route.fulfill({ status: 404, json: { success: false, message: "Unexpected write" } });
      }
      state.status = path.endsWith("/approve") ? "APPROVED" : "REJECTED";
      data = {};
    } else if (path.endsWith("/guest-support-requests/unread-count")) {
      data = { unreadCount: 0 };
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
      data = [{ subscriptionId: "subscription-1", customerId: "customer-1", customerVehicleId: "vehicle-1", ticketTypeId: "ticket-1", status: state.status, price: 80000, physicalCardRequested: Boolean(options.physicalCardStatus), physicalCardStatus: options.physicalCardStatus, createdAt: "2026-12-14T01:00:00Z", ...options.subscription }];
    } else if (path.endsWith("/invoices")) {
      expect(new URL(request.url()).searchParams.get("subscriptionId")).toBe("subscription-1");
      data = options.invoices ?? [];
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

test("partners: rejection requires a reason, shows toast and field error, then focuses the note", async ({ page }) => {
  await page.setViewportSize({ width: 1000, height: 600 });
  const state = await fixture(page);
  await page.goto(url("partners", ["ORGANIZATION_REGISTRATION_REVIEW_ALL"]));
  await page.getByRole("button", { name: "Xét duyệt", exact: true }).click();
  const dialog = page.getByRole("dialog");
  const note = dialog.getByRole("textbox", { name: "Ghi chú xét duyệt", exact: true });
  await expect(dialog.getByText("* (bắt buộc khi từ chối)", { exact: true })).toBeVisible();
  for (const value of ["", "   "]) {
    await note.fill(value);
    await dialog.getByRole("button", { name: "Từ chối", exact: true }).click();
    await expect(page.getByRole("status").filter({ hasText: "Không thể từ chối hồ sơ" }).first()).toBeInViewport();
    await expect(dialog.getByRole("alert")).toHaveText("Vui lòng nhập lý do từ chối để đối tác biết cách xử lý tiếp theo.");
    await expect(note).toHaveAttribute("aria-invalid", "true");
    await expect(note).toHaveAttribute("aria-describedby", "partner-review-note-error");
    await expect(note).toBeFocused();
    await expect(note).toBeInViewport();
    expect(state.writes).toEqual([]);
  }
  await note.fill("  Vui lòng bổ sung địa chỉ đơn vị.  ");
  await expect(dialog.getByRole("alert")).toHaveCount(0);
  await expect(note).toHaveAttribute("aria-invalid", "false");
  const requestPromise = page.waitForRequest((request) => request.url().endsWith("/partner-registrations/request-1/reject"));
  await dialog.getByRole("button", { name: "Từ chối", exact: true }).click();
  expect((await requestPromise).postDataJSON()).toEqual({ note: "Vui lòng bổ sung địa chỉ đơn vị.", expectedReviewRevision: 1 });
  await expect(dialog).toHaveCount(0);
  await expect(page.getByRole("status").filter({ hasText: "Đã từ chối yêu cầu đăng ký đối tác." })).toBeVisible();
  expect(state.writes).toHaveLength(1);
  expect(state.unexpected).toEqual([]);
});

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

for (const scenario of [
  { status: "ACTIVE", physicalCardStatus: "ASSIGNED" as const, cardReceiptDate: "2026-12-19", canAssign: false, spaceSelectionRequired: false },
  { status: "ACTIVE", physicalCardStatus: "RESERVED" as const, cardReceiptDate: null, canAssign: true, spaceSelectionRequired: false },
  { status: "PENDING_SPACE", physicalCardStatus: "RESERVED" as const, cardReceiptDate: null, canAssign: false, spaceSelectionRequired: true },
]) {
  test(`subscriptions card state: ${scenario.status} / ${scenario.physicalCardStatus} shows the actual next step`, async ({ page }, testInfo) => {
    const state = await fixture(page, { ...scenario, subscription: {
      cardReceiptDate: scenario.cardReceiptDate, spaceSelectionRequired: scenario.spaceSelectionRequired,
    } });
    await page.goto(url("subscriptions", ["SUBSCRIPTION_READ_ALL", "SUBSCRIPTION_ASSIGN_CARD_ALL"]), { waitUntil: "domcontentloaded" });
    await page.getByRole("button", { name: "Xem bảng", exact: true }).click();
    await page.getByRole("button", { name: "Xem", exact: true }).click();
    await expect(page.getByRole("button", { name: "Gán thẻ", exact: true })).toHaveCount(scenario.canAssign ? 1 : 0);
    await expect(page.getByText("Chưa đủ điều kiện gán thẻ", { exact: true })).toHaveCount(0);
    if (scenario.physicalCardStatus === "ASSIGNED") {
      await expect(page.getByText("Đã gán ngày 19/12/2026", { exact: true })).toBeVisible();
    }
    if (scenario.spaceSelectionRequired) {
      await expect(page.getByRole("heading", { name: "Vị trí đỗ", exact: true })).toBeVisible();
      await expect(page.getByText("Chờ chọn vị trí để kích hoạt", { exact: true })).toBeVisible();
      await expect(page.getByText("Đã giữ thẻ; chờ hoàn tất chọn vị trí", { exact: true })).toBeVisible();
      await expect(page.getByText("Đang được sử dụng", { exact: true })).toHaveCount(0);
      await expect(page.getByText(/Khách hàng có thể mở Vé của tôi/)).toBeVisible();
    }
    await page.screenshot({ path: testInfo.outputPath("subscription-card-state.png"), fullPage: true });
    expect(state.writes).toEqual([]);
    expect(state.unexpected).toEqual([]);
  });
}

for (const hasSpace of [true, false]) {
  test(`subscription registration detail ${hasSpace ? "shows its allocated space" : "keeps capacity-only fields unchanged"}`, async ({ page }, testInfo) => {
    await page.setViewportSize({ width: 1440, height: 1000 });
    const state = await fixture(page, { status: "ACTIVE", physicalCardStatus: "ASSIGNED", subscription: {
      spaceSelectionRequired: hasSpace, spaceSelectionConfirmedAt: hasSpace ? "2026-12-19T01:00:00Z" : null,
      parkingLocation: hasSpace ? { parkingSpaceId: "space-1", parkingSpaceCode: "A-01", parkingLevelName: "Tầng trệt", zoneName: "Khu A" } : null,
    } });
    await page.goto(url("subscriptions", ["SUBSCRIPTION_READ_ALL"]), { waitUntil: "domcontentloaded" });
    await page.getByRole("button", { name: "Xem bảng", exact: true }).click();
    await page.getByRole("button", { name: "Xem", exact: true }).click();
    await expect(page.getByText("Ô đã đặt", { exact: true })).toHaveCount(hasSpace ? 1 : 0);
    await expect(page.getByRole("heading", { name: "Vị trí đỗ", exact: true })).toHaveCount(hasSpace ? 1 : 0);
    if (hasSpace) {
      await expect(page.getByText("A-01", { exact: true })).toBeVisible();
      await expect(page.getByText("Tầng trệt", { exact: true })).toBeVisible();
      await expect(page.getByText("Khu A", { exact: true })).toBeVisible();
      await page.getByText("A-01", { exact: true }).scrollIntoViewIfNeeded();
      await expect(page.getByText("A-01", { exact: true })).toBeInViewport();
      await page.screenshot({ path: testInfo.outputPath("registration-detail-parking-location.png"), fullPage: true });
    }
    expect(state.writes).toEqual([]);
    expect(state.unexpected).toEqual([]);
  });
}
function subscriptionInvoice(
  purpose: InvoiceSummaryResponse["purpose"], amount: number,
  status: InvoiceSummaryResponse["status"] = "UNPAID",
): InvoiceSummaryResponse {
  return {
    invoiceId: `invoice-${purpose}`, invoiceNo: `INV-${purpose}`, subscriptionId: "subscription-1",
    purpose, amount, discountAmount: 0, finalAmount: amount, status,
  };
}

const cashPaymentPermissions = ["SUBSCRIPTION_READ_ALL", "PAYMENT_CREATE_ALL", "PARKING_SCOPE_PARTNER"];

for (const scenario of [
  {
    name: "initial purchase collects the ticket and card deposit together",
    status: "PENDING_PAYMENT", physicalCardStatus: "PAYMENT_PENDING" as const,
    invoices: [subscriptionInvoice("SUBSCRIPTION_PURCHASE", 130000)],
    purpose: "SUBSCRIPTION_PURCHASE", amount: 130000,
  },
  {
    name: "initial purchase without a physical card collects only the ticket",
    status: "PENDING_PAYMENT", physicalCardStatus: undefined,
    invoices: [subscriptionInvoice("SUBSCRIPTION_PURCHASE", 80000)],
    purpose: "SUBSCRIPTION_PURCHASE", amount: 80000,
  },
  {
    name: "later physical card request collects its separate deposit",
    status: "ACTIVE", physicalCardStatus: "PAYMENT_PENDING" as const,
    invoices: [subscriptionInvoice("SUBSCRIPTION_PURCHASE", 80000, "PAID"), subscriptionInvoice("SUBSCRIPTION_CARD_DEPOSIT", 50000)],
    purpose: "SUBSCRIPTION_CARD_DEPOSIT", amount: 50000,
  },
]) {
  test(`subscriptions cash payment: ${scenario.name}`, async ({ page }, testInfo) => {
    const state = await fixture(page, scenario);
    await page.goto(url("subscriptions", cashPaymentPermissions), { waitUntil: "domcontentloaded" });
    await page.getByRole("button", { name: "Xem bảng", exact: true }).click();
    await page.getByRole("button", { name: "Xem", exact: true }).click();
    await page.getByRole("button", { name: "Xác nhận tại quầy", exact: true }).click();
    await expect(page.getByText(`INV-${scenario.purpose}`, { exact: true })).toBeVisible();
    await expect(page.getByText("Số tiền cần thu", { exact: true }).locator("..")).toContainText(scenario.amount.toLocaleString("vi-VN"));
    await expect(page.getByText("Không tìm thấy hóa đơn đang chờ thanh toán của đăng ký này.", { exact: true })).toHaveCount(0);
    const confirmation = page.getByRole("button", { name: "Xác nhận đã thu tiền", exact: true });
    await expect(confirmation).toBeEnabled();
    await page.screenshot({ path: testInfo.outputPath("counter-payment.png"), fullPage: true });
    await confirmation.click();
    await expect.poll(() => state.cashPayments.length).toBe(1);
    expect(state.cashPayments[0]).toEqual({
      invoiceId: `invoice-${scenario.purpose}`, amount: scenario.amount, paymentMethod: "CASH",
      note: "Nhân viên xác nhận đã thu tiền đăng ký vé tại quầy",
    });
    expect(state.writes).toEqual([expect.stringMatching(new RegExp(`/invoices/invoice-${scenario.purpose}/payments$`))]);
    await expect(confirmation).toHaveCount(0);
    expect(state.unexpected).toEqual([]);
  });
}

for (const invoices of [[], [subscriptionInvoice("SUBSCRIPTION_PURCHASE", 130000, "PAID")]]) {
  test(`subscriptions cash payment: ${invoices.length ? "paid invoice" : "missing invoice"} cannot be collected`, async ({ page }) => {
    const state = await fixture(page, { status: "PENDING_PAYMENT", physicalCardStatus: "PAYMENT_PENDING", invoices });
    await page.goto(url("subscriptions", cashPaymentPermissions), { waitUntil: "domcontentloaded" });
    await page.getByRole("button", { name: "Xem bảng", exact: true }).click();
    await page.getByRole("button", { name: "Xem", exact: true }).click();
    await page.getByRole("button", { name: "Xác nhận tại quầy", exact: true }).click();
    await expect(page.getByText("Không tìm thấy hóa đơn đang chờ thanh toán của đăng ký này.", { exact: true })).toBeVisible();
    await expect(page.getByRole("button", { name: "Xác nhận đã thu tiền", exact: true })).toBeDisabled();
    await expect(page.getByText("Đang tải...", { exact: true })).toHaveCount(0);
    expect(state.writes).toEqual([]);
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
