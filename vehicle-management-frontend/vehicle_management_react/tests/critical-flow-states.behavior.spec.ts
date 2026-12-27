import { expect, test, type Route } from "@playwright/test";
import { accountId, api, criticalFixture, envelope, expectNoMutations, invoiceId, lot, lotId, option, reservation, reservationId, transaction, vehicleTypeId, wallet, zoneId } from "./critical-flow-fixture";

const walletPermissions = ["WALLET_READ_OWN", "WALLET_TOP_UP_OWN"];
const internalMessage = "INTERNAL_SQL_STACK_MUST_NOT_BE_SHOWN";

test("a stalled application-time read does not prevent the wallet from mounting", async ({ page }) => {
  const calls = await criticalFixture(page, walletPermissions);
  await page.route(`${api}/public/application-time`, () => {});
  await page.goto("/customer/wallet");
  await expect(page.getByRole("heading", { name: "Ví của tôi", exact: true })).toBeVisible({ timeout: 10000 });
  await expect(page.getByText("120.000 ₫", { exact: true })).toBeVisible();
  expectNoMutations(calls);
});

test("wallet loading never shows an empty transaction history or invented zero statistics", async ({ page }) => {
  await criticalFixture(page, walletPermissions);
  let pending!: Route;
  await page.route(`${api}/billing/wallets/me`, (route) => { pending = route; });
  await page.goto("/customer/wallet");
  await expect(page.getByRole("heading", { name: "Đang tải dữ liệu ví" })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Chưa có giao dịch", exact: true })).toHaveCount(0);
  await expect(page.getByText("0 giao dịch thành công", { exact: true })).toHaveCount(0);
  await pending.fulfill({ json: envelope(wallet) });
  await expect(page.getByText("120.000 ₫", { exact: true })).toBeVisible();
});

test("wallet history error retains balance and read retry recovers without financial mutations", async ({ page }, testInfo) => {
  const calls = await criticalFixture(page, walletPermissions);
  let fail = true;
  await page.route(`${api}/billing/wallets/me/transactions?**`, (route) => route.fulfill(fail
    ? { status: 500, json: { message: internalMessage } } : { json: envelope([transaction]) }));
  await page.goto("/customer/wallet");
  await expect(page.getByRole("alert")).toContainText("Không tải được lịch sử giao dịch");
  await expect(page.getByText("120.000 ₫", { exact: true })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Chưa có giao dịch", exact: true })).toHaveCount(0);
  await expect(page.locator("body")).not.toContainText(internalMessage);
  await page.setViewportSize({ width: 390, height: 844 });
  await page.getByRole("alert").evaluate((element) => element.scrollIntoView({ block: "center" }));
  await page.screenshot({ path: testInfo.outputPath("wallet-error-mobile.png") });
  fail = false;
  await page.getByRole("button", { name: "Thử lại", exact: true }).click();
  await expect(page.getByRole("alert")).toHaveCount(0);
  await expect(page.getByText("Thanh toán vé gửi xe", { exact: true }).last()).toBeVisible();
  expectNoMutations(calls);
});

test("wallet 403 has no retry and never fetches histories", async ({ page }) => {
  const calls = await criticalFixture(page, walletPermissions);
  await page.route(`${api}/billing/wallets/me`, (route) => route.fulfill({ status: 403, json: { message: internalMessage } }));
  await page.goto("/customer/wallet");
  await expect(page.getByRole("alert")).toContainText("Không có quyền truy cập");
  await expect(page.getByRole("button", { name: "Thử lại", exact: true })).toHaveCount(0);
  expect(calls.filter((call) => /\/transactions|\/topups/.test(call.path))).toEqual([]);
});

test("wallet empty history and empty filter are distinct", async ({ page }) => {
  await criticalFixture(page, ["WALLET_READ_OWN"]);
  await page.goto("/customer/wallet");
  await page.getByRole("tab", { name: "Hoàn tiền (0)", exact: true }).click();
  await expect(page.getByRole("heading", { name: "Không có giao dịch phù hợp", exact: true })).toBeVisible();
  await page.route(`${api}/billing/wallets/me/transactions?**`, (route) => route.fulfill({ json: envelope([]) }));
  await page.reload();
  await expect(page.getByRole("heading", { name: "Chưa có giao dịch", exact: true })).toBeVisible();
});

test("wallet without top-up permission does not request top-up statistics", async ({ page }) => {
  const calls = await criticalFixture(page, ["WALLET_READ_OWN"]);
  await page.goto("/customer/wallet");
  await expect(page.getByText("120.000 ₫", { exact: true })).toBeVisible();
  expect(calls.filter((call) => call.path.includes("/topups"))).toEqual([]);
  await expect(page.getByRole("link", { name: "Nạp tiền", exact: true })).toHaveCount(0);
});

test("a top-up statistics failure keeps transaction history available", async ({ page }) => {
  await criticalFixture(page, walletPermissions);
  await page.route(`${api}/billing/wallets/me/topups?**`, (route) => route.fulfill({ status: 503, json: { message: internalMessage } }));
  await page.goto("/customer/wallet");
  await expect(page.getByRole("alert")).toContainText("Chưa tải được thống kê nạp tiền");
  await expect(page.getByText("Thanh toán vé gửi xe", { exact: true }).first()).toBeVisible();
  await expect(page.getByText("0 giao dịch thành công", { exact: true })).toHaveCount(0);
});

test("top-up balance retry is read-only and submitting twice uses a stable idempotency key", async ({ page }) => {
  const calls = await criticalFixture(page, walletPermissions);
  let failBalance = true;
  await page.route(`${api}/billing/wallets/me`, (route) => route.fulfill(failBalance
    ? { status: 500, json: { message: internalMessage } } : { json: envelope(wallet) }));
  await page.route(`${api}/billing/wallets/me/topups`, (route) => route.abort("failed"));
  await page.goto("/customer/wallet/topup");
  await expect(page.getByRole("alert")).toContainText("Không tải được số dư ví");
  failBalance = false;
  await page.getByRole("button", { name: "Thử lại", exact: true }).click();
  await expect(page.getByText("120.000 ₫", { exact: true })).toBeVisible();
  expectNoMutations(calls);
  await page.getByRole("button", { name: /Tiếp tục với VNPay/ }).click();
  await expect(page.getByRole("heading", { name: "Chưa xác nhận đơn nạp tiền" })).toBeVisible();
  await page.getByRole("button", { name: /Tiếp tục với VNPay/ }).click();
  await expect.poll(() => calls.filter((call) => call.method === "POST").length).toBe(2);
  const bodies = calls.filter((call) => call.method === "POST").map((call) => call.body as { idempotencyKey: string });
  expect(bodies[0].idempotencyKey).toBeTruthy();
  expect(bodies[0].idempotencyKey).toBe(bodies[1].idempotencyKey);
});

test("pending top-up verification never encourages a new transfer and read retry recovers", async ({ page }) => {
  const calls = await criticalFixture(page, walletPermissions);
  let fail = true;
  await page.route(`${api}/billing/wallets/me/topups/order-flow`, (route) => route.fulfill(fail
    ? { status: 500, json: { message: internalMessage } } : { json: envelope({ topupOrderId: "order-flow", status: "COMPLETED", amount: 50000 }) }));
  await page.goto("/customer/wallet/topup-result?topupOrderId=order-flow");
  await expect(page.getByRole("alert")).toBeVisible();
  await expect(page.getByRole("link", { name: "Nạp thêm tiền" })).toHaveCount(0);
  fail = false;
  await page.getByRole("button", { name: "Kiểm tra lại trạng thái" }).click();
  await expect(page.getByRole("heading", { name: "Nạp tiền thành công", exact: true })).toBeVisible();
  expectNoMutations(calls);
});

for (const canPay of [false, true]) {
  test(`top-up result respects invoice payment permission and never replays an uncertain payment: ${canPay}`, async ({ page }) => {
    const calls = await criticalFixture(page, [...walletPermissions, ...(canPay ? ["WALLET_PAY_INVOICE_OWN"] : [])]);
    await page.addInitScript((invoiceId) => sessionStorage.setItem("wallet-topup-pending-invoice", invoiceId), invoiceId);
    await page.route(`${api}/billing/wallets/me/topups/order-flow`, (route) => route.fulfill({ json: envelope({ topupOrderId: "order-flow", status: "COMPLETED", amount: 50000 }) }));
    await page.route(`${api}/billing/wallets/me/payments`, (route) => route.abort("failed"));
    await page.goto("/customer/wallet/topup-result?topupOrderId=order-flow");
    await expect(page.getByText(/Ví đã được nạp/)).toBeVisible();
    await page.getByRole("button", { name: "Kiểm tra lại trạng thái" }).click();
    await expect(page.getByText(/Ví đã được nạp/)).toBeVisible();
    expect(calls.filter((call) => call.path === "/billing/wallets/me/payments")).toHaveLength(canPay ? 1 : 0);
    await expect(page.getByRole("link", { name: "Nạp thêm tiền" })).toHaveCount(0);
  });
}

test("reservation list API error is not an empty list and retry stays in own scope", async ({ page }) => {
  const calls = await criticalFixture(page, ["PAYMENT_CREATE_OWN"]);
  let fail = true;
  await page.route(`${api}/parking/reservations/mine`, (route) => route.fulfill(fail
    ? { status: 503, json: { message: internalMessage } } : { json: envelope([]) }));
  await page.goto("/customer/reservations");
  await expect(page.getByRole("alert")).toBeVisible();
  await expect(page.getByRole("heading", { name: "Bạn chưa có đặt chỗ nào" })).toHaveCount(0);
  fail = false;
  await page.getByRole("button", { name: "Thử lại", exact: true }).click();
  await expect(page.getByRole("heading", { name: "Bạn chưa có đặt chỗ nào" })).toBeVisible();
  expect(calls.filter((call) => call.path.includes("reservations") && call.path !== "/parking/reservations/mine")).toEqual([]);
  expectNoMutations(calls);
});

test("partial saved reservation failures do not hide an owned reservation", async ({ page }) => {
  await criticalFixture(page, ["PAYMENT_CREATE_OWN"]);
  await page.addInitScript(({ accountId }) => localStorage.setItem(`parking.guest-reservations:account:${accountId}`, JSON.stringify([{ id: "saved-flow", token: "qa-saved-token" }])), { accountId });
  await page.route(`${api}/parking/reservations/mine`, (route) => route.fulfill({ json: envelope([reservation("HELD")]) }));
  await page.route(`${api}/public/parking/reservations/saved-flow`, (route) => route.fulfill({ status: 500, json: { message: internalMessage } }));
  await page.goto("/customer/reservations");
  await expect(page.getByRole("alert")).toContainText("Không tải được đầy đủ thông tin đặt chỗ");
  await expect(page.getByRole("link", { name: /59A12345/ })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Bạn chưa có đặt chỗ nào" })).toHaveCount(0);
});

test("guest reservation browsing never falls back to account history", async ({ page }) => {
  const calls = await criticalFixture(page);
  await page.goto("/reservations");
  await expect(page.getByRole("heading", { name: "Đặt chỗ trước", exact: true })).toBeVisible();
  expect(calls.filter((call) => call.path.startsWith("/parking/reservations"))).toEqual([]);
});

test("availability loading is not sold out, and only a successful empty response becomes empty", async ({ page }) => {
  await criticalFixture(page);
  let pending!: Route;
  await page.route(`${api}/public/parking/reservations/options?**`, (route) => { pending = route; });
  await page.goto(`/parking-lots/${lotId}/reserve`);
  await page.getByRole("button", { name: "Loại xe đặt chỗ", exact: true }).click();
  await page.getByRole("button", { name: "Xe máy", exact: true }).click();
  await expect(page.getByRole("heading", { name: "Đang kiểm tra chỗ trống" })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Hiện không có khu vực còn chỗ phù hợp" })).toHaveCount(0);
  await pending.fulfill({ json: envelope([]) });
  await expect(page.getByRole("heading", { name: "Hiện không có khu vực còn chỗ phù hợp" })).toBeVisible();
});

test("availability error can retry without booking; SePay creation releases its loading state", async ({ page }) => {
  const calls = await criticalFixture(page);
  let fail = true;
  await page.route(`${api}/public/parking/reservations/options?**`, (route) => route.fulfill(fail
    ? { status: 500, json: { message: internalMessage } } : { json: envelope([option]) }));
  await page.route(`${api}/public/parking/reservations`, (route) => route.fulfill({ json: envelope({
    reservation: reservation(), paymentMethod: "SEPAY", paymentUrl: "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+j4ioAAAAASUVORK5CYII=",
    transactionRef: "FLOW-QR", bankCode: "VCB", accountNumber: "123", accountHolder: "FLOW", paymentExpiresAt: new Date(Date.now() + 600000).toISOString(),
  }) }));
  await page.goto(`/parking-lots/${lotId}/reserve`);
  await page.getByRole("button", { name: "Loại xe đặt chỗ", exact: true }).click();
  await page.getByRole("button", { name: "Xe máy", exact: true }).click();
  await expect(page.getByRole("alert")).toContainText("Không tải được chỗ trống");
  await expect(page.getByRole("heading", { name: "Hiện không có khu vực còn chỗ phù hợp" })).toHaveCount(0);
  fail = false;
  await page.getByRole("button", { name: "Thử lại", exact: true }).click();
  expectNoMutations(calls);
  await page.getByRole("button", { name: "Khu vực đặt chỗ", exact: true }).click();
  await page.getByRole("button", { name: /Khu kiểm thử.*còn 5/ }).click();
  await page.getByLabel("Biển số", { exact: true }).fill("59A12345");
  await page.getByRole("checkbox").check();
  await page.getByRole("button", { name: /Xác nhận và thanh toán/ }).click();
  await expect(page.getByRole("heading", { name: "Thanh toán qua SePay", exact: true })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Đang xử lý yêu cầu đặt chỗ" })).toHaveCount(0);
  expect(calls.filter((call) => call.method === "POST" && call.path === "/public/parking/reservations")).toHaveLength(1);
});

test("reservation payment status read failure is visible and cannot reissue a payment", async ({ page }) => {
  const calls = await criticalFixture(page, ["PAYMENT_CREATE_OWN"]);
  let reads = 0;
  let recover = false;
  await page.route(`${api}/parking/reservations/${reservationId}`, (route) => {
    reads += 1;
    return route.fulfill(reads > 1 && !recover ? { status: 500, json: { message: internalMessage } }
      : { json: envelope(reservation(recover ? "HELD" : "PENDING_PAYMENT")) });
  });
  await page.goto(`/customer/reservations/${reservationId}`);
  await expect(page.getByRole("heading", { name: "Chờ thanh toán", exact: true })).toBeVisible();
  await expect(page.getByRole("button", { name: "Kiểm tra lại trạng thái" })).toBeVisible({ timeout: 10000 });
  await expect(page.getByRole("button", { name: /Tiếp tục thanh toán/ })).toBeDisabled();
  recover = true;
  await page.getByRole("button", { name: "Kiểm tra lại trạng thái" }).click();
  await expect(page.getByRole("heading", { name: "Đang giữ chỗ", exact: true })).toBeVisible();
  expectNoMutations(calls);
});

test("operation lot loading and 500 failure never become an unassigned empty state", async ({ page }) => {
  const calls = await criticalFixture(page, ["PARKING_SESSION_CHECK_IN_ALL"], false);
  let pending!: Route;
  let recover = false;
  await page.route(`${api}/parking/parking-lots?**`, (route) => recover ? route.fulfill({ json: envelope([lot]) }) : void (pending = route));
  await page.goto("/admin/swipe");
  await expect(page.getByRole("heading", { name: "Đang tải dữ liệu vận hành" })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Chưa có bãi xe có thể vận hành" })).toHaveCount(0);
  await pending.fulfill({ status: 500, json: { message: internalMessage } });
  await expect(page.getByRole("alert").filter({ hasText: "Không tải được danh sách bãi xe" })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Chưa có bãi xe có thể vận hành" })).toHaveCount(0);
  recover = true;
  await page.getByRole("button", { name: "Thử lại", exact: true }).click();
  await expect(page.getByRole("button", { name: "Chọn làn xe", exact: true }).first()).toContainText("LANE-FLOW");
  expect(calls.filter((call) => ["/parking/lanes", "/parking/zones", "/parking/gates"].includes(call.path))).toEqual([]);
  expectNoMutations(calls);
});

test("operation empty lot scope does not query unscoped lanes or cards", async ({ page }) => {
  const calls = await criticalFixture(page, ["PARKING_SESSION_CHECK_IN_ALL"], false);
  await page.route(`${api}/parking/parking-lots?**`, (route) => route.fulfill({ json: envelope([]) }));
  await page.goto("/admin/swipe");
  await expect(page.getByRole("heading", { name: "Chưa có bãi xe có thể vận hành" })).toBeVisible();
  expect(calls.filter((call) => /\/lanes|access-control\/cards/.test(call.path))).toEqual([]);
});

test("operation lane 403 does not offer retry or claim there are no lanes", async ({ page }) => {
  await criticalFixture(page, ["PARKING_SESSION_CHECK_IN_ALL"], false);
  await page.route(`${api}/parking/operations/lots/${lotId}/lanes?**`, (route) => route.fulfill({ status: 403, json: { message: internalMessage } }));
  await page.goto("/admin/swipe");
  await expect(page.getByRole("alert").filter({ hasText: "Không có quyền truy cập" })).toBeVisible();
  await expect(page.getByRole("button", { name: "Thử lại", exact: true })).toHaveCount(0);
  await expect(page.getByRole("heading", { name: "Chưa có làn hoạt động" })).toHaveCount(0);
  await expect(page.getByRole("button", { name: /Xác nhận check-in/ })).toBeDisabled();
});

test("operation lane retry keeps parking-lot and direction scope", async ({ page }) => {
  const calls = await criticalFixture(page, ["PARKING_SESSION_CHECK_OUT_ALL"], false);
  let fail = true;
  await page.route(`${api}/parking/operations/lots/${lotId}/lanes?**`, (route) => fail ? route.abort("failed") : route.fallback());
  await page.goto("/admin/swipe/swipeout");
  await expect(page.getByRole("alert").filter({ hasText: "Không thể kết nối máy chủ" })).toBeVisible();
  fail = false;
  await page.getByRole("button", { name: "Thử lại", exact: true }).click();
  await expect(page.getByRole("button", { name: "Chọn làn xe", exact: true }).first()).toContainText("LANE-FLOW");
  const laneCalls = calls.filter((call) => call.path.endsWith("/lanes"));
  expect(laneCalls.length).toBeGreaterThanOrEqual(2);
  expect(laneCalls.every((call) => call.path.includes(lotId) && new URL(call.url).searchParams.get("direction") === "OUT")).toBe(true);
  expectNoMutations(calls);
});

test("checkout preview failure ends loading and reports a read error instead of waiting forever", async ({ page }) => {
  const calls = await criticalFixture(page, ["PARKING_SESSION_CHECK_OUT_ALL"], false);
  await page.route(`${api}/access-control/cards?**`, (route) => route.fulfill({ json: envelope([{ cardId: "card-flow", cardTypeId: "card-type-flow", uid: "UID-FLOW", cardNumber: "CARD-FLOW", status: "IN_USE" }]) }));
  let pending!: Route;
  await page.route(`${api}/parking/parking-sessions/open-by-card?**`, (route) => { pending = route; });
  await page.goto("/admin/swipe?mode=check-out");
  await expect(page.getByRole("button", { name: "Chọn làn xe", exact: true }).first()).toContainText("LANE-FLOW");
  await expect(page.getByRole("heading", { name: "Đang tải dữ liệu vận hành" })).toHaveCount(0);
  await page.getByPlaceholder("Quẹt hoặc nhập UID thẻ").fill("UID-FLOW");
  await expect(page.getByRole("heading", { name: "Đang tải dữ liệu vận hành" })).toBeVisible();
  await pending.fulfill({ status: 503, json: { message: internalMessage } });
  await expect(page.getByRole("alert").filter({ hasText: "Không tải được thông tin phiên gửi xe" })).toBeVisible();
  await expect(page.getByText("Chưa tải được phiên gửi", { exact: true })).toBeVisible();
  await expect(page.getByRole("heading", { name: "Đang tải dữ liệu vận hành" })).toHaveCount(0);
  expectNoMutations(calls);
});

for (const status of [404, 500]) {
  test(`reservation layout ${status} distinguishes unpublished from a failed read`, async ({ page }) => {
    await criticalFixture(page);
    await page.route(`${api}/public/parking/reservations/options?**`, (route) => route.fulfill({ json: envelope([{ ...option, trackingMode: "SPACE", spaces: [{ parkingSpaceId: "space-flow", code: "A-01" }] }]) }));
    await page.route(`${api}/public/parking/reservations/options/${zoneId}/layout?**`, (route) => route.fulfill({ status, json: { message: internalMessage } }));
    await page.goto(`/parking-lots/${lotId}/reserve`);
    await page.getByRole("button", { name: "Loại xe đặt chỗ", exact: true }).click();
    await page.getByRole("button", { name: "Xe máy", exact: true }).click();
    await page.getByRole("button", { name: "Khu vực đặt chỗ", exact: true }).click();
    await page.getByRole("button", { name: /Khu kiểm thử.*còn 5/ }).click();
    if (status === 404) {
      await expect(page.getByRole("heading", { name: "Sơ đồ khu vực chưa được xuất bản" })).toBeVisible();
    } else {
      await expect(page.getByRole("alert")).toContainText("Không tải được sơ đồ");
      await expect(page.getByRole("heading", { name: "Sơ đồ khu vực chưa được xuất bản" })).toHaveCount(0);
    }
    await expect(page.getByRole("button", { name: "A-01", exact: true })).toBeVisible();
    await expect(page.locator("body")).not.toContainText(internalMessage);
  });
}

test("VNPAY return retries server verification without replaying checkout or trusting the URL", async ({ page }) => {
  const calls = await criticalFixture(page, ["PARKING_SESSION_CHECK_OUT_ALL"], false);
  await page.addInitScript(({ invoiceId }) => sessionStorage.setItem("parking.pending-vnpay-checkout", JSON.stringify({ invoiceId, parkingSessionId: "session-flow", savedAt: new Date().toISOString() })), { invoiceId });
  let fail = true;
  await page.route(`${api}/parking/parking-sessions/check-out/by-invoice?**`, (route) => route.fulfill(fail
    ? { status: 500, json: { message: internalMessage } }
    : { json: envelope({
      parkingSession: { parkingSessionId: "session-flow", parkingLotId: lotId, licensePlate: "59A12345", checkInTime: new Date().toISOString(), status: "CLOSED" },
      invoice: { invoiceId, status: "PAID", finalAmount: 5000 }, parkingEvent: { laneId: "lane-flow", eventType: "CHECK_OUT" }, barrierAction: "OPEN",
    }) }));
  await page.goto("/admin/swipe?vnpayResult=success");
  await expect(page.getByRole("button", { name: "Kiểm tra lại trạng thái" })).toBeVisible();
  expect(await page.evaluate(() => sessionStorage.getItem("parking.pending-vnpay-checkout"))).toBeTruthy();
  await expect(page.getByText("Thanh toán thất bại", { exact: true })).toHaveCount(0);
  const previousChecks = calls.filter((call) => call.path.endsWith("/check-out/by-invoice")).length;
  fail = false;
  await page.getByRole("button", { name: "Kiểm tra lại trạng thái" }).click();
  await expect.poll(() => page.evaluate(() => sessionStorage.getItem("parking.pending-vnpay-checkout"))).toBeNull();
  await expect(page.getByText("Đã thanh toán", { exact: true })).toBeVisible();
  expect(calls.filter((call) => call.path.endsWith("/check-out/by-invoice"))).toHaveLength(previousChecks + 1);
  expectNoMutations(calls);
});

test("resource scope changes hide prior account data and abort its pending retry", async ({ page }) => {
  let first = true;
  let pendingB!: Route;
  const aborted: string[] = [];
  page.on("requestfailed", (request) => { if (request.url().includes("resource-probe")) aborted.push(request.url()); });
  await page.route(`${api}/public/resource-probe/account-a`, (route) => {
    if (first) { first = false; return route.fulfill({ json: { owner: "Dữ liệu tài khoản A" } }); }
  });
  await page.route(`${api}/public/resource-probe/account-b`, (route) => { pendingB = route; });
  await page.goto("/tests/resource-state-harness.html");
  await expect(page.getByLabel("Dữ liệu tài khoản")).toHaveText("Dữ liệu tài khoản A");
  await page.getByRole("button", { name: "Tải lại dữ liệu" }).click();
  await expect(page.getByRole("heading", { name: "Đang tải dữ liệu tài khoản" })).toBeVisible();
  await page.getByRole("button", { name: "Chuyển tài khoản" }).click();
  await expect(page.getByText("Dữ liệu tài khoản A", { exact: true })).toHaveCount(0);
  await expect.poll(() => aborted.some((url) => url.endsWith("account-a"))).toBe(true);
  await expect.poll(() => Boolean(pendingB)).toBe(true);
  await pendingB.fulfill({ json: { owner: "Dữ liệu tài khoản B" } });
  await expect(page.getByLabel("Dữ liệu tài khoản")).toHaveText("Dữ liệu tài khoản B");
  await expect(page.getByRole("alert")).toHaveCount(0);
});

for (const scenario of [
  { name: "cash accepted but verification fails", label: "Xác nhận tiền mặt", suffix: "", accepted: true },
  { name: "cash response is lost", label: "Xác nhận tiền mặt", suffix: "", accepted: false },
  { name: "VNPAY intent response is lost", label: "Thanh toán VNPAY", suffix: "/vnpay", accepted: false },
  { name: "SePay intent response is lost", label: "Thanh toán SePay", suffix: "/sepay", accepted: false },
]) {
  test(`checkout recovery reads the invoice and does not collect twice when ${scenario.name}`, async ({ page }) => {
    const calls = await criticalFixture(page, ["PARKING_SESSION_CHECK_OUT_ALL"], false);
    await page.addInitScript(({ invoiceId }) => sessionStorage.setItem("parking.pending-vnpay-checkout", JSON.stringify({ invoiceId, parkingSessionId: "session-flow", savedAt: new Date().toISOString() })), { invoiceId });
    let paymentRequested = false;
    let recover = false;
    await page.route(`${api}/parking/parking-sessions/check-out/by-invoice?**`, (route) => {
      if (paymentRequested && !recover) return route.fulfill({ status: 500, json: { message: internalMessage } });
      return route.fulfill({ json: envelope({
        parkingSession: { parkingSessionId: "session-flow", parkingLotId: lotId, checkInTime: new Date().toISOString(), status: recover ? "CLOSED" : "OPEN" },
        invoice: { invoiceId, status: recover ? "PAID" : "UNPAID", finalAmount: 20000 },
        parkingEvent: { laneId: "lane-flow", eventType: recover ? "CHECK_OUT" : "CHECK_OUT_PENDING" }, barrierAction: recover ? "OPEN" : "KEEP_CLOSED",
      }) });
    });
    await page.route(`${api}/billing/invoices/${invoiceId}/payments${scenario.suffix}`, (route) => {
      paymentRequested = true;
      return scenario.accepted ? route.fulfill({ json: envelope({ paymentId: "payment-flow" }) }) : route.abort("failed");
    });
    await page.goto("/admin/swipe?vnpayResult=cancelled");
    await page.getByRole("button", { name: scenario.label, exact: true }).click();
    await expect(page.getByRole("button", { name: "Kiểm tra lại trạng thái", exact: true })).toBeVisible();
    for (const label of ["Xác nhận tiền mặt", "Thanh toán VNPAY", "Thanh toán SePay"]) {
      await expect(page.getByRole("button", { name: label, exact: true })).toBeDisabled();
    }
    await expect(page.getByText("Thanh toán thất bại", { exact: true })).toHaveCount(0);
    await expect(page.locator("body")).not.toContainText(internalMessage);
    recover = true;
    await page.getByRole("button", { name: "Kiểm tra lại trạng thái", exact: true }).click();
    await expect(page.getByText("Đã thanh toán", { exact: true })).toBeVisible();
    expect(calls.filter((call) => call.method === "POST" && call.path.startsWith(`/billing/invoices/${invoiceId}/payments`))).toHaveLength(1);
  });
}

test("a restored unpaid invoice does not grant operation access outside active parking-lot scope", async ({ page }) => {
  const calls = await criticalFixture(page, ["PARKING_SESSION_CHECK_OUT_ALL"], false);
  await page.addInitScript(({ invoiceId }) => sessionStorage.setItem("parking.pending-vnpay-checkout", JSON.stringify({ invoiceId, parkingSessionId: "session-flow" })), { invoiceId });
  await page.route(`${api}/parking/parking-lots?**`, (route) => route.fulfill({ json: envelope([]) }));
  const pendingReads: Route[] = [];
  await page.route(`${api}/parking/parking-sessions/check-out/by-invoice?**`, (route) => { pendingReads.push(route); });
  await page.goto("/admin/swipe?vnpayResult=cancelled");
  await expect(page.getByRole("heading", { name: "Chưa có bãi xe có thể vận hành" })).toBeVisible();
  await expect.poll(() => pendingReads.length).toBeGreaterThan(0);
  for (const route of pendingReads) await route.fulfill({ json: envelope({
    parkingSession: { parkingSessionId: "session-flow", parkingLotId: lotId, status: "OPEN" },
    invoice: { invoiceId, status: "UNPAID", finalAmount: 20000 }, parkingEvent: { laneId: "lane-flow", eventType: "CHECK_OUT_PENDING" }, barrierAction: "KEEP_CLOSED",
  }) });
  await expect(page.getByRole("button", { name: "Xác nhận tiền mặt", exact: true })).toBeDisabled();
  await expect(page.getByRole("button", { name: "Thanh toán SePay", exact: true })).toBeDisabled();
  expectNoMutations(calls);
});

test("a read timeout ends loading and exposes a recoverable API error", async ({ page }) => {
  await page.route(`${api}/public/resource-probe/account-a`, () => {});
  await page.goto("/tests/resource-state-harness.html");
  await expect(page.getByRole("alert")).toContainText("Máy chủ phản hồi quá lâu", { timeout: 10000 });
  await expect(page.getByRole("heading", { name: "Đang tải dữ liệu tài khoản" })).toHaveCount(0);
  await expect(page.getByRole("button", { name: "Thử lại", exact: true })).toBeVisible();
});

async function openPrepayment(page: import("@playwright/test").Page) {
  await page.context().grantPermissions(["geolocation"]);
  await page.context().setGeolocation({ latitude: 10.85, longitude: 106.77 });
  await page.goto("/parking-lots/nearby");
  await page.getByRole("tab", { name: "Thanh toán trước", exact: true }).click();
  await page.getByRole("textbox", { name: "Biển số xe", exact: true }).fill("59A12345");
  await page.getByLabel("Số thẻ đang giữ", { exact: true }).fill("CARD-FLOW");
}

test("prepayment lookup distinguishes loading, a missing session and an API outage", async ({ page }) => {
  const calls = await criticalFixture(page);
  let pending!: Route;
  let recover = false;
  await page.route(`${api}/public/parking/prepayments/lookup`, (route) => recover
    ? route.fulfill({ status: 404, json: { message: "Session not found" } }) : void (pending = route));
  await openPrepayment(page);
  await page.getByRole("button", { name: "Kiểm tra phiên gửi xe", exact: true }).click();
  await expect(page.getByRole("heading", { name: "Đang kiểm tra phiên gửi xe" })).toBeVisible();
  await expect(page.getByRole("textbox", { name: "Biển số xe", exact: true })).toBeDisabled();
  await pending.fulfill({ status: 500, json: { message: internalMessage } });
  await expect(page.getByRole("alert")).toContainText("Không tải được phiên gửi xe");
  await expect(page.getByRole("heading", { name: "Không tìm thấy phiên gửi xe phù hợp" })).toHaveCount(0);
  recover = true;
  await page.getByRole("button", { name: "Thử lại", exact: true }).click();
  await expect(page.getByRole("heading", { name: "Không tìm thấy phiên gửi xe phù hợp" })).toBeVisible();
  expect(calls.filter((call) => call.path === "/public/parking/prepayments")).toEqual([]);
});

test("prepayment status outage retains the pending transaction and does not offer a second transfer", async ({ page }, testInfo) => {
  const calls = await criticalFixture(page);
  const prepayment = {
    prepaymentId: "prepayment-flow", invoiceId, parkingSessionId: "session-flow", licensePlate: "59A12345", cardNumber: "CARD-FLOW", parkingLotName: lot.name,
    checkInTime: new Date().toISOString(), estimatedCheckOutAt: new Date(Date.now() + 900000).toISOString(), projectedGrossAmount: 5000, paidBeforeAmount: 0,
    amount: 5000, status: "PENDING_PAYMENT", expiresAt: new Date(Date.now() + 1500).toISOString(), paidAt: null,
  };
  await page.route(`${api}/public/parking/prepayments/lookup`, (route) => route.fulfill({ json: envelope({ ...prepayment, prepaymentId: null, status: null }) }));
  await page.route(`${api}/public/parking/prepayments`, (route) => route.fulfill({ json: envelope({ prepayment, payment: {
    invoiceId, paymentId: "payment-flow", transactionRef: "QR-FLOW", bankCode: "VCB", accountNumber: "123", accountHolder: "FLOW", qrCodeUrl: "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+j4ioAAAAASUVORK5CYII=", expiresAt: prepayment.expiresAt,
  } }) }));
  let recover = false;
  await page.route(`${api}/public/parking/prepayments/prepayment-flow/status`, (route) => route.fulfill(recover
    ? { json: envelope({ ...prepayment, status: "PAID", paidAt: new Date().toISOString() }) }
    : { status: 500, json: { message: internalMessage } }));
  await openPrepayment(page);
  await page.getByRole("button", { name: "Kiểm tra phiên gửi xe", exact: true }).click();
  await page.getByRole("checkbox", { name: /Tôi đã đọc và đồng ý với cách tính phí/ }).check();
  await page.getByRole("button", { name: "Tính phí và tạo QR chuyển khoản", exact: true }).click();
  const feeDetails = page.locator('dl[aria-label="Chi tiết phí gửi xe"]');
  await expect(feeDetails).toContainText("Đã thanh toán trước: 0đ");
  await expect(feeDetails).toContainText("Phí dự kiến: 5.000đ");
  await expect(feeDetails).toContainText("Cần thanh toán thêm: 5.000đ");
  await expect(page.getByRole("alert").filter({ hasText: "Chưa tải được trạng thái thanh toán" })).toBeVisible({ timeout: 10000 });
  await expect(page.getByRole("button", { name: "Tạo yêu cầu mới", exact: true })).toHaveCount(0);
  await page.getByRole("alert").filter({ hasText: "Chưa tải được trạng thái thanh toán" }).evaluate((element) => element.scrollIntoView({ block: "center" }));
  await page.screenshot({ path: testInfo.outputPath("prepayment-status-error.png") });
  recover = true;
  await page.getByRole("button", { name: "Kiểm tra lại trạng thái", exact: true }).click();
  await expect(page.getByRole("heading", { name: "Thanh toán trước thành công", exact: true })).toBeVisible();
  expect(calls.filter((call) => call.path === "/public/parking/prepayments")).toHaveLength(1);
});

for (const alreadyPaid of [8000, 12000]) {
  test(`prepayment covered by ${alreadyPaid} shows zero due and returns without another payment`, async ({ page }, testInfo) => {
    const calls = await criticalFixture(page);
    const prepayment = {
      prepaymentId: null, invoiceId: null, parkingSessionId: "session-covered", licensePlate: "59A12345",
      cardNumber: "CARD-FLOW", parkingLotName: lot.name, checkInTime: new Date().toISOString(),
      estimatedCheckOutAt: new Date(Date.now() + 1800000).toISOString(), projectedGrossAmount: 8000,
      paidBeforeAmount: alreadyPaid, amount: 0, status: null, expiresAt: null, paidAt: null,
    };
    await page.route(`${api}/public/parking/prepayments/lookup`, (route) => route.fulfill({ json: envelope(prepayment) }));
    await page.route(`${api}/public/parking/prepayments`, (route) => route.fulfill({ json: envelope({ prepayment, payment: null }) }));
    await openPrepayment(page);
    await page.getByRole("button", { name: "Kiểm tra phiên gửi xe", exact: true }).click();
    await page.getByRole("checkbox", { name: /Tôi đã đọc và đồng ý với cách tính phí/ }).check();
    await page.getByRole("button", { name: "Tính phí và tạo QR chuyển khoản", exact: true }).click();
    await expect(page.getByRole("heading", { name: "Không cần thanh toán thêm", exact: true })).toBeVisible();
    const feeDetails = page.locator('dl[aria-label="Chi tiết phí gửi xe"]');
    await expect(feeDetails).toContainText(`Đã thanh toán trước: ${alreadyPaid === 8000 ? "8.000" : "12.000"}đ`);
    await expect(feeDetails).toContainText("Phí dự kiến: 8.000đ");
    await expect(feeDetails).toContainText("Cần thanh toán thêm: 0đ");
    await expect(page.getByRole("status").filter({ hasText: "Quý khách đã được thanh toán đầy đủ" })).toBeVisible();
    await expect(page.getByRole("img", { name: "QR chuyển khoản thanh toán trước" })).toHaveCount(0);
    await page.screenshot({ path: testInfo.outputPath("prepayment-covered.png") });
    await page.getByRole("button", { name: "Quay lại", exact: true }).click();
    await expect(page.getByRole("button", { name: "Tính phí và tạo QR chuyển khoản", exact: true })).toBeVisible();
    await expect(page.getByLabel("Số thẻ đang giữ", { exact: true })).toHaveValue("CARD-FLOW");
    expect(calls.filter((call) => /prepayments\/.*\/(status|qr)|check-out|payments\/sepay/.test(call.path))).toEqual([]);
    expect(calls.filter((call) => call.path === "/public/parking/prepayments")).toHaveLength(1);
    await expect(page.getByRole("button", { name: "Kiểm tra phiên gửi xe", exact: true })).toBeVisible();
  });
}
