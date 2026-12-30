import { expect, test, type Page, type Route } from "@playwright/test";

const api = "**/vehicle-management/api";
const accountId = "00000000-0000-0000-0000-0000000000c1";
const envelope = (data: unknown) => ({ data, success: true, message: "ok", timestamp: new Date().toISOString() });
const oldVehicle = { customerVehicleId: "vehicle-1", vehicleTypeId: "motorbike", licensePlate: "59A-111.11", brand: "Honda", color: "Trắng", status: "ACTIVE", isDefault: true };

async function setup(page: Page, canCreate = true, extraPermissions: string[] = [], configure?: () => Promise<void>) {
  const permissions = ["SUBSCRIPTION_READ_OWN", "SUBSCRIPTION_CREATE_OWN", ...(canCreate ? ["CUSTOMER_VEHICLE_CREATE_OWN"] : []), ...extraPermissions];
  await page.addInitScript(({ accountId }) => {
    const authority = "http://localhost:8081/realms/vehicle-management";
    const clientId = "vehicle-management-frontend";
    const encode = (value: object) => btoa(JSON.stringify(value)).replaceAll("+", "-").replaceAll("/", "_").replaceAll("=", "");
    const exp = Math.floor(Date.now() / 1000) + 3600;
    sessionStorage.setItem(`oidc.user:${authority}:${clientId}`, JSON.stringify({
      access_token: `${encode({ alg: "none" })}.${encode({ account_id: accountId, exp, preferred_username: "vehicle-customer" })}.signature`,
      expires_at: exp, scope: "openid profile email roles", token_type: "Bearer",
      profile: { aud: clientId, exp, iat: exp - 3600, iss: authority, preferred_username: "vehicle-customer", sub: accountId },
    }));
  }, { accountId });
  await page.route(`${api}/**`, (route) => route.fulfill({ json: envelope([]) }));
  await page.route(`${api}/iam/accounts/current-access`, (route) => route.fulfill({ json: envelope({
    accountId, username: "vehicle-customer", accountStatus: "ACTIVE", accessState: "ACTIVE", accessRevision: "1", roleCode: "CUSTOMER",
    customerApprovalStatus: "APPROVED", customerStatus: "ACTIVE", onboardingRequired: false, permissionCodes: permissions,
  }) }));
  await page.route(`${api}/iam/accounts/onboarding`, (route) => route.fulfill({ json: envelope({
    account: { accountId, username: "vehicle-customer", roleCode: "CUSTOMER", permissionCodes: permissions },
    profile: { fullName: "Khách đăng ký vé" }, customer: { customerId: "customer-1" }, onboardingRequired: false,
  }) }));
  await page.route(`${api}/public/application-time`, (route) => route.fulfill({ json: envelope({ timeZone: "Asia/Ho_Chi_Minh" }) }));
  await page.route(`${api}/public/parking-lots`, (route) => route.fulfill({ json: envelope([
    { parkingLotId: "lot-1", name: "Bãi xe HCMUTE", addressDisplay: "Thủ Đức, TP Hồ Chí Minh", status: "ACTIVE" },
  ]) }));
  await page.route(`${api}/public/pricing/vehicle-types**`, (route) => route.fulfill({ json: envelope([
    { vehicleTypeId: "motorbike", name: "Xe máy", code: "MOTORBIKE", status: "ACTIVE" },
    { vehicleTypeId: "car", name: "Ô tô", code: "CAR", status: "ACTIVE" },
  ]) }));
  await page.route(`${api}/public/pricing/ticket-types**`, (route) => route.fulfill({ json: envelope([
    { ticketTypeId: "monthly", name: "Vé tháng", code: "MONTHLY", status: "ACTIVE", durationDays: 30 },
  ]) }));
  await page.route(`${api}/people/customer-vehicles/me`, (route) => route.fulfill({ json: envelope([oldVehicle]) }));
  if (configure) await configure();
  await page.goto("/customer/subscriptions?register=true&parkingLotId=lot-1");
  const dialog = page.getByRole("dialog", { name: "Đăng ký vé mới", exact: true });
  await expect(dialog).toBeVisible({ timeout: 15000 });
  await expect(dialog.getByRole("button", { name: "Chọn xe đăng ký vé", exact: true })).toContainText(oldVehicle.licensePlate);
  return dialog;
}

