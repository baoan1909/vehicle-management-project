import { expect, test, type Page } from "@playwright/test";

const registerUrl = "**/vehicle-management/api/public/auth/register";
const envelope = (data: unknown, message = "ok") => ({ success: true, message, data, timestamp: new Date().toISOString() });

test.beforeEach(async ({ page }) => {
  await page.route("**/vehicle-management/api/**", (route) => route.fulfill({ contentType: "application/json", body: JSON.stringify(envelope([])) }));
});

async function fillRegistration(page: Page) {
  await page.goto("/register");
  await page.locator("#fullName").fill("Nguyễn Văn An");
  await page.locator("#registerUsername").fill("customer01");
  await page.locator("#email").fill("customer01@example.com");
  await page.locator("#registerPassword").fill("Example123!");
  await page.locator("#confirmPassword").fill("Example123!");
  await page.getByRole("checkbox").check();
}

for (const scenario of [
  { field: "email", id: "email", code: "EMAIL_ALREADY_EXISTS", status: 409, message: "Email này đã được sử dụng. Vui lòng dùng email khác hoặc đăng nhập.", replacement: "customer02@example.com" },
  { field: "username", id: "registerUsername", code: "USERNAME_ALREADY_EXISTS", status: 409, message: "Tên đăng nhập đã tồn tại. Vui lòng chọn tên khác.", replacement: "customer02" },
  { field: "password", id: "registerPassword", code: "PASSWORD_POLICY_VIOLATION", status: 400, message: "Mật khẩu chưa đáp ứng chính sách bảo mật của hệ thống. Vui lòng chọn mật khẩu khác.", replacement: "OtherExample123!" },
  { field: "fullName", id: "fullName", code: "AUTH_INVALID_INPUT", status: 400, message: "Họ và tên không hợp lệ. Vui lòng kiểm tra lại.", replacement: "Nguyễn Văn Bình" },
]) {
  test(`registration displays the backend message at the ${scenario.field} field and clears it on edit`, async ({ page }) => {
    await page.route(registerUrl, (route) => route.fulfill({
      status: scenario.status, contentType: "application/json",
      body: JSON.stringify({ success: false, message: scenario.message, data: { status: scenario.status, code: scenario.code, field: scenario.field } }),
    }));
    await fillRegistration(page);
    await page.getByRole("button", { name: "Tạo tài khoản", exact: true }).click();
    await expect(page.getByRole("alert")).toHaveText(scenario.message);
    await expect(page.locator(`#${scenario.id}-error`)).toHaveText(scenario.message);
    await expect(page.locator(`#${scenario.id}`)).toBeFocused();
    await expect(page.locator(`#${scenario.id}`)).toHaveAttribute("aria-invalid", "true");
    await expect(page.locator("#email")).toHaveValue("customer01@example.com");
    await page.locator(`#${scenario.id}`).fill(scenario.replacement);
    await expect(page.getByRole("alert")).toHaveCount(0);
    await expect(page.locator(`#${scenario.id}-error`)).toHaveCount(0);
  });
}

test("registration keeps an actionable form-level error when the conflicting field is unknown", async ({ page }) => {
  const message = "Email hoặc tên đăng nhập đã được sử dụng. Vui lòng kiểm tra lại.";
  await page.route(registerUrl, (route) => route.fulfill({ status: 409, contentType: "application/json", body: JSON.stringify({ success: false, message, data: { code: "ACCOUNT_ALREADY_EXISTS" } }) }));
  await fillRegistration(page);
  await page.getByRole("button", { name: "Tạo tài khoản", exact: true }).click();
  await expect(page.getByRole("alert")).toHaveText(message);
  await expect(page.locator('input[aria-invalid="true"]')).toHaveCount(0);
});

test("registration preserves a clear service-unavailable message", async ({ page }) => {
  const message = "Không thể kết nối dịch vụ đăng ký tài khoản. Vui lòng thử lại sau.";
  await page.route(registerUrl, (route) => route.fulfill({ status: 503, contentType: "application/json", body: JSON.stringify({ success: false, message, data: { status: 503 } }) }));
  await fillRegistration(page);
  await page.getByRole("button", { name: "Tạo tài khoản", exact: true }).click();
  await expect(page.getByRole("alert")).toHaveText(message);
  await expect(page.getByRole("button", { name: "Tạo tài khoản", exact: true })).toBeEnabled();
});

test("successful registration still displays the verification message and clears the form", async ({ page }) => {
  const message = "Vui lòng kiểm tra email để xác minh tài khoản.";
  await page.route(registerUrl, (route) => route.fulfill({ status: 201, contentType: "application/json", body: JSON.stringify(envelope({ nextAction: "VERIFY_EMAIL" }, message)) }));
  await fillRegistration(page);
  await page.getByRole("button", { name: "Tạo tài khoản", exact: true }).click();
  await expect(page.getByRole("status").filter({ hasText: message })).toBeVisible();
  await expect(page.locator("#email")).toHaveValue("");
  await expect(page.locator("#registerPassword")).toHaveValue("");
});

test("expired OIDC callback explains the session problem and retry starts from a clean login URL", async ({ page }) => {
  await page.goto("/login?code=expired-code&state=missing-state");
  await expect(page.getByRole("alert")).toContainText("Phiên đăng nhập đã hết hạn hoặc không còn hợp lệ. Vui lòng đăng nhập lại.");
  await expect(page.getByRole("alert")).not.toContainText("No matching state");
  await page.route("**/login", (route) => route.fulfill({ contentType: "text/html", body: "<h1>New login attempt</h1>" }));
  await page.getByRole("button", { name: "Thử lại", exact: true }).click();
  await expect(page).toHaveURL(/\/login$/);
  await expect(page.getByRole("heading", { name: "New login attempt" })).toBeVisible();
});

test("login connection failure does not expose an English transport exception", async ({ page }) => {
  await page.route("**/.well-known/openid-configuration", (route) => route.abort("connectionrefused"));
  await page.goto("/login");
  await expect(page.getByRole("alert")).toContainText("Không thể kết nối dịch vụ đăng nhập. Vui lòng kiểm tra kết nối mạng và thử lại.");
  await expect(page.getByRole("alert")).not.toContainText("Failed to fetch");
});

for (const scenario of [
  { code: "access_denied", message: "Yêu cầu đăng nhập chưa được chấp thuận hoặc đã bị hủy. Vui lòng đăng nhập lại." },
  { code: "temporarily_unavailable", message: "Dịch vụ đăng nhập đang gặp sự cố. Vui lòng thử lại sau." },
  { code: "unknown_provider_failure", message: "Không thể xác nhận phiên đăng nhập. Vui lòng đăng nhập lại." },
]) {
  test(`OIDC ${scenario.code} has a safe Vietnamese explanation`, async ({ page }) => {
    await page.addInitScript(() => {
      if (window.location.origin !== "http://127.0.0.1:4174") return;
      localStorage.setItem("oidc.auth-message-test", JSON.stringify({
        id: "auth-message-test", created: Math.floor(Date.now() / 1000), request_type: "si:r",
        authority: "http://localhost:8081/realms/vehicle-management", client_id: "vehicle-management-frontend",
        redirect_uri: "http://localhost:5173/login", scope: "openid profile email roles",
      }));
    });
    await page.goto(`/login?error=${scenario.code}&error_description=private-provider-details&state=auth-message-test`);
    await expect(page.getByRole("alert")).toContainText(scenario.message);
    await expect(page.getByRole("alert")).not.toContainText("private-provider-details");
    await expect(page.getByRole("button", { name: "Thử lại", exact: true })).toBeVisible();
  });
}
