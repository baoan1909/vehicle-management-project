import { expect, test, type Page } from "@playwright/test";

async function openGuide(page: Page) {
  await page.route("**/vehicle-management/api/**", (route) => route.fulfill({ json: {
    success: true,
    data: route.request().url().includes("/public/application-time") ? { timeZone: "Asia/Ho_Chi_Minh" } : [],
  } }));
  await page.goto("/guide");
  await expect(page.getByRole("heading", { name: "Hướng dẫn sử dụng CoParking", exact: true })).toBeVisible();
  await expect(page.locator(".tw-pointer-events-none.tw-transition-opacity[aria-hidden]")).toHaveCSS("opacity", "0");
}

for (const mobile of [false, true]) test(`public guide tabs and FAQ work (${mobile ? "mobile" : "desktop"})`, async ({ page }, testInfo) => {
  await page.setViewportSize(mobile ? { width: 320, height: 844 } : { width: 1440, height: 1000 });
  await openGuide(page);
  const panel = page.getByRole("tabpanel");
  await expect(panel).toHaveAccessibleName("Khách vãng lai");
  await expect(panel.getByRole("heading", { level: 3 })).toHaveCount(4);
  await page.screenshot({ path: testInfo.outputPath(`guide-visitor-${mobile ? "mobile" : "desktop"}.png`), fullPage: true });

  await page.getByRole("tab", { name: "Khách đăng ký", exact: true }).click();
  await expect(panel).toHaveAccessibleName("Khách đăng ký");
  await expect(panel.getByRole("link", { name: "Đăng ký ngay", exact: true })).toHaveAttribute("href", "/register");
  await expect(panel.getByRole("heading", { name: "Quy định & lưu ý", exact: true })).toBeVisible();
  await page.screenshot({ path: testInfo.outputPath(`guide-customer-${mobile ? "mobile" : "desktop"}.png`), fullPage: true });

  await page.getByRole("tab", { name: "Câu hỏi thường gặp", exact: true }).click();
  const question = panel.getByRole("button", { name: "Mất thẻ xe thì làm gì?", exact: true });
  const answer = panel.getByRole("region", { name: "Mất thẻ xe thì làm gì?", exact: true });
  await question.click();
  await expect(question).toHaveAttribute("aria-expanded", "true");
  await expect(answer).toContainText("Hãy báo ngay cho nhân viên bãi xe");
  await page.screenshot({ path: testInfo.outputPath(`guide-faq-${mobile ? "mobile" : "desktop"}.png`), fullPage: true });
  await question.click();
  await expect(answer).toBeHidden();
  await expect(page.getByRole("link", { name: "Liên hệ hỗ trợ", exact: true })).toHaveAttribute("href", "/contact");
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth + 1)).toBe(true);
});

test("guide tabs support keyboard navigation and identify their panels", async ({ page }) => {
  await openGuide(page);
  const visitor = page.getByRole("tab", { name: "Khách vãng lai", exact: true });
  await visitor.focus();
  await visitor.press("ArrowRight");
  await expect(page.getByRole("tab", { name: "Khách đăng ký", exact: true })).toBeFocused();
  await expect(page.getByRole("tabpanel", { name: "Khách đăng ký", exact: true })).toBeVisible();
  await page.keyboard.press("End");
  await expect(page.getByRole("tab", { name: "Câu hỏi thường gặp", exact: true })).toBeFocused();
  await page.keyboard.press("Home");
  await expect(visitor).toBeFocused();
  await expect(visitor).toHaveAttribute("aria-selected", "true");
});