function registrationSpaces(required = true) {
  return { spaceSelectionRequired: required, zones: required ? [{ zoneId: "zone-1", code: "Khu A", canvasWidth: 600, canvasHeight: 400,
    spaces: [
      { parkingSpaceId: "space-1", code: "A01", status: "AVAILABLE", x: 30, y: 30, width: 100, height: 60, rotation: 0, selected: false, selectable: true },
      { parkingSpaceId: "space-2", code: "A02", status: "RESERVED", x: 160, y: 30, width: 100, height: 60, rotation: 0, selected: false, selectable: false },
    ] }] : [] };
}

async function registrationFixture(page: Page, required = true, conflict = false, handlePreview?: (route: Route) => void | Promise<void>) {
  const posts: Record<string, unknown>[] = [];
  const holds: Record<string, unknown>[] = [];
  const releases: string[] = [];
  let previewCalls = 0;
  const dialog = await setup(page, true, [], async () => {
    await page.route(`${api}/public/pricing/ticket-types**`, (route) => route.fulfill({ json: envelope([
      { ticketTypeId: "daily", name: "Vé ngày", code: "DAILY", status: "ACTIVE", durationDays: 1 },
      { ticketTypeId: "monthly", name: "Vé tháng", code: "MONTHLY", status: "ACTIVE", durationDays: 30 },
    ]) }));
    await page.route(`${api}/public/pricing/vehicle-types**`, (route) => route.fulfill({ json: envelope([
      { vehicleTypeId: "partner-motorbike", canonicalVehicleTypeId: "motorbike", name: "Xe máy", code: "MOTORBIKE", status: "ACTIVE" },
    ]) }));
    await page.route(`${api}/public/pricing/price-rules**`, (route) => route.fulfill({ json: envelope([
      { priceRuleId: "rule-1", vehicleTypeId: "partner-motorbike", ticketTypeId: "monthly", basePrice: 80000, isActive: true },
    ]) }));
    await page.route(`${api}/access-control/subscriptions/me/space-selection/preview`, (route) => {
      previewCalls++;
      if (handlePreview) return handlePreview(route);
      return route.fulfill({ json: envelope(registrationSpaces(required)) });
    });
    await page.route(`${api}/access-control/subscriptions/me/space-selection/hold`, (route) => {
      holds.push(route.request().postDataJSON());
      const availability = registrationSpaces(required);
      return route.fulfill({ json: envelope(required ? { ...availability, holdId: "hold-1",
        selectedParkingSpaceId: "space-1", selectedParkingSpaceCode: "A01", holdExpiresAt: new Date(Date.now() + 300000).toISOString(),
        zones: availability.zones.map((zone) => ({ ...zone, spaces: zone.spaces.map((space) => ({ ...space,
          status: space.parkingSpaceId === "space-1" ? "RESERVED" : space.status, selected: space.parkingSpaceId === "space-1" })) })),
      } : availability) });
    });
    await page.route(`${api}/access-control/subscriptions/me/space-selection/holds/*`, (route) => {
      releases.push(route.request().url().split("/").at(-1)!);
      return route.fulfill({ status: 204 });
    });
    await page.route(`${api}/access-control/subscriptions/me`, (route) => {
      if (route.request().method() === "GET") return route.fulfill({ json: envelope([]) });
      posts.push(route.request().postDataJSON());
      return conflict
        ? route.fulfill({ status: 409, json: { success: false, message: "Vị trí vừa được người khác giữ. Vui lòng chọn lại." } })
        : route.fulfill({ status: 201, json: envelope({ subscriptionId: "new-1", status: "PENDING" }) });
    });
  });
  await expect.poll(() => previewCalls).toBeGreaterThan(0);
  await expect(dialog.getByText("Đang kiểm tra vị trí còn trống...", { exact: true })).toHaveCount(0);
  return { dialog, posts, holds, releases, previewCalls: () => previewCalls };
}

