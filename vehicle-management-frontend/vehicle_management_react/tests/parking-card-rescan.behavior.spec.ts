import { expect, test, type Page, type Route, type WebSocketRoute } from "@playwright/test";

test.use({ launchOptions: { args: ["--use-fake-ui-for-media-stream", "--use-fake-device-for-media-stream"] } });

const uid = "2029a175-e3d0-4bfe-b883-07814ba5ce11";
const otherUid = "3029a175-e3d0-4bfe-b883-07814ba5ce12";
const envelope = (data: unknown) => ({ success: true, message: "ok", data });
const card = (value: string) => ({ cardId: `card-${value}`, cardNumber: "CARD-TEST", uid: value,
  cardTypeId: "visitor", status: "AVAILABLE", parkingLotId: "lot-1" });

async function fixture(page: Page, options: { registered?: boolean; spaceMode?: boolean } = {}) {
  const state = {
    validations: [] as Array<{ uid: string; direction: string; lot: string }>,
    ocr: 0,
    errors: [] as string[],
    rejected: new Map<string, string>(),
    validationHandler: null as ((route: Route, value: string) => Promise<void>) | null,
    ocrHandler: null as ((route: Route, count: number) => Promise<void>) | null,
    readerRequests: [] as string[],
    readerHandler: null as ((route: Route, lotId: string) => Promise<void>) | null,
    readerFailure: false,
    holds: [] as string[],
    readerOptions: {
      "lot-1": [{ deviceId: "reader-a", parkingLotId: "lot-1", deviceCode: "RFID_TEST", name: "Đầu đọc A" }],
      "lot-2": [
        { deviceId: "reader-b1", parkingLotId: "lot-2", deviceCode: "RFID_B1", name: "Đầu đọc B1" },
        { deviceId: "reader-b2", parkingLotId: "lot-2", deviceCode: "RFID_B2", name: "Đầu đọc B2" },
      ],
      "lot-3": [],
    } as Record<string, Array<{ deviceId: string; parkingLotId: string; deviceCode: string; name: string }>>,
  };
  page.on("pageerror", (error) => state.errors.push(error.message));
  await page.addInitScript(() => {
    const authority = "http://localhost:8081/realms/vehicle-management";
    const exp = Math.floor(Date.now() / 1000) + 3600;
    const profile = { iss: authority, aud: "vehicle-management-frontend", sub: "operator", exp, iat: exp - 3600 };
    const encode = (value: object) => btoa(JSON.stringify(value)).replaceAll("+", "-").replaceAll("/", "_").replaceAll("=", "");
    sessionStorage.setItem(`oidc.user:${authority}:vehicle-management-frontend`, JSON.stringify({
      access_token: `${encode({ alg: "none" })}.${encode({ ...profile, account_id: "operator" })}.signature`,
      expires_at: exp, profile, scope: "openid profile email roles", token_type: "Bearer",
    }));
  });
  let scanSocket: WebSocketRoute | undefined;
  let scanSubscription = "";
  await page.routeWebSocket("**/ws", (socket) => {
    socket.onMessage((message) => {
      const frame = String(message);
      if (frame.startsWith("CONNECT")) socket.send("CONNECTED\nversion:1.2\nheart-beat:0,0\n\n\u0000");
      if (frame.startsWith("SUBSCRIBE") && frame.includes("/card-scans")) {
        scanSocket = socket;
        scanSubscription = /\nid:([^\n]+)/.exec(frame)?.[1] ?? "";
      }
    });
  });
  await page.route("**/vehicle-management/api/**", async (route) => {
    const url = new URL(route.request().url()), path = url.pathname;
    let data: unknown = [];
    if (path.endsWith("/card-reader-options")) {
      const lotId = url.searchParams.get("parkingLotId")!;
      state.readerRequests.push(lotId);
      if (state.readerHandler) return state.readerHandler(route, lotId);
      return route.fulfill(state.readerFailure
        ? { status: 503, json: { success: false, message: "Không tải được danh sách đầu đọc RFID." } }
        : { json: envelope(state.readerOptions[lotId] ?? []) });
    }
    if (path.endsWith("/operation-validation")) {
      const value = url.searchParams.get("cardUid")!;
      state.validations.push({ uid: value, direction: url.searchParams.get("direction")!, lot: url.searchParams.get("parkingLotId")! });
      if (state.validationHandler) return state.validationHandler(route, value);
      const message = state.rejected.get(value);
      const validated = options.registered ? { ...card(value), cardTypeId: "registered", status: "ASSIGNED",
        registeredVehicleTypeId: "motorbike", registeredVehicleTypeName: "Xe máy" } : card(value);
      return route.fulfill(message ? { status: 409, json: { success: false, message } } : { json: envelope(validated) });
    }
    if (path.endsWith("/check-in/preview")) return route.fulfill({ json: envelope({
      customerType: options.registered ? "SUBSCRIPTION" : "VISITOR", parkingLotId: "lot-1", zoneId: "zone-1",
      vehicleTypeId: "motorbike", trackingMode: options.spaceMode ? "SPACE" : "CAPACITY",
      physicalAvailable: 3, visitorAvailable: 2, selectionRequired: false, recommendedParkingSpaceId: "space-1",
      eligibleSpaces: [{ parkingSpaceId: "space-1", code: "A-01", status: options.registered ? "RESERVED" : "AVAILABLE" }],
    }) });
    if (path.endsWith("/check-in/space-holds")) {
      state.holds.push(route.request().postData()!);
      return route.fulfill({ json: envelope({ holdId: `hold-${state.holds.length}`, parkingSpaceId: "space-1", parkingSpaceCode: "A-01",
        parkingLotId: "lot-1", zoneId: "zone-1", customerType: "VISITOR", status: "HELD",
        serverTime: new Date().toISOString(), expiresAt: new Date(Date.now() + 120000).toISOString() }) });
    }
    if (path.endsWith("/ocr/license-plate")) {
      const count = ++state.ocr;
      if (state.ocrHandler) return state.ocrHandler(route, count);
      data = { licensePlate: `59A0000${count}`, formattedLicensePlate: `59A-000.0${count}`, confidence: .99, needsReview: false };
    } else if (path.endsWith("/parking-lots")) data = [
      { parkingLotId: "lot-1", organizationId: "org-1", code: "LOT-TEST", name: "Bãi thử", status: "ACTIVE" },
      { parkingLotId: "lot-2", organizationId: "org-1", code: "LOT-B", name: "Bãi thử B", status: "ACTIVE" },
      { parkingLotId: "lot-3", organizationId: "org-1", code: "LOT-C", name: "Bãi thử C", status: "ACTIVE" },
    ];
    else if (path.endsWith("/lanes")) {
      const direction = url.searchParams.get("direction") ?? "IN";
      data = [{ laneId: `lane-${direction}`, gateId: "gate-1", code: `LANE-${direction}`, name: "Làn thử", direction, status: "ACTIVE" }];
    } else if (path.endsWith("/zones")) data = [{ zoneId: "zone-1", parkingLotId: "lot-1", parkingLevelId: "level-1", code: "Z1", name: "Khu thử", status: "ACTIVE", trackingMode: options.spaceMode ? "SPACE" : "CAPACITY" }];
    else if (path.endsWith("/levels")) data = [{ parkingLevelId: "level-1", parkingLotId: "lot-1", code: "GROUND", name: "Tầng trệt", status: "ACTIVE" }];
    else if (path.endsWith("/gates")) data = [{ gateId: "gate-1", zoneId: "zone-1", code: "G1", name: "Cổng thử", status: "ACTIVE" }];
    else if (path.endsWith("/vehicle-types")) data = [{ vehicleTypeId: "motorbike", code: "MOTORBIKE", name: "Xe máy", isActive: true }];
    else if (path.endsWith("/card-types")) data = [{ cardTypeId: "visitor", code: "VISITOR", name: "Thẻ vãng lai", isActive: true },
      { cardTypeId: "registered", code: "REGISTERED", name: "Thẻ đăng ký", isActive: true }];
    else if (path.endsWith("/open-by-card")) data = { customerType: "VISITOR", parkingSession: { parkingSessionId: "session-1", parkingLotId: "lot-1", vehicleTypeId: "motorbike", status: "OPEN" } };
    return route.fulfill({ json: envelope(data) });
  });
  await page.goto("/tests/catalog-pricing-harness.html?page=swipe");
  await expect(page.getByRole("button", { name: "Chọn làn xe", exact: true }).first()).toContainText("LANE-IN");
  const input = page.getByPlaceholder("Quẹt hoặc nhập UID thẻ", { exact: true });
  const captureSources = async () => Promise.all(["Ảnh biển số", "Ảnh xe / phương tiện", "Ảnh người / tài xế"].map(async (name) => {
    const image = page.getByRole("img", { name, exact: true });
    await expect(image).toBeVisible();
    return image.getAttribute("src");
  }));
  return { state, input, captureSources, async enableRfid() {
    await expect(page.getByRole("button", { name: "Mã đầu đọc RFID", exact: true })).toContainText("RFID_TEST");
    await page.getByRole("checkbox", { name: "Nhận quẹt RFID", exact: true }).check();
    await expect.poll(() => scanSubscription).not.toBe("");
  }, async scan(id: string, value = uid, direction = "IN", options: { lotId?: string; readerCode?: string; errorMessage?: string } = {}) {
    const event = { eventId: id, eventType: "RFID_CARD_SCANNED", parkingLotId: options.lotId ?? "lot-1", occurredAt: new Date().toISOString(),
      status: options.errorMessage ? "REJECTED" : "ACCEPTED",
      summary: { cardUid: value, direction, laneId: `lane-${direction}`, deviceCode: options.readerCode ?? "RFID_TEST", errorMessage: options.errorMessage } };
    scanSocket!.send(`MESSAGE\nsubscription:${scanSubscription}\nmessage-id:${id}\ncontent-type:application/json\n\n${JSON.stringify(event)}\u0000`);
  } };
}

