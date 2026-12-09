import { expect, test, type Page } from "@playwright/test";
const api = "**/vehicle-management/api/**";
const envelope = (data: unknown) => ({ data, success: true, message: "ok", timestamp: new Date().toISOString() });

async function setup(page: Page, allowed = true) {
  await page.addInitScript(() => {
    const encode = (value: object) => btoa(JSON.stringify(value)).replaceAll("+", "-").replaceAll("/", "_").replaceAll("=", "");
    const authority = "http://localhost:8081/realms/vehicle-management", client = "vehicle-management-frontend";
    const profile = { sub: "actor-export", account_id: "actor-export", iss: authority, aud: client, preferred_username: "exporter", exp: Math.floor(Date.now() / 1000) + 3600, iat: Math.floor(Date.now() / 1000) };
    sessionStorage.setItem(`oidc.user:${authority}:${client}`, JSON.stringify({ access_token: `${encode({ alg: "none" })}.${encode(profile)}.signature`, expires_at: profile.exp, profile, scope: "openid profile email roles", token_type: "Bearer" }));
  });
  const requests: URL[] = [];
  await page.route(api, async route => {
    const url = new URL(route.request().url());
    let data: unknown = [];
    if (url.pathname.endsWith("/iam/accounts/current-access")) data = { accountId: "actor-export", accountStatus: "ACTIVE", accessRevision: "export-1", accessState: "ACTIVE", onboardingRequired: false, permissionCodes: allowed ? ["CARD_READ_ALL"] : [], requiredAction: null, roleCode: "CUSTOM_EXPORT_READER", username: "exporter" };
    else if (url.pathname.endsWith("/iam/accounts/onboarding")) data = { onboardingRequired: false, profile: { fullName: "Nguyễn An" } };
    else if (url.pathname.endsWith("/data-exports/catalog")) data = allowed ? [{ id: "cards", title: "Xuất dữ liệu thẻ", path: "/api/access-control/cards", method: "GET", columns: [{ key: "cardNumber", label: "Mã thẻ" }, { key: "customerFullName", label: "Khách hàng" }] }] : [];
    else if (url.searchParams.has("exportFormat")) {
      requests.push(url);
      if (url.searchParams.get("exportFormat") === "count") data = { count: 2 };
      else return route.fulfill({ contentType: "text/csv;charset=UTF-8", headers: { "Content-Disposition": "attachment; filename=\"cards.csv\"", "X-Export-Row-Count": "2" }, body: '\uFEFF"Mã thẻ"\r\n"0001"\r\n' });
    } else if (url.pathname.endsWith("/unread/count")) data = { unreadCount: 0 };
    return route.fulfill({ contentType: "application/json", body: JSON.stringify(envelope(data)) });
  });
  await page.goto("/tests/list-export-harness.html");
  return requests;
}

test("drawer selects columns only in the download and preserves the visible table", async ({ page }) => {
  const requests = await setup(page);
  await page.getByRole("button", { name: "Xuất dữ liệu", exact: true }).click();
  const drawer = page.getByRole("dialog");
  await expect(drawer.getByRole("heading", { name: "Xuất dữ liệu thẻ" })).toBeVisible();
  await expect(drawer.getByText("2 bản ghi")).toBeVisible();
  await page.screenshot({ path: "test-results/list-export-drawer.png" });
  await drawer.getByLabel("Khách hàng", { exact: true }).uncheck();
  await expect(page.getByRole("columnheader", { name: "Khách hàng", exact: true })).toBeVisible();
  await drawer.getByText("CSV", { exact: true }).click();
  const downloaded = page.waitForEvent("download");
  await drawer.getByRole("button", { name: "Xuất file", exact: true }).click();
  expect((await downloaded).suggestedFilename()).toBe("cards.csv");
  const request = requests.find(url => url.searchParams.get("exportFormat") === "csv")!;
  expect(JSON.parse(request.searchParams.get("exportColumns")!)).toEqual(["cardNumber"]);
  expect(request.searchParams.get("keyword")).toBe("khach");
  expect(request.searchParams.get("parkingLotId")).toBe("lot-1");
});

test("all three scopes preserve parent context and page keys preserve displayed order", async ({ page }) => {
  const requests = await setup(page);
  await page.getByRole("button", { name: "Xuất dữ liệu", exact: true }).click();
  const drawer = page.getByRole("dialog");
  await expect(drawer.getByText("2 bản ghi")).toBeVisible();
  await drawer.getByText("Trang hiện tại", { exact: true }).click();
  await expect.poll(() => requests.at(-1)?.searchParams.get("exportScope")).toBe("page");
  expect(JSON.parse(requests.at(-1)!.searchParams.get("exportRows")!)).toEqual(["card-2", "card-1"]);
  await drawer.getByText("Toàn bộ danh sách", { exact: true }).click();
  await expect.poll(() => requests.at(-1)?.searchParams.get("exportScope")).toBe("all");
  expect(requests.at(-1)?.searchParams.get("keyword")).toBeNull();
  expect(requests.at(-1)?.searchParams.get("parkingLotId")).toBe("lot-1");
  await drawer.getByRole("button", { name: "Bỏ chọn tất cả", exact: true }).click();
  await expect(drawer.getByRole("button", { name: "Xuất file", exact: true })).toBeDisabled();
  await expect(drawer.getByText("Vui lòng chọn ít nhất một cột.")).toBeVisible();
});

test("no export action appears without permission from the backend catalog", async ({ page }) => {
  await setup(page, false);
  await expect(page.getByRole("heading", { name: "Danh sách thẻ" })).toBeVisible();
  await expect(page.getByRole("button", { name: "Xuất dữ liệu", exact: true })).toHaveCount(0);
});