for (const manual of [true, false]) {
  test(`new registration ${manual ? "selects a free space on the map" : "lets the server assign a free space"}`, async ({ page }, testInfo) => {
    const { dialog, posts } = await registrationFixture(page);
    await expect(dialog.getByText("Tạm giữ ô A01", { exact: true })).toBeVisible();
    await expect(dialog.getByRole("list", { name: "Sơ đồ vị trí đỗ có thể chọn", exact: true })).toHaveCount(0);
    if (manual) {
      await dialog.getByRole("button", { name: "Chọn vị trí", exact: true }).click();
      const picker = page.getByRole("dialog", { name: "Chọn vị trí đỗ", exact: true });
      await expect(dialog).toBeHidden();
      await expect(picker.getByRole("listitem", { name: "A02, không khả dụng", exact: true })).toBeDisabled();
      await picker.getByRole("listitem", { name: "A01, đang chọn", exact: true }).click();
      await page.screenshot({ path: testInfo.outputPath("space-picker-popup.png"), fullPage: true, animations: "disabled" });
      await picker.getByRole("button", { name: "Xác nhận vị trí", exact: true }).click();
      await expect(dialog.getByText("Tạm giữ ô A01", { exact: true })).toBeVisible();
    }
    await page.screenshot({ path: testInfo.outputPath("registration-space.png"), fullPage: true, animations: "disabled" });
    await dialog.getByRole("button", { name: "Gửi đăng ký", exact: true }).click();
    await expect.poll(() => posts.length).toBe(1);
    expect(posts[0].parkingSpaceId).toBe("space-1");
    expect(posts[0].parkingSpaceHoldId).toBe("hold-1");
    expect(posts[0].ticketTypeId).toBe("monthly");
    await expect(dialog).toBeHidden();
  });
}

test("registration keeps the form and refreshes availability if another customer has taken the selected space", async ({ page }) => {
  const { dialog, posts, holds } = await registrationFixture(page, true, true);
  await dialog.getByRole("button", { name: "Chọn vị trí", exact: true }).click();
  const picker = page.getByRole("dialog", { name: "Chọn vị trí đỗ", exact: true });
  await picker.getByRole("listitem", { name: "A01, đang chọn", exact: true }).click();
  await picker.getByRole("button", { name: "Xác nhận vị trí", exact: true }).click();
  await dialog.getByRole("button", { name: "Gửi đăng ký", exact: true }).click();
  await expect.poll(() => posts.length).toBe(1);
  await expect(dialog).toBeVisible();
  await expect(dialog.getByText("Vị trí vừa được người khác giữ. Vui lòng chọn lại.", { exact: true })).toBeVisible();
  await expect.poll(() => holds.length).toBeGreaterThan(1);
});

test("capacity-only parking registration does not ask the customer to choose a space", async ({ page }) => {
  const { dialog, posts } = await registrationFixture(page, false);
  await expect(dialog.getByRole("region", { name: "Vị trí đỗ khi đăng ký", exact: true })).toHaveCount(0);
  await dialog.getByRole("button", { name: "Gửi đăng ký", exact: true }).click();
  await expect.poll(() => posts.length).toBe(1);
  expect(posts[0].parkingSpaceId).toBeUndefined();
});

