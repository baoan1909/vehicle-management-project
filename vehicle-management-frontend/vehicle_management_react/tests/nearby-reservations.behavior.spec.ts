import { expect, test, type Locator, type Page } from "@playwright/test";
import { accountId, api, criticalFixture, envelope, lot, reservation, reservationId } from "./critical-flow-fixture";

test.use({
  geolocation: { latitude: 10.850123, longitude: 106.771234 },
  permissions: ["geolocation"],
});

async function nearbyFixture(page: Page, customer = false) {
  const calls = await criticalFixture(page, customer ? ["PAYMENT_CREATE_OWN"] : undefined);
  await page.route(`${api}/notifications/broadcast-announcements/active`, (route) => route.fulfill({ json: envelope([{
    broadcastId: "booking-announcement", title: "Chào mừng đến với CoiParking", message: "Thông báo kiểm thử đặt chỗ",
    status: "PUBLISHED", enabled: true, displayOrder: 1,
  }]) }));
  await page.route(`${api}/public/parking-lots/nearby?**`, (route) => route.fulfill({ json: envelope([{
    ...lot, latitude: 10.85, longitude: 106.77, distanceMeters: 91, distanceKm: 0.091,
  }]) }));
  await page.route(`${api}/public/parking-lots`, (route) => route.fulfill({ json: envelope([lot]) }));
  return calls;
}

const modalClose = (dialog: Locator) => dialog.locator(".vm-shared-modal-panel > header").getByRole("button", { name: "Đóng", exact: true });

async function expectUncovered(locator: Locator) {
  await expect(locator).toBeInViewport();
  await expect.poll(() => locator.evaluate((element) => {
    const bounds = element.getBoundingClientRect();
    const top = document.elementFromPoint(bounds.x + bounds.width / 2, bounds.y + bounds.height / 2);
    return top === element || element.contains(top);
  })).toBe(true);
}

for (const viewport of [{ width: 1440, height: 720 }, { width: 390, height: 760 }]) {
  test(`booking stays above the navbar and ticker with a scrollable body at ${viewport.width}px`, async ({ page }, testInfo) => {
    await page.setViewportSize(viewport);
    const calls = await nearbyFixture(page);
    await page.goto("/parking-lots/nearby");
    await expect(page.locator(".vm-announcement-ticker")).toBeVisible();
    const map = page.locator(".leaflet-container");
    await map.evaluate((element) => { element.setAttribute("data-booking-map", "original"); });
    const card = page.getByRole("article").filter({ hasText: lot.name });
    await card.getByRole("button", { name: new RegExp(lot.name) }).click();
    const opener = card.getByRole("button", { name: "Đặt chỗ trước", exact: true });
    await opener.click();
    const dialog = page.getByRole("dialog", { name: "Đặt chỗ trước", exact: true });
    await expect(dialog.getByRole("heading", { name: lot.name, exact: true })).toBeVisible();
    const heading = dialog.getByRole("heading", { name: "Đặt chỗ trước", exact: true });
    await expectUncovered(heading);
    await expectUncovered(modalClose(dialog));
    const bounds = (await dialog.locator(".vm-shared-modal-panel").boundingBox())!;
    const inset = viewport.width > 768 ? 15 : 0;
    expect(bounds.y).toBeGreaterThanOrEqual(inset);
    expect(bounds.y + bounds.height).toBeLessThanOrEqual(viewport.height - inset);
    expect(bounds.x).toBeGreaterThanOrEqual(inset);
    expect(bounds.x + bounds.width).toBeLessThanOrEqual(viewport.width - inset);

    await dialog.getByRole("button", { name: "Loại xe đặt chỗ", exact: true }).click();
    await expectUncovered(page.getByRole("button", { name: "Xe máy", exact: true }));
    await page.keyboard.press("Escape");
    await expect(dialog).toBeVisible();
    await dialog.getByRole("button", { name: "Loại xe đặt chỗ", exact: true }).click();
    await page.getByRole("button", { name: "Xe máy", exact: true }).click();
    await dialog.getByRole("button", { name: "Khu vực đặt chỗ", exact: true }).click();
    await page.getByRole("button", { name: /Khu kiểm thử.*còn 5/ }).click();
    await dialog.getByLabel("Biển số", { exact: true }).fill("59A12345");
    await dialog.getByRole("checkbox").check();
    const payment = dialog.getByRole("button", { name: /Xác nhận và thanh toán/ });
    await payment.scrollIntoViewIfNeeded();
    await expect(payment).toBeEnabled();
    await expectUncovered(payment);
    await expectUncovered(heading);
    await expectUncovered(modalClose(dialog));
    await page.screenshot({ path: testInfo.outputPath("booking-modal.png"), animations: "disabled" });
    await modalClose(dialog).click();
    await expect(dialog).toHaveCount(0);
    await expect(opener).toBeFocused();
    await expect(page.locator("body")).not.toHaveCSS("overflow", "hidden");
    await expect(map).toHaveAttribute("data-booking-map", "original");
    expect(calls.some((call) => call.path.startsWith("/parking/reservations"))).toBe(false);
    expect(calls.filter((call) => call.path.includes("/reservations") && call.method === "POST")).toEqual([]);
  });
}