test("registered check-in displays its allocated space without a temporary hold or countdown", async ({ page }, testInfo) => {
  const f = await fixture(page, { registered: true, spaceMode: true });
  await f.input.fill(uid);
  await f.captureSources();
  const location = page.locator('section[aria-live="polite"]').filter({ hasText: "Ô cố định được cấp" });
  await expect(location.getByText("A-01", { exact: true })).toBeVisible();
  await expect(location).toContainText("GROUND — Tầng trệt → Z1 — Khu thử");
  await expect(location).not.toContainText(/tạm giữ|\d{2}:\d{2}/);
  await expect(page.getByRole("button", { name: /Xác nhận check-in/ })).toBeEnabled();
  const before = await f.captureSources();
  await page.clock.install();
  await page.clock.fastForward(125000);
  await expect(f.input).toHaveValue(uid);
  expect(await f.captureSources()).toEqual(before);
  expect(f.state.holds).toEqual([]);
  await page.screenshot({ path: testInfo.outputPath("registered-fixed-space.png"), animations: "disabled" });
  expect(f.state.errors).toEqual([]);
});

test("visitor hold expiry clears the attempt, preserves operation settings and discards an older image upload", async ({ page }, testInfo) => {
  const f = await fixture(page, { spaceMode: true });
  await f.enableRfid();
  await f.scan("visitor-expiry");
  await f.captureSources();
  await page.getByRole("button", { name: "Chọn loại xe check-in", exact: true }).click();
  await page.getByRole("button", { name: "Xe máy", exact: true }).click();
  await expect(page.getByText("Ô được hệ thống tạm giữ", { exact: true })).toBeVisible();
  await expect.poll(() => f.state.holds.length).toBe(1);
  await page.getByPlaceholder("Nhập ghi chú nếu có...").fill("Lượt sắp hết hạn");
  const settingNames = ["Chọn bãi xe vận hành", "Chọn làn xe", "Chọn camera", "Mã đầu đọc RFID"];
  const settings = await Promise.all(settingNames.map((name) => page.getByRole("button", { name, exact: true }).first().innerText()));
  await page.clock.install();
  await page.evaluate(() => {
    const original = HTMLCanvasElement.prototype.toBlob;
    HTMLCanvasElement.prototype.toBlob = function (callback, type, quality) {
      HTMLCanvasElement.prototype.toBlob = original;
      (window as typeof window & { releaseOldUpload: () => void }).releaseOldUpload = () => original.call(this, callback, type, quality);
    };
  });
  const chooser = page.waitForEvent("filechooser");
  await page.getByRole("button", { name: /Tải ảnh lên/ }).click();
  await (await chooser).setFiles({ name: "old-plate.png", mimeType: "image/png",
    buffer: Buffer.from("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M/wHwAF/gL+AvZ9WQAAAABJRU5ErkJggg==", "base64") });
  await expect.poll(() => page.evaluate(() => typeof (window as typeof window & { releaseOldUpload?: () => void }).releaseOldUpload)).toBe("function");
  await page.clock.fastForward(121000);
  await expect(f.input).toHaveValue("");
  await expect(page.getByPlaceholder("VD: 30A-123.45")).toHaveValue("");
  await expect(page.getByPlaceholder("Nhập ghi chú nếu có...")).toHaveValue("");
  for (const name of ["Ảnh biển số", "Ảnh xe / phương tiện", "Ảnh người / tài xế"]) {
    await expect(page.getByRole("img", { name, exact: true })).toHaveCount(0);
  }
  const expiryMessage = "Đã hết thời gian giữ ô. Vui lòng quét lại thẻ.";
  await expect(page.getByRole("status").filter({ hasText: expiryMessage })).toBeVisible();
  await expect(page.getByRole("alert").filter({ hasText: expiryMessage })).toHaveCount(0);
  await expect(page.getByText("Ô được hệ thống tạm giữ", { exact: true })).toHaveCount(0);
  await expect(page.getByRole("checkbox", { name: "Nhận quẹt RFID", exact: true })).toBeChecked();
  expect(await Promise.all(settingNames.map((name) => page.getByRole("button", { name, exact: true }).first().innerText()))).toEqual(settings);
  await page.evaluate(() => (window as typeof window & { releaseOldUpload: () => void }).releaseOldUpload());
  await page.clock.runFor(1000);
  await expect(f.input).toHaveValue("");
  await expect(page.getByPlaceholder("VD: 30A-123.45")).toHaveValue("");
  await expect(page.getByRole("img", { name: "Ảnh biển số", exact: true })).toHaveCount(0);
  expect(f.state.ocr).toBe(1);
  expect(f.state.holds).toHaveLength(1);
  await page.screenshot({ path: testInfo.outputPath("visitor-expired-reset.png"), animations: "disabled" });
  await f.scan("visitor-rescan-after-expiry");
  await page.clock.runFor(1200);
  await expect.poll(() => f.state.ocr).toBe(2);
  await f.captureSources();
  await expect(f.input).toHaveValue(uid);
  expect(f.state.errors).toEqual([]);
});