for (const result of ["capacity", "error"] as const) {
  test(`space selection stays hidden while the parking layout is unknown and after ${result} preview`, async ({ page }) => {
    let pendingPreview: Route | undefined;
    const { dialog, posts } = await registrationFixture(page, false, false, (route) => { pendingPreview = route; });
    const position = dialog.getByRole("region", { name: "Vị trí đỗ khi đăng ký", exact: true });
    await expect(position).toHaveCount(0);
    await expect(dialog.getByRole("button", { name: "Chọn vị trí", exact: true })).toHaveCount(0);
    expect(pendingPreview).toBeDefined();
    if (result === "capacity") await pendingPreview!.fulfill({ json: envelope(registrationSpaces(false)) });
    else await pendingPreview!.fulfill({ status: 400, json: { success: false, message: "Dữ liệu gửi lên không hợp lệ." } });
    await expect(position).toHaveCount(0);
    await dialog.getByRole("button", { name: "Gửi đăng ký", exact: true }).click();
    await expect.poll(() => posts.length).toBe(1);
    expect(posts[0].parkingSpaceId).toBeUndefined();
  });
}

test("a space zone with no parking spaces does not show a layout picker", async ({ page }) => {
  const availability = registrationSpaces();
  availability.zones[0].spaces = [];
  const { dialog } = await registrationFixture(page, true, false, (route) => route.fulfill({ json: envelope(availability) }));
  await expect(dialog.getByRole("region", { name: "Vị trí đỗ khi đăng ký", exact: true })).toHaveCount(0);
});

test("cancelling the space popup keeps automatic selection and Escape returns to the registration", async ({ page }) => {
  const { dialog, posts } = await registrationFixture(page);
  await dialog.getByRole("button", { name: "Chọn vị trí", exact: true }).click();
  const picker = page.getByRole("dialog", { name: "Chọn vị trí đỗ", exact: true });
  await picker.getByRole("listitem", { name: "A01, đang chọn", exact: true }).click();
  await picker.getByRole("button", { name: "Hủy", exact: true }).click();
  await expect(dialog.getByText("Tạm giữ ô A01", { exact: true })).toBeVisible();
  await dialog.getByRole("button", { name: "Chọn vị trí", exact: true }).click();
  await expect(picker).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(picker).toBeHidden();
  await expect(dialog).toBeVisible();
  expect(posts).toEqual([]);
});

test("a customer can switch a confirmed space back to automatic in the popup", async ({ page }) => {
  const { dialog, posts } = await registrationFixture(page);
  const picker = page.getByRole("dialog", { name: "Chọn vị trí đỗ", exact: true });
  await dialog.getByRole("button", { name: "Chọn vị trí", exact: true }).click();
  await picker.getByRole("listitem", { name: "A01, đang chọn", exact: true }).click();
  await picker.getByRole("button", { name: "Xác nhận vị trí", exact: true }).click();
  await expect(dialog.getByText("Tạm giữ ô A01", { exact: true })).toBeVisible();
  await dialog.getByRole("button", { name: "Chọn vị trí", exact: true }).click();
  await picker.getByRole("button", { name: "Tự động chọn chỗ", exact: true }).click();
  await picker.getByRole("button", { name: "Xác nhận vị trí", exact: true }).click();
  await expect(dialog.getByText("Tạm giữ ô A01", { exact: true })).toBeVisible();
  await dialog.getByRole("button", { name: "Gửi đăng ký", exact: true }).click();
  await expect.poll(() => posts.length).toBe(1);
  expect(posts[0].parkingSpaceId).toBe("space-1");
  expect(posts[0].parkingSpaceHoldId).toBe("hold-1");
});

test("closing a registration releases its actual temporary hold", async ({ page }) => {
  const { dialog, releases } = await registrationFixture(page);
  await expect(dialog.getByText("Tạm giữ ô A01", { exact: true })).toBeVisible();
  await dialog.locator("header").getByRole("button", { name: "Đóng", exact: true }).click();
  await expect.poll(() => releases).toEqual(["hold-1"]);
});

