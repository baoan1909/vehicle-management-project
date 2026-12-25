import { expect, type Page } from "@playwright/test";

export const api = "**/vehicle-management/api";
export const accountId = "00000000-0000-0000-0000-0000000000f1";
export const lotId = "00000000-0000-0000-0000-0000000000f2";
export const zoneId = "00000000-0000-0000-0000-0000000000f3";
export const vehicleTypeId = "00000000-0000-0000-0000-0000000000f4";
export const reservationId = "00000000-0000-0000-0000-0000000000f5";
export const invoiceId = "00000000-0000-0000-0000-0000000000f6";
export const envelope = (data: unknown) => ({ success: true, message: "ok", data, timestamp: new Date().toISOString() });
export const wallet = { walletId: "wallet-flow", ownerType: "CUSTOMER", currency: "VND", availableBalance: 120000, pendingBalance: 0, heldBalance: 0, status: "ACTIVE" };
export const transaction = { financialTransactionId: "transaction-flow", transactionCode: "TX-FLOW", transactionType: "INVOICE_PAYMENT", status: "POSTED", currency: "VND", occurredAt: new Date().toISOString() };
export const lot = { parkingLotId: lotId, code: "FLOW", name: "Bãi kiểm thử", status: "ACTIVE", addressDisplay: "Địa chỉ kiểm thử", vehicleTypes: [{ vehicleTypeId, name: "Xe máy" }] };
export const option = { zoneId, zoneName: "Khu kiểm thử", trackingMode: "CAPACITY", available: 5, spaces: [], prepaidAmount: 5000 };
export function reservation(status = "PENDING_PAYMENT") {
  return {
    reservationId, parkingLotId: lotId, zoneId, parkingSpaceId: null, vehicleTypeId, licensePlate: "59A12345", status, invoiceId,
    prepaidAmount: 5000, paymentHoldExpiresAt: new Date(Date.now() + 600000).toISOString(),
    paidAt: status === "HELD" ? new Date().toISOString() : null,
    checkInDeadline: new Date(Date.now() + 3600000).toISOString(), qrPayload: null, qrCodeDataUrl: null,
    accessToken: "qa-reservation-capability", parkingLevelName: null, zoneName: "Khu kiểm thử", parkingSpaceCode: null, parkingLotName: lot.name,
  };
}

export type ApiCall = { method: string; path: string; url: string; body: unknown; authenticated: boolean };
export async function criticalFixture(page: Page, permissions?: string[], customerContext = true) {
  if (permissions) {
    const authority = "http://localhost:8081/realms/vehicle-management";
    const encode = (value: object) => Buffer.from(JSON.stringify(value)).toString("base64url");
    const exp = Math.floor(Date.now() / 1000) + 3600;
    const profile = { iss: authority, aud: "vehicle-management-frontend", sub: accountId, exp, iat: exp - 3600, preferred_username: "flow-user" };
    await page.addInitScript(({ authority, profile, accessToken }) => {
      sessionStorage.setItem(`oidc.user:${authority}:vehicle-management-frontend`, JSON.stringify({
        access_token: accessToken, expires_at: profile.exp, profile, scope: "openid profile email roles", token_type: "Bearer",
      }));
    }, { authority, profile, accessToken: `${encode({ alg: "none" })}.${encode({ ...profile, account_id: accountId })}.signature` });
  }
  await page.routeWebSocket("**/vehicle-management/api/**", () => {});
  await page.route("https://*.tile.openstreetmap.org/**", (route) => route.abort());
  const calls: ApiCall[] = [];
  page.on("request", (request) => {
    const url = new URL(request.url());
    if (!url.pathname.startsWith("/vehicle-management/api/")) return;
    let body: unknown;
    try { body = request.postDataJSON(); } catch { body = null; }
    calls.push({ method: request.method(), path: url.pathname.replace("/vehicle-management/api", ""), url: request.url(), body, authenticated: Boolean(request.headers().authorization) });
  });
  await page.route(`${api}/**`, async (route) => {
    const url = new URL(route.request().url());
    const path = url.pathname.replace("/vehicle-management/api", "");
    let data: unknown = [];
    if (path === "/public/application-time") data = { timeZone: "Asia/Ho_Chi_Minh" };
    else if (path === "/iam/accounts/current-access") data = {
      accountId, accountStatus: "ACTIVE", accessRevision: "flow-1", accessState: "ACTIVE", roleCode: "CUSTOM_FLOW_ROLE", username: "flow-user",
      onboardingRequired: false, permissionCodes: permissions ?? [], requiredAction: null, customerContext,
      ...(customerContext ? { customerStatus: "ACTIVE", customerApprovalStatus: "APPROVED" } : { employeeStatus: "ACTIVE" }),
    };
    else if (path === "/iam/accounts/onboarding") data = {
      account: { accountId, accountStatus: "ACTIVE", roleCode: "CUSTOM_FLOW_ROLE", username: "flow-user", emailVerified: true },
      onboardingRequired: false, profile: { fullName: "Flow User", userProfileStatus: "ACTIVE" },
    };
    else if (path.endsWith("/unread/count")) data = { unreadCount: 0, unreadCountByType: {} };
    else if (path.includes("/active-guide") || path.includes("/deletion/") || path.endsWith("/avatar-status")) data = null;
    else if (path === "/billing/wallets/me") data = wallet;
    else if (path === "/billing/wallets/me/transactions") data = [transaction];
    else if (path === "/billing/wallets/me/topups/order-flow") data = { topupOrderId: "order-flow", status: "PENDING", amount: 50000 };
    else if (path === "/public/parking-lots/directory" || path === "/parking/parking-lots") data = [lot];
    else if (path === "/public/parking-map/features") data = { customerParkingMapEnabled: true, publicNearbySearchEnabled: true, geocodingProviderEnabled: false };
    else if (path === "/public/parking/reservations/options") data = [option];
    else if (path === `/parking/reservations/${reservationId}` || path === `/public/parking/reservations/${reservationId}`) data = reservation();
    else if (path.endsWith("/levels")) data = [];
    else if (path.endsWith("/zones")) data = [{ zoneId, parkingLotId: lotId, code: "Z-FLOW", name: "Khu kiểm thử", status: "ACTIVE", trackingMode: "CAPACITY", capacity: 10 }];
    else if (path === "/parking/gates") data = [{ gateId: "gate-flow", zoneId, code: "G-FLOW", name: "Cổng kiểm thử", status: "ACTIVE" }];
    else if (path.endsWith("/lanes")) data = [{ laneId: "lane-flow", gateId: "gate-flow", code: "LANE-FLOW", name: "Làn kiểm thử", direction: url.searchParams.get("direction") ?? "IN", status: "ACTIVE" }];
    else if (path === "/catalog/vehicle-types") data = [{ vehicleTypeId, code: "MOTORBIKE", name: "Xe máy", isActive: true }];
    else if (path === "/catalog/card-types") data = [{ cardTypeId: "card-type-flow", code: "VISITOR", name: "Thẻ lượt", isActive: true }];
    return route.fulfill({ json: envelope(data) });
  });
  return calls;
}

export function expectNoMutations(calls: ApiCall[]) {
  expect(calls.filter((call) => call.method !== "GET" && call.method !== "OPTIONS")).toEqual([]);
}