test("complete UUID input validates and recaptures all three images when the same UUID is entered again", async ({ page }) => {
  const f = await fixture(page);
  await f.input.fill(uid.slice(0, -1));
  await expect(page.getByText("Chưa nhập đủ UUID", { exact: true })).toBeVisible();
  expect(f.state.validations).toHaveLength(0);
  await f.input.fill(uid);
  await expect.poll(() => f.state.ocr).toBe(1);
  const before = await f.captureSources();
  // Completion selects the UUID so a keyboard reader can type the same value again.
  await expect(f.input).toHaveJSProperty("selectionStart", 0);
  await expect(f.input).toHaveJSProperty("selectionEnd", 36);
  await f.input.pressSequentially(uid);
  await expect.poll(() => f.state.ocr).toBe(2);
  const after = await f.captureSources();
  after.forEach((source, index) => expect(source).not.toBe(before[index]));
  expect(f.state.validations).toEqual([{ uid, lot: "lot-1", direction: "IN" }, { uid, lot: "lot-1", direction: "IN" }]);
  await expect(page.getByRole("button", { name: "Chọn loại xe check-in", exact: true })).toContainText("Chọn loại xe");
  expect(f.state.errors).toEqual([]);
});

test("Enter flushes UUID validation once and pasting the same UUID starts a new validation", async ({ page }) => {
  const f = await fixture(page);
  await f.input.fill(uid);
  await f.input.press("Enter");
  await expect.poll(() => f.state.ocr).toBe(1);
  expect(f.state.validations).toHaveLength(1);
  await f.input.evaluate((element, value) => {
    const data = new DataTransfer(); data.setData("text/plain", value);
    element.dispatchEvent(new ClipboardEvent("paste", { clipboardData: data, bubbles: true, cancelable: true }));
  }, uid);
  await expect.poll(() => f.state.ocr).toBe(2);
  expect(f.state.validations).toHaveLength(2);
});