test("a failed space hold prevents submission rather than pretending a space was reserved", async ({ page }) => {
  const { dialog, posts } = await registrationFixture(page);
  await expect(dialog.getByText("Tạm giữ ô A01", { exact: true })).toBeVisible();
  await page.route(`${api}/access-control/subscriptions/me/space-selection/hold`, (route) => route.fulfill({
    status: 409, json: { success: false, message: "Ô này đang được người khác giữ. Vui lòng chọn ô khác." },
  }));
  await dialog.getByRole("button", { name: "Gửi đăng ký", exact: true }).click();
  await expect(dialog.getByText("Ô này đang được người khác giữ. Vui lòng chọn ô khác.", { exact: true }).first()).toBeVisible();
  expect(posts).toEqual([]);
  await expect(dialog).toBeVisible();
});

for (const mobile of [false, true]) {
test(`customer support notifications outside the newest twenty load by group and can be marked read (${mobile ? "mobile" : "desktop"})`, async ({ page }, testInfo) => {
  if (mobile) await page.setViewportSize({ width: 390, height: 844 });
  const read: string[] = [];
  const groupRequests: string[] = [];
  const support = Array.from({ length: 29 }, (_, i) => ({
    notificationId: `support-${i}`, notificationType: "SUPPORT_TICKET_RESPONDED", channel: "WEB", status: "SENT",
    title: `Phản hồi yêu cầu ${i + 1}`, message: "Bãi xe đã phản hồi yêu cầu hỗ trợ của bạn", readAt: null,
    redirectUrl: null, createdAt: new Date(Date.UTC(2026, 11, 18, 1, 0, 0) - i * 1000).toISOString(),
  }));
  const service = Array.from({ length: 20 }, (_, i) => ({ ...support[0], notificationId: `invoice-${i}`, notificationType: "INVOICE_CREATED", title: "Hóa đơn mới" }));
  await setup(page, true, [], async () => {
    await page.route(`${api}/notifications**`, async (route) => {
      const request = route.request(), url = new URL(request.url());
      if (url.pathname.endsWith("/unread/count")) return route.fulfill({ json: envelope({ unreadCount: 49 - read.length,
        unreadCountByType: { INVOICE_CREATED: 20, SUPPORT_TICKET_RESPONDED: 29 - read.length } }) });
      if (request.method() === "PATCH") {
        read.push(url.pathname.split("/").at(-2)!);
        return route.fulfill({ json: envelope({ ...support[0], status: "READ" }) });
      }
      const group = url.searchParams.get("group");
      if (!group) return route.fulfill({ json: envelope(service) });
      groupRequests.push(group);
      const before = url.searchParams.get("beforeCreatedAt");
      return route.fulfill({ json: envelope(support.filter((item) => !before || item.createdAt < before).slice(0, 20)) });
    });
  });
  await page.getByRole("dialog", { name: "Đăng ký vé mới", exact: true }).locator("header").getByRole("button", { name: "Đóng", exact: true }).click();
  await page.getByRole("button", { name: "Thông báo", exact: true }).click();
  await page.getByRole("button", { name: /Hỗ trợ của bạn/ }).click();
  const notifications = page.getByRole("dialog", { name: "Danh sách thông báo", exact: true });
  await expect(notifications.getByRole("heading", { name: "Hỗ trợ của bạn", exact: true })).toBeVisible();
  const bellIconColor = await page.getByRole("button", { name: "Thông báo", exact: true }).evaluate((element) => getComputedStyle(element).color);
  expect(bellIconColor).not.toBe("rgb(255, 255, 255)");
  await expect(notifications.getByRole("button", { name: /Phản hồi yêu cầu 1 / })).toBeVisible();
  await notifications.getByRole("button", { name: "Xem thêm thông báo", exact: true }).click();
  await expect(notifications.getByText("Phản hồi yêu cầu 29", { exact: true })).toBeVisible();
  await page.screenshot({ path: testInfo.outputPath("customer-support-notifications.png"), fullPage: true, animations: "disabled" });
  await notifications.getByRole("button").filter({ hasText: "Phản hồi yêu cầu 29" }).click();
  await expect.poll(() => read).toEqual(["support-28"]);
  expect(groupRequests).toEqual(["OPERATIONS", "OPERATIONS"]);
});
}

