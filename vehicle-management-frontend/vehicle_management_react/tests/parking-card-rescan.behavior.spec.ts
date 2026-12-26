import { expect, test, type Page, type Route, type WebSocketRoute } from "@playwright/test";

test.use({ launchOptions: { args: ["--use-fake-ui-for-media-stream", "--use-fake-device-for-media-stream"] } });

const uid = "2029a175-e3d0-4bfe-b883-07814ba5ce11";
const otherUid = "3029a175-e3d0-4bfe-b883-07814ba5ce12";
const envelope = (data: unknown) => ({ success: true, message: "ok", data });
const card = (value: string) => ({ cardId: `card-${value}`, cardNumber: "CARD-TEST", uid: value,
  cardTypeId: "visitor", status: "AVAILABLE", parkingLotId: "lot-1" });

async function fixture(page: Page) {
  const state = {
    validations: [] as Array<{ uid: string; direction: string; lot: string }>,
    ocr: 0,
    errors: [] as string[],
    rejected: new Map<string, string>(),
    validationHandler: null as ((route: Route, value: string) => Promise<void>) | null,
    ocrHandler: null as ((route: Route, count: number) => Promise<void>) | null,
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
    if (path.endsWith("/operation-validation")) {
      const value = url.searchParams.get("cardUid")!;
      state.validations.push({ uid: value, direction: url.searchParams.get("direction")!, lot: url.searchParams.get("parkingLotId")! });
      if (state.validationHandler) return state.validationHandler(route, value);
      const message = state.rejected.get(value);
      return route.fulfill(message ? { status: 409, json: { success: false, message } } : { json: envelope(card(value)) });
    }
    if (path.endsWith("/ocr/license-plate")) {
      const count = ++state.ocr;
      if (state.ocrHandler) return state.ocrHandler(route, count);
      data = { licensePlate: `59A0000${count}`, formattedLicensePlate: `59A-000.0${count}`, confidence: .99, needsReview: false };
    } else if (path.endsWith("/parking-lots")) data = [{ parkingLotId: "lot-1", organizationId: "org-1", code: "LOT-TEST", name: "Bãi thử", status: "ACTIVE" }];
    else if (path.endsWith("/lanes")) {
      const direction = url.searchParams.get("direction") ?? "IN";
      data = [{ laneId: `lane-${direction}`, gateId: "gate-1", code: `LANE-${direction}`, name: "Làn thử", direction, status: "ACTIVE" }];
    } else if (path.endsWith("/zones")) data = [{ zoneId: "zone-1", parkingLotId: "lot-1", code: "Z1", name: "Khu thử", status: "ACTIVE", trackingMode: "CAPACITY" }];
    else if (path.endsWith("/gates")) data = [{ gateId: "gate-1", zoneId: "zone-1", code: "G1", name: "Cổng thử", status: "ACTIVE" }];
    else if (path.endsWith("/vehicle-types")) data = [{ vehicleTypeId: "motorbike", code: "MOTORBIKE", name: "Xe máy", isActive: true }];
    else if (path.endsWith("/card-types")) data = [{ cardTypeId: "visitor", code: "VISITOR", name: "Thẻ vãng lai", isActive: true }];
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
    await page.getByRole("textbox", { name: "Mã đầu đọc RFID", exact: true }).fill("RFID_TEST");
    await page.getByRole("checkbox", { name: "Nhận quẹt RFID", exact: true }).check();
    await expect.poll(() => scanSubscription).not.toBe("");
  }, async scan(id: string, value = uid, direction = "IN") {
    const event = { eventId: id, eventType: "RFID_CARD_SCANNED", parkingLotId: "lot-1", occurredAt: new Date().toISOString(),
      summary: { cardUid: value, direction, laneId: `lane-${direction}`, deviceCode: "RFID_TEST" } };
    scanSocket!.send(`MESSAGE\nsubscription:${scanSubscription}\nmessage-id:${id}\ncontent-type:application/json\n\n${JSON.stringify(event)}\u0000`);
  } };
}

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
  await expect(page.getByText(/UUID thẻ phải có 36 ký tự/)).toBeVisible();
  expect(f.state.validations).toHaveLength(0);
  f.state.rejected.set(uid, "Thẻ không thuộc bãi xe đang chọn.");
  await f.input.fill(uid);
  await expect(page.getByText("Thẻ không thuộc bãi xe đang chọn.", { exact: true })).toBeVisible();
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
  await expect(page.getByText("Thẻ đang bị khóa.", { exact: true })).toBeVisible();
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