test("invalid UUID and wrong-lot card show specific errors and never capture", async ({ page }) => {
  const f = await fixture(page);
  await f.input.fill("xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx");
  await expect(page.getByText(/UUID thẻ phải có 36 ký tự/).first()).toBeVisible();
  expect(f.state.validations).toHaveLength(0);
  f.state.rejected.set(uid, "Thẻ không thuộc bãi xe đang chọn.");
  await f.input.fill(uid);
  await expect(page.getByText("Thẻ không thuộc bãi xe đang chọn.", { exact: true }).first()).toBeVisible();
  expect(f.state.ocr).toBe(0);
  await expect(page.getByRole("img", { name: "Ảnh biển số", exact: true })).toHaveCount(0);
});

test("every physical RFID rescan revalidates and captures new images while duplicate delivery is ignored", async ({ page }) => {
  const f = await fixture(page);
  await f.enableRfid();
  await f.scan("scan-1");
  await expect.poll(() => f.state.ocr).toBe(1);
  const before = await f.captureSources();
  await f.scan("scan-1");
  await f.scan("scan-2");
  await expect.poll(() => f.state.ocr).toBe(2);
  const after = await f.captureSources();
  after.forEach((source, index) => expect(source).not.toBe(before[index]));
  expect(f.state.validations).toHaveLength(2);
  expect(f.state.errors).toEqual([]);
});