test("mobile registration can select a space and send without overflowing the page", async ({ page }, testInfo) => {
  await page.setViewportSize({ width: 390, height: 844 });
  const { dialog, posts } = await registrationFixture(page);
  await dialog.getByRole("button", { name: "Chọn vị trí", exact: true }).click();
  const picker = page.getByRole("dialog", { name: "Chọn vị trí đỗ", exact: true });
  await picker.getByRole("listitem", { name: "A01, đang chọn", exact: true }).click();
  await page.screenshot({ path: testInfo.outputPath("space-picker-popup-mobile.png"), fullPage: true, animations: "disabled" });
  await picker.getByRole("button", { name: "Xác nhận vị trí", exact: true }).click();
  await expect(dialog.getByText("Tạm giữ ô A01", { exact: true })).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
  await page.screenshot({ path: testInfo.outputPath("registration-space-mobile.png"), fullPage: true, animations: "disabled" });
  await dialog.getByRole("button", { name: "Gửi đăng ký", exact: true }).click();
  await expect.poll(() => posts.length).toBe(1);
  expect(posts[0].parkingSpaceId).toBe("space-1");
});

test("creating a vehicle returns to the existing registration with the new vehicle selected", async ({ page }, testInfo) => {
  const dialog = await setup(page);
  const payloads: unknown[] = [];
  let subscriptionPosts = 0;
  page.on("request", (request) => { if (request.method() === "POST" && request.url().endsWith("/subscriptions/me")) subscriptionPosts++; });
  await page.route(`${api}/people/customer-vehicles/me`, async (route) => {
    if (route.request().method() !== "POST") return route.fulfill({ json: envelope([oldVehicle]) });
    const payload = route.request().postDataJSON();
    payloads.push(payload);
    return route.fulfill({ status: 201, json: envelope({ ...payload, customerVehicleId: "vehicle-new", status: "ACTIVE" }) });
  });
  await dialog.getByRole("button", { name: "Tăng số kỳ thanh toán" }).click();
  await dialog.getByPlaceholder("Ví dụ: WELCOME10").fill("WELCOME10");
  await dialog.getByRole("button", { name: "Thêm mới", exact: true }).click();
  const vehicle = page.getByRole("dialog", { name: "Thêm phương tiện", exact: true });
  await expect(dialog).toBeHidden();
  await vehicle.getByRole("button", { name: "Chọn loại xe", exact: true }).click();
  await page.getByRole("button", { name: "Ô tô", exact: true }).click();
  await vehicle.getByLabel("Biển số xe", { exact: true }).fill("51a-222.22");
  await vehicle.getByLabel("Hãng xe", { exact: true }).fill("Toyota");
  await vehicle.getByLabel("Màu xe", { exact: true }).fill("Đen");
  await vehicle.getByLabel("Đặt làm xe mặc định").check();
  await page.screenshot({ path: testInfo.outputPath("create-vehicle-dialog.png"), animations: "disabled" });
  await vehicle.getByRole("button", { name: "Lưu xe", exact: true }).click();
  await expect(vehicle).toBeHidden();
  await expect(dialog).toBeVisible();
  await expect(dialog.getByRole("button", { name: "Chọn xe đăng ký vé", exact: true })).toContainText("51A-222.22");
  await expect(dialog.getByPlaceholder("Ví dụ: WELCOME10")).toHaveValue("WELCOME10");
  await expect(dialog.locator("label").filter({ hasText: "Số kỳ thanh toán" }).getByText("2", { exact: true })).toBeVisible();
  await dialog.getByRole("button", { name: "Chọn xe đăng ký vé", exact: true }).click();
  await expect(page.getByRole("button", { name: /51A-222.22 - Toyota - Ô tô/ })).toBeVisible();
  expect(payloads).toEqual([{ vehicleTypeId: "car", licensePlate: "51A-222.22", brand: "Toyota", color: "Đen", isDefault: true }]);
  expect(subscriptionPosts).toBe(0);
});