test("guest reservations link aligns with lookup and returns to the same plate and map", async ({ page }, testInfo) => {
  const calls = await nearbyFixture(page);
  await page.goto("/parking-lots/nearby?tab=lookup");
  const lookup = page.getByRole("tabpanel", { name: "Tra cứu vị trí đỗ xe", exact: true });
  const input = lookup.getByRole("textbox", { name: "Biển số xe", exact: true });
  await lookup.getByRole("button", { name: "Bãi xe tra cứu", exact: true }).click();
  await lookup.getByRole("button", { name: `${lot.name} — ${lot.addressDisplay}`, exact: true }).click();
  await input.fill("59A12345");
  const opener = lookup.getByRole("link", { name: "Đặt chỗ của tôi", exact: true });
  const heading = lookup.getByRole("heading", { name: "Tra cứu vị trí đỗ xe", exact: true });
  await opener.scrollIntoViewIfNeeded();
  const linkBounds = (await opener.boundingBox())!;
  const titleBounds = (await heading.boundingBox())!;
  expect(Math.abs(linkBounds.y + linkBounds.height / 2 - titleBounds.y - titleBounds.height / 2)).toBeLessThan(2);
  expect(linkBounds.x).toBeGreaterThan(titleBounds.x + titleBounds.width);
  await expect(opener.locator(".fa-arrow-right")).toHaveCount(1);
  await opener.locator(".fa-arrow-right").click();
  const dialog = page.getByRole("dialog", { name: "Đặt chỗ của tôi", exact: true });
  await expect(dialog.getByText(/Khách vãng lai/)).toBeVisible();
  await expectUncovered(modalClose(dialog));
  await page.screenshot({ path: testInfo.outputPath("guest-reservations-modal.png"), animations: "disabled" });
  await dialog.getByRole("link", { name: "Tra cứu vị trí đỗ xe", exact: true }).click();
  await expect(dialog).toHaveCount(0);
  await expect(page).toHaveURL(/\/parking-lots\/nearby\?tab=lookup$/);
  await expect(input).toHaveValue("59A12345");
  await expect(input).toBeFocused();
  expect(calls.some((call) => call.path.startsWith("/parking/reservations"))).toBe(false);
});

test("customer opens owned and saved reservations in the popup and only dismisses the top confirmation", async ({ page }, testInfo) => {
  const calls = await nearbyFixture(page, true);
  const savedId = "saved-reservation";
  await page.addInitScript(({ accountId, savedId }) => {
    localStorage.setItem(`parking.guest-reservations:account:${accountId}`, JSON.stringify([{ id: savedId, token: "saved-token" }]));
  }, { accountId, savedId });
  await page.route(`${api}/parking/reservations/mine`, (route) => route.fulfill({ json: envelope([reservation("HELD")]) }));
  await page.route(`${api}/parking/reservations/${reservationId}`, (route) => route.fulfill({ json: envelope(reservation("HELD")) }));
  await page.route(`${api}/public/parking/reservations/${savedId}`, (route) => {
    expect(route.request().headers()["x-reservation-access"]).toBe("saved-token");
    expect(route.request().headers().authorization).toBeUndefined();
    return route.fulfill({ json: envelope({ ...reservation("HELD"), reservationId: savedId, licensePlate: "51F99999" }) });
  });
  await page.goto("/parking-lots/nearby?tab=lookup");
  const opener = page.getByRole("tabpanel", { name: "Tra cứu vị trí đỗ xe", exact: true }).getByRole("link", { name: "Đặt chỗ của tôi", exact: true });
  await opener.click();
  const list = page.getByRole("dialog", { name: "Đặt chỗ của tôi", exact: true });
  const ownedItem = list.getByRole("link", { name: /59A12345/ });
  await expect(ownedItem).toBeVisible();
  const findParking = list.getByRole("link", { name: "Tìm bãi xe", exact: true });
  const findBounds = (await findParking.boundingBox())!;
  const itemBounds = (await ownedItem.boundingBox())!;
  expect(findBounds.y + findBounds.height).toBeLessThanOrEqual(itemBounds.y);
  await expect(list.getByRole("link", { name: /51F99999/ })).toBeVisible();
  const bounds = (await list.locator(".vm-shared-modal-panel").boundingBox())!;
  expect(bounds.width).toBeLessThanOrEqual(720);
  await page.screenshot({ path: testInfo.outputPath("customer-reservations-modal.png"), animations: "disabled" });
  await ownedItem.click();
  const detail = page.getByRole("dialog", { name: "Chi tiết đặt chỗ", exact: true });
  await expect(detail.getByText("59A12345", { exact: true })).toBeVisible();
  await expect.poll(() => calls.some((call) => call.path === `/parking/reservations/${reservationId}` && call.authenticated)).toBe(true);
  await detail.getByRole("button", { name: "Hủy đặt chỗ", exact: true }).click();
  const confirmation = page.getByRole("dialog", { name: "Hủy đặt chỗ", exact: true });
  await expectUncovered(confirmation.getByRole("button", { name: "Xác nhận", exact: true }));
  await page.keyboard.press("Escape");
  await expect(confirmation).toHaveCount(0);
  await expect(detail).toBeVisible();
  await expect(page.locator("body")).toHaveCSS("overflow", "hidden");
  await detail.getByRole("button", { name: "Danh sách đặt chỗ", exact: true }).click();
  await list.getByRole("link", { name: /51F99999/ }).click();
  await expect(detail.getByText("51F99999", { exact: true })).toBeVisible();
  await expect(page).toHaveURL(/\/parking-lots\/nearby\?tab=lookup$/);
  expect(calls.filter((call) => call.path.includes("/reservations") && call.method === "POST")).toEqual([]);
  await page.keyboard.press("Escape");
  await expect(detail).toHaveCount(0);
  await expect(opener).toBeFocused();
  await expect(page.locator("body")).not.toHaveCSS("overflow", "hidden");
});