test("RFID rescan detects a newly blocked card, clears previous evidence and shows the backend rejection", async ({ page }) => {
  const f = await fixture(page);
  await f.enableRfid();
  await f.scan("scan-1");
  await expect.poll(() => f.state.ocr).toBe(1);
  await f.captureSources();
  f.state.rejected.set(uid, "Thẻ đang bị khóa.");
  await f.scan("scan-2");
  await expect(page.getByText("Thẻ đang bị khóa.", { exact: true }).first()).toBeVisible();
  expect(f.state.validations).toHaveLength(2);
  expect(f.state.ocr).toBe(1);
  for (const name of ["Ảnh biển số", "Ảnh xe / phương tiện", "Ảnh người / tài xế"]) {
    await expect(page.getByRole("img", { name, exact: true })).toHaveCount(0);
  }
});

test("an RFID checkout scan changes direction, validates and captures again", async ({ page }) => {
  const f = await fixture(page);
  await f.enableRfid();
  await f.scan("scan-in");
  await expect.poll(() => f.state.ocr).toBe(1);
  await f.scan("scan-out", uid, "OUT");
  await expect.poll(() => f.state.ocr).toBe(2);
  expect(f.state.validations.map((call) => call.direction)).toEqual(["IN", "OUT"]);
  await expect(page.getByRole("tab", { name: "Check-out", exact: true })).toHaveAttribute("aria-selected", "true");
  expect(f.state.errors).toEqual([]);
});

test("a slow validation response cannot capture or overwrite a later card", async ({ page }) => {
  const f = await fixture(page);
  let finishFirst!: () => void;
  const delayed = new Promise<void>((resolve) => { finishFirst = resolve; });
  f.state.validationHandler = async (route, value) => {
    if (value === uid) await delayed;
    await route.fulfill({ json: envelope(card(value)) });
  };
  await f.input.fill(uid);
  await expect.poll(() => f.state.validations.length).toBe(1);
  await f.input.fill(otherUid);
  await expect.poll(() => f.state.ocr).toBe(1);
  finishFirst();
  await expect(f.input).toHaveValue(otherUid);
  await expect(page.getByText("Thẻ hợp lệ", { exact: true })).toBeVisible();
  expect(f.state.validations).toHaveLength(2);
  expect(f.state.ocr).toBe(1);
  expect(f.state.errors).toEqual([]);
});