test("failed vehicle save keeps the form; cancel restores registration without changing its vehicle", async ({ page }) => {
  const dialog = await setup(page);
  await page.route(`${api}/people/customer-vehicles/me`, (route) => route.fulfill({ status: 409, json: { success: false, message: "Biển số xe đã tồn tại." } }));
  await dialog.getByRole("button", { name: "Thêm mới", exact: true }).click();
  const vehicle = page.getByRole("dialog", { name: "Thêm phương tiện", exact: true });
  await vehicle.getByLabel("Biển số xe", { exact: true }).fill("59A-111.11");
  await vehicle.getByRole("button", { name: "Lưu xe", exact: true }).click();
  await expect(vehicle.getByRole("alert")).toContainText("đã tồn tại");
  await expect(vehicle.getByLabel("Biển số xe", { exact: true })).toHaveValue("59A-111.11");
  await vehicle.getByRole("button", { name: "Hủy", exact: true }).click();
  await expect(dialog.getByRole("button", { name: "Chọn xe đăng ký vé", exact: true })).toContainText(oldVehicle.licensePlate);
});

test("a customer without vehicle creation permission keeps registration without the add action", async ({ page }) => {
  const dialog = await setup(page, false);
  await expect(dialog.getByRole("button", { name: "Thêm mới", exact: true })).toHaveCount(0);
});

for (const width of [1440, 390]) {
  test(`allocated parking location appears on the ticket and history at ${width}px`, async ({ page }, testInfo) => {
    await page.setViewportSize({ width, height: 900 });
    const common = { parkingLotId: "lot-1", customerVehicleId: "vehicle-1", ticketTypeId: "monthly",
      physicalCardStatus: "NOT_REQUESTED", price: 80000, effectiveFrom: "2000-01-01", effectiveTo: "2099-12-31" };
    await setup(page, true, [], async () => {
      await page.route(`${api}/access-control/subscriptions/me`, (route) => route.fulfill({ json: envelope([
        { ...common, subscriptionId: "space-ticket", status: "ACTIVE", parkingLocation: {
          parkingSpaceId: "space-1", parkingSpaceCode: "A-01", parkingLevelName: "Tầng trệt", zoneName: "Khu A",
        } },
        { ...common, subscriptionId: "capacity-ticket", status: "ACTIVE", parkingLocation: null },
        { ...common, subscriptionId: "old-space-ticket", status: "CANCELLED", parkingLocation: {
          parkingSpaceId: "space-3", parkingSpaceCode: "A-03", parkingLevelName: null, zoneName: "Khu A",
        } },
      ]) }));
    });
    await page.goto("/customer/subscriptions");
    const ticket = page.locator(".vm-subscription-ticket-main");
    const spaceRow = page.locator('article[title="Xem vé space-ticket"]');
    await spaceRow.click();
    await expect(spaceRow).toContainText("Tầng trệt → Khu A → Ô A-01");
    await expect(ticket).toContainText("Chỗ đã đặt: Tầng trệt → Khu A → Ô A-01");
    await ticket.scrollIntoViewIfNeeded();
    await expect(ticket.getByText("Tầng trệt → Khu A → Ô A-01", { exact: true })).toBeInViewport();
    expect(await ticket.evaluate((element) => element.scrollWidth <= element.clientWidth)).toBe(true);
    await ticket.screenshot({ path: testInfo.outputPath("subscription-parking-location.png"), animations: "disabled" });
    const capacityRow = page.locator('article[title="Xem vé capacity-ticket"]');
    await capacityRow.click();
    await expect(capacityRow).not.toContainText("Chỗ đã đặt");
    await expect(ticket).not.toContainText("Chỗ đã đặt");
    const historicalRow = page.locator('article[title="Xem vé old-space-ticket"]');
    await historicalRow.click();
    await expect(historicalRow).toContainText("Khu A → Ô A-03");
    await expect(ticket).toContainText("Khu A → Ô A-03");
    await expect(ticket).not.toContainText("null");
  });
}
test("an open history action menu stays above later row actions and closes when another opens", async ({ page }, testInfo) => {
  await page.setViewportSize({ width: 1564, height: 1000 });
  await setup(page);
  await page.route(`${api}/access-control/subscriptions/me`, (route) => route.fulfill({ json: envelope([1, 2, 3].map((index) => ({
    subscriptionId: `history-${index}`, parkingLotId: "lot-1", customerVehicleId: "vehicle-1", ticketTypeId: "monthly",
    status: "ACTIVE", physicalCardStatus: "NOT_REQUESTED", price: 80000, effectiveFrom: "2000-01-01", effectiveTo: "2099-12-31",
  }))) }));
  await page.goto("/customer/subscriptions");
  const rows = page.locator('article[aria-label^="Xem chi tiết vé "]');
  await expect(rows).toHaveCount(3);
  const firstMenu = rows.nth(0).locator("details");
  const secondMenu = rows.nth(1).locator("details");
  await firstMenu.locator("summary").click();
  const lastAction = firstMenu.getByRole("button", { name: /Khóa vé đang sử dụng/ });
  await expect(lastAction).toBeVisible();
  // Check the right edge too: the next row's action trigger used to cover this area.
  expect(await lastAction.evaluate((element) => {
    const box = element.getBoundingClientRect();
    return element.contains(document.elementFromPoint(box.right - 8, box.top + box.height / 2));
  })).toBe(true);
  await page.screenshot({ path: testInfo.outputPath("subscription-action-menu.png"), animations: "disabled" });
  await lastAction.click({ trial: true });
  await secondMenu.locator("summary").focus();
  await secondMenu.locator("summary").press("Enter");
  await expect(secondMenu).toHaveAttribute("open", "");
  await expect(firstMenu).not.toHaveAttribute("open", "");
});