test("customer reservation list retries a failed read inside the popup", async ({ page }) => {
  await nearbyFixture(page, true);
  let reads = 0;
  await page.route(`${api}/parking/reservations/mine`, (route) => ++reads === 1
    ? route.fulfill({ status: 500, json: { message: "internal database detail" } })
    : route.fulfill({ json: envelope([reservation("HELD")]) }));
  await page.goto("/parking-lots/nearby");
  await page.getByRole("link", { name: "Đặt chỗ của tôi", exact: true }).click();
  const dialog = page.getByRole("dialog", { name: "Đặt chỗ của tôi", exact: true });
  await expect(dialog.getByRole("alert")).toBeVisible();
  await expect(dialog.getByText("Bạn chưa có đặt chỗ nào")).toHaveCount(0);
  await expect(dialog).not.toContainText("internal database detail");
  await dialog.getByRole("button", { name: /Thử lại/ }).click();
  await expect(dialog.getByRole("link", { name: /59A12345/ })).toBeVisible();
  expect(reads).toBe(2);
});

test("payment return opens reservation details above the page and preserves unrelated query parameters on close", async ({ page }) => {
  await nearbyFixture(page);
  await page.addInitScript(({ reservationId }) => {
    sessionStorage.setItem("parking.guest-reservation-current", JSON.stringify([{ id: reservationId, token: "return-token" }]));
  }, { reservationId });
  await page.route(`${api}/public/parking/reservations/${reservationId}`, (route) => route.fulfill({ json: envelope(reservation("HELD")) }));
  await page.goto(`/parking-lots/nearby?tab=lookup&reservationId=${reservationId}`);
  const dialog = page.getByRole("dialog", { name: "Chi tiết đặt chỗ", exact: true });
  await expect(dialog.getByText("59A12345", { exact: true })).toBeVisible();
  await expectUncovered(modalClose(dialog));
  await modalClose(dialog).click();
  await expect(page).toHaveURL(/\/parking-lots\/nearby\?tab=lookup$/);
  await expect(page.getByRole("textbox", { name: "Biển số xe", exact: true })).toBeVisible();
  // Guest access is cleared after the popup unmounts, through the StrictMode-safe cleanup microtask.
  await expect.poll(() => page.evaluate(() => sessionStorage.getItem("parking.guest-reservation-current"))).toBeNull();
});

test("an expired guest access code shows an error within the reservation popup", async ({ page }) => {
  await nearbyFixture(page);
  await page.goto(`/parking-lots/nearby?reservationId=${reservationId}`);
  const dialog = page.getByRole("dialog", { name: "Chi tiết đặt chỗ", exact: true });
  await expect(dialog.getByRole("alert")).toBeVisible();
  await expect(page.getByRole("heading", { name: "Không thể hiển thị trang", exact: true })).toHaveCount(0);
  await modalClose(dialog).click();
  await expect(page).toHaveURL(/\/parking-lots\/nearby$/);
});