test("an OCR result from the previous scan cannot overwrite the new scan", async ({ page }) => {
  const f = await fixture(page);
  let finishFirst!: () => void;
  const delayed = new Promise<void>((resolve) => { finishFirst = resolve; });
  f.state.ocrHandler = async (route, count) => {
    if (count === 1) await delayed;
    await route.fulfill({ json: envelope({ licensePlate: count === 1 ? "OLD11111" : "NEW22222", confidence: .99 }) });
  };
  await f.input.fill(uid);
  await expect.poll(() => f.state.ocr).toBe(1);
  await f.input.fill(otherUid);
  await expect(page.getByPlaceholder("VD: 30A-123.45", { exact: true })).toHaveValue("NEW22222");
  finishFirst();
  await expect(page.getByPlaceholder("VD: 30A-123.45", { exact: true })).toHaveValue("NEW22222");
  expect(f.state.errors).toEqual([]);
});

async function changeLot(page: Page, code: "LOT-TEST" | "LOT-B" | "LOT-C") {
  await page.getByRole("button", { name: "Chọn bãi xe vận hành", exact: true }).click();
  await page.getByRole("button", { name: new RegExp(`^${code} —`) }).click();
}

test("a single reader is selected automatically and only becomes editable when RFID is enabled", async ({ page }) => {
  await page.addInitScript(() => localStorage.setItem("parking-operations-rfid-reader-code", "OLD-READER-OTHER-LOT"));
  const f = await fixture(page);
  const reader = page.getByRole("button", { name: "Mã đầu đọc RFID", exact: true });
  await expect(reader).toContainText("RFID_TEST");
  await expect(reader).toBeDisabled();
  expect(f.state.readerRequests).toEqual(["lot-1"]);
  await f.enableRfid();
  await expect(reader).toBeEnabled();
  await page.getByRole("checkbox", { name: "Nhận quẹt RFID", exact: true }).uncheck();
  await expect(reader).toBeDisabled();
  await f.input.fill(uid);
  await expect.poll(() => f.state.ocr).toBe(1);
  expect(f.state.errors).toEqual([]);
});

test("multiple readers require selection and changing lots clears the old reader", async ({ page }, testInfo) => {
  await fixture(page);
  const reader = page.getByRole("button", { name: "Mã đầu đọc RFID", exact: true });
  await changeLot(page, "LOT-B");
  await expect(reader).toContainText("Chọn đầu đọc RFID");
  await expect(reader).toBeDisabled();
  await page.getByRole("checkbox", { name: "Nhận quẹt RFID", exact: true }).check();
  await expect(reader).toBeEnabled();
  await expect(page.getByText("RFID: chọn đầu đọc để nhận thẻ", { exact: true })).toBeVisible();
  await reader.click();
  await expect(page.getByRole("button", { name: "RFID_TEST", exact: true })).toHaveCount(0);
  await page.getByRole("button", { name: "RFID_B2", exact: true }).click();
  await expect(reader).toContainText("RFID_B2");
  await page.screenshot({ path: testInfo.outputPath("rfid-reader-dropdown.png"), animations: "disabled" });
  await changeLot(page, "LOT-TEST");
  await expect(reader).toContainText("RFID_TEST");
  await expect(reader).toBeEnabled();
  await changeLot(page, "LOT-B");
  await expect(reader).toContainText("Chọn đầu đọc RFID");
});

test("a lot without active readers disables the dropdown and explains that manual UUID input is available", async ({ page }) => {
  const f = await fixture(page);
  await changeLot(page, "LOT-C");
  await expect(page.getByRole("button", { name: "Mã đầu đọc RFID", exact: true })).toBeDisabled();
  await expect(page.getByText("Bãi xe này chưa có đầu đọc RFID đang hoạt động. Bạn vẫn có thể nhập UUID thẻ trực tiếp.", { exact: true })).toBeVisible();
  await expect(f.input).toBeEnabled();
  await page.getByRole("checkbox", { name: "Nhận quẹt RFID", exact: true }).check();
  await expect(page.getByRole("button", { name: "Mã đầu đọc RFID", exact: true })).toBeDisabled();
  await expect(page.getByText("RFID: chưa có đầu đọc hoạt động", { exact: true })).toBeVisible();
});