for (const [status, label] of [["PENDING_CARD", "Chưa xác định trạng thái"], ["TERMINATED", "Đã chấm dứt"], ["UNKNOWN_INTERNAL_STATE", "Chưa xác định trạng thái"]]) {
  test(`subscription status ${status} has a readable label instead of an internal type`, async ({ page }) => {
    await setup(page);
    await page.route(`${api}/access-control/subscriptions/me`, (route) => route.fulfill({ json: envelope([{
      subscriptionId: "subscription-status", parkingLotId: "lot-1", customerVehicleId: "vehicle-1",
      ticketTypeId: "monthly", status, price: 80000, effectiveFrom: "2026-11-19", effectiveTo: "2026-12-18",
    }]) }));
    await page.goto("/customer/subscriptions");
    await expect(page.getByText(label, { exact: true }).first()).toBeVisible();
    await expect(page.getByText(status, { exact: true })).toHaveCount(0);
  });
}

test("cancelled parking history uses a Vietnamese label on a narrow screen", async ({ page }, testInfo) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await setup(page, true, ["PARKING_SESSION_READ_OWN"]);
  await page.route(`${api}/parking/parking-sessions/me**`, (route) => route.fulfill({ json: envelope([{
    parkingSessionId: "session-cancelled", customerVehicleId: "vehicle-1", parkingLotId: "lot-1",
    licensePlateIn: "59A-111.11", checkInTime: "2026-11-19T01:00:00Z", status: "CANCELLED", totalPrice: 0, events: [],
  }]) }));
  await page.goto("/customer/parking-history");
  const history = page.getByRole("list", { name: "Danh sách phiên gửi xe" });
  await expect(history.getByText("Đã hủy", { exact: true })).toBeVisible();
  await expect(history).toContainText("Chưa xác định thời lượng");
  await expect(page.getByText("CANCELLED", { exact: true })).toHaveCount(0);
  await page.screenshot({ path: testInfo.outputPath("history-readable-status-mobile.png"), fullPage: true });
});
