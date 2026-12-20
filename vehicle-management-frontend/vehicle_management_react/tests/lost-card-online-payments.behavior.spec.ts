import { expect, test, type Page } from "@playwright/test";
import { fixture as catalogFixture } from "./catalog-pricing-fixture";

async function fixture(page: Page, options: { expired?: boolean; fail?: boolean; amount?: number } = {}) {
  await catalogFixture(page);
  const state = { paid: false, writes: [] as { method: string; path: string; body: unknown }[] };
  const invoice = { invoiceId: "invoice-lost-1", invoiceNo: "INV-LOST-1", status: "UNPAID", amount: options.amount ?? 58000,
    finalAmount: options.amount ?? 58000, discountAmount: 0, payments: [], issuedAt: "2026-12-20T12:00:00Z", paidAt: null };
  const report = { lostCardReportId: "lost-1", reportCode: "LOST-1", status: "OPEN", context: "VISITOR_IN_PARKING",
    ticketPrice: 8000, lostCardFee: 50000, reporterName: "Khách kiểm thử", reporterPhone: "0900000000", notificationTime: "2026-12-20T12:00:00Z",
    timeOfLost: "2026-12-20T12:00:00Z", createdAt: "2026-12-20T12:00:00Z" };
  await page.route("**/lost-card-reports/lost-1", (route) => route.fulfill({ json: { success: true, data: {
    lostCardReport: report, invoice: { ...invoice, status: state.paid ? "PAID" : "UNPAID" }, licensePlate: "59A12345",
    oldCardNumber: "CARD-1", customerName: null, parkingSession: null, subscription: null,
  } } }));
  await page.route("**/invoices/invoice-lost-1/payments**", async (route) => {
    const request = route.request();
    const path = new URL(request.url()).pathname;
    state.writes.push({ method: request.method(), path, body: request.postDataJSON() });
    if (options.fail) return route.fulfill({ status: 409, json: { success: false, message: "Đã có giao dịch đang chờ thanh toán" } });
    const data = path.endsWith("/sepay") ? { invoiceId: invoice.invoiceId, paymentId: "payment-1", transactionRef: "CPR12345678",
      qrCodeUrl: "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+j4ioAAAAASUVORK5CYII=",
      bankCode: "VCB", accountNumber: "0123456789", accountHolder: "COPARKING TEST",
      expiresAt: new Date(Date.now() + (options.expired ? -1000 : 600000)).toISOString() }
      : path.endsWith("/vnpay") ? { paymentUrl: "http://127.0.0.1:4174/tests/vnpay-checkout", transactionRef: "VNP123" }
      : (state.paid = true, { paymentId: "cash-1" });
    return route.fulfill({ json: { success: true, message: "Thành công", data } });
  });
  await page.route("**/tests/vnpay-checkout", (route) => route.fulfill({ contentType: "text/html", body: "VNPay checkout" }));
  await page.goto("/tests/catalog-pricing-harness.html?page=lost-card-detail&reportId=lost-1&payment=paid");
  await expect(page.getByRole("button", { name: "Thu tiền mặt", exact: true })).toBeVisible();
  return state;
}

test("lost card: VNPay opens the gateway immediately without a confirmation modal", async ({ page }) => {
  const state = await fixture(page);
  await page.getByRole("button", { name: "Thanh toán VNPay", exact: true }).click();
  await expect(page).toHaveURL(/vnpay-checkout$/);
  expect(state.writes).toHaveLength(1);
  expect(state.writes[0].path).toMatch(/payments\/vnpay$/);
});

test("lost card: SePay shows QR immediately and waits for backend payment confirmation", async ({ page }) => {
  const state = await fixture(page);
  await page.getByRole("button", { name: "Thanh toán SePay", exact: true }).click();
  const qr = page.getByRole("dialog", { name: "Thanh toán SePay", exact: true });
  await expect(qr.getByRole("img", { name: /QR chuyển khoản SePay/ })).toBeVisible();
  await expect(qr.getByText("CPR12345678", { exact: true })).toBeVisible();
  await expect(page.getByRole("dialog", { name: "Xác nhận thanh toán", exact: true })).toHaveCount(0);
  await expect(page.getByRole("button", { name: "Thu tiền mặt", exact: true })).toBeDisabled();
  await expect(page.getByRole("button", { name: "Thanh toán VNPay", exact: true })).toBeDisabled();
  expect(state.paid).toBe(false);
  state.paid = true;
  await expect(qr).toHaveCount(0, { timeout: 8000 });
  await expect(page.getByText("Đã xác nhận thanh toán SePay. Bạn có thể tiếp tục hoàn tất phiếu.", { exact: true })).toBeVisible();
  expect(state.writes).toHaveLength(1);
  expect(state.writes[0].path).toMatch(/payments\/sepay$/);
});

test("lost card: cash still needs confirmation and selecting SePay starts QR immediately", async ({ page }) => {
  const state = await fixture(page);
  await page.getByRole("button", { name: "Thu tiền mặt", exact: true }).click();
  const cash = page.getByRole("dialog", { name: "Xác nhận thanh toán", exact: true });
  await expect(cash.getByRole("button", { name: "Xác nhận đã thanh toán", exact: true })).toBeVisible();
  expect(state.writes).toEqual([]);
  await cash.getByRole("button", { name: "Phương thức thanh toán", exact: true }).click();
  await page.getByRole("button", { name: "SePay", exact: true }).click();
  await expect(page.getByRole("dialog", { name: "Thanh toán SePay", exact: true })).toBeVisible();
  await expect(cash).toHaveCount(0);
  expect(state.writes).toHaveLength(1);
});

test("lost card: expired SePay QR does not mark invoice paid", async ({ page }) => {
  const state = await fixture(page, { expired: true });
  await page.getByRole("button", { name: "Thanh toán SePay", exact: true }).click();
  await expect(page.getByRole("alert").filter({ hasText: "Mã QR đã hết hạn" })).toBeVisible();
  await expect(page.getByRole("button", { name: "Thu tiền mặt", exact: true })).toBeEnabled();
  expect(state.paid).toBe(false);
  expect(state.writes).toHaveLength(1);
});

test("lost card: failed SePay initialization shows an error and allows retry", async ({ page }) => {
  const state = await fixture(page, { fail: true });
  await page.getByRole("button", { name: "Thanh toán SePay", exact: true }).click();
  await expect(page.getByText("Đã có giao dịch đang chờ thanh toán", { exact: true })).toBeVisible();
  await expect(page.getByRole("dialog", { name: "Thanh toán SePay", exact: true })).toHaveCount(0);
  await expect(page.getByRole("button", { name: "Thanh toán SePay", exact: true })).toBeEnabled();
  expect(state.paid).toBe(false);
});

test("lost card: small invoice offers SePay while VNPay is disabled", async ({ page }) => {
  await fixture(page, { amount: 8000 });
  await expect(page.getByRole("button", { name: "Thanh toán VNPay", exact: true })).toBeDisabled();
  await expect(page.getByRole("button", { name: "Thanh toán SePay", exact: true })).toBeEnabled();
});