test("a slow reader response from the old lot cannot replace the current lot's reader", async ({ page }) => {
  const f = await fixture(page);
  let finish!: () => void;
  const delayed = new Promise<void>((resolve) => { finish = resolve; });
  f.state.readerHandler = async (route, lotId) => {
    if (lotId === "lot-2") await delayed;
    await route.fulfill({ json: envelope(f.state.readerOptions[lotId]) });
  };
  await changeLot(page, "LOT-B");
  await expect.poll(() => f.state.readerRequests.includes("lot-2")).toBe(true);
  const reader = page.getByRole("button", { name: "Mã đầu đọc RFID", exact: true });
  await expect(reader).toContainText("Đang tải đầu đọc");
  await changeLot(page, "LOT-TEST");
  await expect(reader).toContainText("RFID_TEST");
  finish();
  await expect(reader).toContainText("RFID_TEST");
  expect(f.state.errors).toEqual([]);
});

test("reader loading failure is recoverable without retaining a reader from another lot", async ({ page }) => {
  const f = await fixture(page);
  f.state.readerFailure = true;
  await changeLot(page, "LOT-B");
  const reader = page.getByRole("button", { name: "Mã đầu đọc RFID", exact: true });
  await expect(reader).toContainText("Không tải được đầu đọc");
  await expect(reader).toBeDisabled();
  await expect(page.getByRole("alert")).toContainText("Không tải được danh sách đầu đọc RFID.");
  f.state.readerFailure = false;
  await page.getByRole("button", { name: "Thử tải lại đầu đọc RFID", exact: true }).click();
  await expect(reader).toContainText("Chọn đầu đọc RFID");
  expect(f.state.readerRequests.filter((lot) => lot === "lot-2")).toHaveLength(2);
});

test("a hardware 409 rejection displays its exact reason on the web even without another REST lookup", async ({ page }, testInfo) => {
  const f = await fixture(page);
  await f.enableRfid();
  const message = "Thẻ không thuộc bãi xe đang chọn.";
  await f.scan("rejected-1", uid, "IN", { errorMessage: message });
  const rejectionToasts = page.getByRole("status").filter({ hasText: message });
  await expect(rejectionToasts).toHaveCount(1);
  await expect(page.getByRole("alert").filter({ hasText: message })).toHaveCount(0);
  await expect(page.getByText("Không nhận lượt quẹt RFID", { exact: true })).toBeVisible();
  await expect(f.input).toHaveValue(uid);
  expect(f.state.validations).toHaveLength(0);
  expect(f.state.ocr).toBe(0);
  await page.screenshot({ path: testInfo.outputPath("rfid-rejected-card-error.png"), animations: "disabled" });
  await f.scan("rejected-2", uid, "IN", { errorMessage: message });
  await expect(rejectionToasts).toHaveCount(2);
  expect(f.state.errors).toEqual([]);
});

test("events from another reader or lot do not reset images or display their rejection", async ({ page }) => {
  const f = await fixture(page);
  await f.enableRfid();
  await f.scan("accepted-1");
  await expect.poll(() => f.state.ocr).toBe(1);
  const images = await f.captureSources();
  await f.scan("wrong-reader", otherUid, "IN", { readerCode: "FOREIGN-READER", errorMessage: "Lỗi đầu đọc khác" });
  await f.scan("wrong-lot", otherUid, "IN", { lotId: "lot-2", errorMessage: "Lỗi bãi khác" });
  await page.waitForTimeout(300);
  expect(f.state.validations).toHaveLength(1);
  expect(await f.captureSources()).toEqual(images);
  await expect(page.getByText("Lỗi đầu đọc khác", { exact: true })).toHaveCount(0);
  await expect(page.getByText("Lỗi bãi khác", { exact: true })).toHaveCount(0);
});
