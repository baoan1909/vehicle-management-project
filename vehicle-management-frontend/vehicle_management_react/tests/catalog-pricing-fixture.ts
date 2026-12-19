import type { Page } from "@playwright/test";
import type { CatalogRevision, RevisionKind } from "../src/features/catalog-revisions/api/catalogRevisionApi";

const envelope = (data: unknown, message = "Thành công") => ({ success: true, data, message, timestamp: new Date().toISOString() });
const lot = { parkingLotId: "lot-1", organizationId: "org-1", name: "Bãi kiểm thử", code: "LOT_1", status: "SETUP", managementState: "MANAGED", totalCapacity: 10,
  addressDisplay: "Địa chỉ đã xác nhận", currentWardCode: "00001", latitude: 10.8, longitude: 106.7, geocodingStatus: "MANUAL_CONFIRMED" };
export const plan = { pricePlanId: "plan-1", organizationId: "org-1", code: "VISITOR", name: "Kế hoạch hiện hành", appliesTo: "VISITOR", effectiveFrom: "2020-01-01", effectiveTo: "2099-12-31", isActive: true, lifecycleStatus: "ACTIVE" };
type Approval = { approvalRequestId: string; priceRuleId: string; status: string; note: string | null };
export async function fixture(page: Page, options: { failSecondVehicle?: boolean; failAllRuleSubmissions?: boolean; draftPlan?: boolean; missingPricing?: boolean } = {}) {
  let approvalVersion = 1;
  const state = {
    lot: { ...lot }, pricingReady: !options.missingPricing, vehicleTypesReady: true, ticketTypesReady: true,
    extraPlans: [] as typeof plan[],
    vouchers: ["ACTIVE", "DRAFT"].map((status, i) => ({ voucherId: `voucher-${i}`, code: `PROMO_${status}`, name: `Ưu đãi ${status}`, status, scopeType: "PARTNER", organizationId: "org-1", parkingLotId: null, discountType: "FIXED_AMOUNT", discountValue: 1000, maxDiscountAmount: null, minimumSubscriptionAmount: 0, maxRedemptions: null, maxRedemptionsPerCustomer: 1, validFrom: "2020-01-01T00:00:00Z", validTo: null, showOnDashboard: false, showOnSubscriptionPage: false, bannerTitle: null, bannerDescription: null, bannerPriority: 0 })),
    plan: { ...plan, isActive: !options.draftPlan, lifecycleStatus: options.draftPlan ? "DRAFT" : "ACTIVE" },
    vehicles: ["Xe máy", "Ô tô"].map((name, index) => ({ vehicleTypeId: `vehicle-${index + 1}`, organizationId: "org-1", code: index ? "CAR" : "MOTORBIKE", name, description: "Mô tả", isActive: false, lifecycleStatus: "DRAFT" })),
    tickets: [{ ticketTypeId: "ticket-1", organizationId: "org-1", code: "DAILY", name: "Vé ngày", description: "Vé theo lượt", status: "ACTIVE", durationDays: 1 }],
    rules: [{ priceRuleId: "rule-1", parkingLotId: "lot-1", pricePlanId: "plan-1", vehicleTypeId: "vehicle-1", ticketTypeId: "ticket-1", ruleName: "Giá xe máy ban ngày", basePrice: 5000, lostCardFee: 100000, unit: "TURN", timeFrom: "00:00:00", timeTo: "23:59:59", priority: 1, isActive: false, lifecycleStatus: "DRAFT" }],
    revisions: [] as CatalogRevision[], staleRevision: false,
    cardTypes: [{ cardTypeId: "card-type-1", code: "VISITOR_CARD", name: "Thẻ khách vãng lai", description: "Thẻ dùng lại", isActive: true, isReturnRequired: true }],
    approvals: [] as Approval[], enabledVehicles: [] as string[], reads: [] as string[], writes: [] as { path: string; method: string; body: any }[], unexpected: [] as string[],
  };
  page.on("pageerror", (error) => { state.unexpected.push(`JS: ${error.message}`); console.error("CATALOG_PRICING_PAGE_ERROR", error.message); });
  await page.route("**/*", async (route) => {
    const request = route.request();
    if (!["fetch", "xhr"].includes(request.resourceType())) return route.continue();
    const url = new URL(request.url()), path = url.pathname, method = request.method();
    if (method === "GET" && /\/price-rules(?:\/approvals)?$/.test(path)) state.reads.push(path);
    const body = request.postData() ? request.postDataJSON() : null;
    if (method !== "GET") state.writes.push({ path, method, body });
    let data: unknown;
    if (path.includes("/catalog/revisions/")) {
      const [kind, id, action] = path.split("/catalog/revisions/")[1].split("/") as [RevisionKind, string | undefined, string | undefined];
      const actor = new URL(page.url()).searchParams.get("actor");
      const capabilities = (item: CatalogRevision) => ({ ...item, canEdit: actor !== "readonly" && (!(kind === "TICKET_TYPE" || kind === "PRICE_PLAN") || actor !== "manager"), canPublish: actor !== "manager" && actor !== "readonly" });
      const sourceRows: any[] = kind === "PRICE_PLAN" ? [state.plan, ...state.extraPlans] : kind === "PRICE_RULE" ? state.rules : kind === "TICKET_TYPE" ? state.tickets : kind === "VEHICLE_TYPE" ? state.vehicles : kind === "VOUCHER" ? state.vouchers : state.cardTypes;
      const idKey = ({ PRICE_PLAN: "pricePlanId", PRICE_RULE: "priceRuleId", TICKET_TYPE: "ticketTypeId", VEHICLE_TYPE: "vehicleTypeId", VOUCHER: "voucherId", CARD_TYPE: "cardTypeId" } as const)[kind];
      const allowed = ({ PRICE_PLAN: ["code", "name", "description", "effectiveFrom", "effectiveTo"], PRICE_RULE: ["ruleName", "timeFrom", "timeTo", "basePrice", "unit", "lostCardFee", "priority"], TICKET_TYPE: ["code", "name", "description"], VEHICLE_TYPE: ["code", "name", "description"], CARD_TYPE: ["code", "name", "description", "isReturnRequired"], VOUCHER: ["code", "name", "description", "discountType", "discountValue", "maxDiscountAmount", "minimumSubscriptionAmount", "maxRedemptions", "maxRedemptionsPerCustomer", "validFrom", "validTo", "showOnDashboard", "showOnSubscriptionPage", "bannerTitle", "bannerDescription", "bannerPriority"] } as const)[kind];
      const existing = state.revisions.find((item) => item.revisionId === id && item.kind === kind);
      if (!id && method === "GET") data = state.revisions.filter((item) => item.kind === kind).map(capabilities);
      else if (!id && method === "POST") {
        const source = sourceRows.find((row) => row[idKey] === body.sourceId);
        if (!source) return route.fulfill({ status: 404, json: { message: "Không tìm thấy cấu hình" } });
        let item = state.revisions.find((row) => row.sourceId === body.sourceId && ["DRAFT", "PENDING"].includes(row.state));
        if (!item) {
          const fields = Object.fromEntries(allowed.map((key) => [key, source[key] == null ? null : String(source[key])]));
          item = { revisionId: `revision-${state.revisions.length + 1}`, kind, sourceId: body.sourceId, parkingLotId: body.parkingLotId ?? source.parkingLotId ?? null, sourceName: source.name ?? source.ruleName,
            state: "DRAFT", revision: 1, fields, originalFields: { ...fields }, sourceCurrent: true, canEdit: true, canPublish: true, requestedBy: "sender", approvedBy: null, createdAt: "2026-12-01T00:00:00Z", updatedAt: "2026-12-01T00:00:00Z", note: null, publishedId: null };
          state.revisions.push(item);
        }
        data = capabilities(item);
      } else if (!existing) return route.fulfill({ status: 404, json: { message: "Không tìm thấy bản nháp" } });
      else if (method === "GET") data = capabilities(existing);
      else {
        if (state.staleRevision || body.expectedRevision !== existing.revision) return route.fulfill({ status: 409, json: { message: "Bản chờ duyệt đã thay đổi. Hãy tải lại và kiểm tra phiên bản mới nhất." } });
        if (method === "PUT") existing.fields = { ...existing.fields, ...body.fields };
        else if (action === "submit") existing.state = "PENDING";
        else if (action === "cancel") existing.state = "CANCELLED";
        else if (action === "reject") { existing.state = "REJECTED"; existing.note = body.note; }
        else if (action === "publish") {
          const source = sourceRows.find((row) => row[idKey] === existing.sourceId);
          const changes = Object.fromEntries(Object.entries(existing.fields).map(([key, value]) => [key,
            value == null ? null : ["basePrice", "lostCardFee", "priority", "discountValue", "maxDiscountAmount", "minimumSubscriptionAmount", "maxRedemptions", "maxRedemptionsPerCustomer", "bannerPriority"].includes(key) ? Number(value) : ["isReturnRequired", "showOnDashboard", "showOnSubscriptionPage"].includes(key) ? value === "true" : value]));
          if (kind === "PRICE_RULE") {
            const replacement = { ...source, ...changes, priceRuleId: `published-${existing.revisionId}`, isActive: true, lifecycleStatus: "ACTIVE" };
            Object.assign(source, { isActive: false, lifecycleStatus: "INACTIVE" }); state.rules.push(replacement); existing.publishedId = replacement.priceRuleId;
          } else { Object.assign(source, changes); existing.publishedId = existing.sourceId; }
          existing.state = "PUBLISHED";
        }
        existing.revision++; data = capabilities(existing);
      }
    }
    else if (path.endsWith("/card-types") && method === "POST") {
      const created = { ...body, cardTypeId: `card-type-${state.cardTypes.length + 1}`, isActive: true };
      state.cardTypes.push(created); data = created;
    }
    else if (/\/card-types\/card-type-\d+$/.test(path) && method === "DELETE") {
      state.cardTypes.find((item) => item.cardTypeId === path.split("/").at(-1))!.isActive = false;
      data = null;
    }
    else if (path.endsWith("/card-types")) data = state.cardTypes;
    else if (path.endsWith("/data-exports/catalog")) data = ["vehicle-types", "ticket-types", "price-plans", "price-rules", "parking-lots"].map((id) => ({ id, title: id, path: `/api/catalog/${id}`, method: "GET", columns: [{ key: "name", label: "Tên" }] }));
    else if (path.endsWith("/activation-readiness")) data = {
      catalogAndPricingReady: state.pricingReady, vehicleTypesReady: state.vehicleTypesReady, ticketTypesReady: state.ticketTypesReady, activeZoneReady: true, activeGateReady: true, activeInLaneReady: true, activeOutLaneReady: true, publishedSpaceLayoutsReady: true, locationReady: true,
      ready: state.pricingReady && state.vehicleTypesReady && state.ticketTypesReady,
      missingItems: [...(state.pricingReady ? [] : ["Bật dịch vụ tại bãi và xuất bản đầy đủ giá đang hiệu lực"]),
        ...(state.vehicleTypesReady ? [] : ["Công bố và bật ít nhất một loại phương tiện phục vụ tại bãi"]),
        ...(state.ticketTypesReady ? [] : ["Công bố và bật ít nhất một loại vé phục vụ tại bãi"])],
    };
    else if (path.endsWith("/lot-1/activate")) {
      if (!state.pricingReady || !state.vehicleTypesReady || !state.ticketTypesReady) return route.fulfill({ status: 409, json: { success: false, message: "Cấu hình đã thay đổi. Vui lòng hoàn tất điều kiện kích hoạt." } });
      state.lot.status = "ACTIVE"; data = state.lot;
    }
    else if (path.endsWith("/responsibility")) data = { organizationName: "Partner kiểm thử", managers: [{ accountId: "manager-1", displayName: "Manager kiểm thử", fullName: "Manager kiểm thử", username: "manager" }] };
    else if (path.endsWith("/parking-lots")) data = [state.lot];
    else if (path.endsWith("/levels")) data = [{ levelId: "level-1", name: "Tầng trệt", status: "ACTIVE" }];
    else if (path.endsWith("/space-summary")) data = { total: 10, available: 10, occupied: 0, reserved: 0 };
    else if (path.endsWith("/zones")) data = [{ zoneId: "zone-1", name: "Khu A", parkingLotId: "lot-1", status: "ACTIVE", trackingMode: "AREA" }];
    else if (path.endsWith("/gates")) data = [{ gateId: "gate-1", zoneId: "zone-1", name: "Cổng A", status: "ACTIVE" }];
    else if (path.endsWith("/lanes")) data = ["IN", "OUT"].map((direction) => ({ laneId: direction, gateId: "gate-1", direction, name: direction, status: "ACTIVE" }));
    else if (options.failAllRuleSubmissions && /price-rules\/rule-\d+\/submit$/.test(path)) {
      return route.fulfill({ status: 404, json: { success: false, message: "Không tìm thấy dữ liệu được yêu cầu." } });
    }
    else if (/price-rules\/rule-1\/(submit|approve|reject)$/.test(path)) {
      const action = path.split("/").at(-1);
      if (action === "submit") state.approvals = [{ approvalRequestId: "approval-1", priceRuleId: "rule-1", status: "PENDING", note: null }];
      else {
        if (body.approvalRequestId !== state.approvals[0]?.approvalRequestId) return route.fulfill({ status: 409, json: { success: false, message: "Bản chờ duyệt đã thay đổi. Hãy tải lại và kiểm tra nội dung mới nhất trước khi duyệt hoặc từ chối." } });
        state.approvals[0].status = action === "approve" ? "APPROVED" : "REJECTED";
        state.approvals[0].note = body.note;
        if (action === "approve") Object.assign(state.rules[0], { lifecycleStatus: "ACTIVE", isActive: true });
      }
      data = state.approvals[0];
    }
    else if (path.endsWith("/price-rules/approvals")) data = state.approvals;
    else if (/price-rules\/rule-[12]$/.test(path) && method === "PUT") {
      const rule = state.rules.find((item) => item.priceRuleId === path.split("/").at(-1))!;
      Object.assign(rule, body);
      state.approvals = state.approvals.map((approval) => approval.priceRuleId === rule.priceRuleId && approval.status === "PENDING"
        ? { ...approval, approvalRequestId: `approval-edited-${++approvalVersion}`, note: null } : approval);
      data = rule;
    }
    else if (path.endsWith("/price-rules")) data = state.rules;
    else if (path.endsWith("/price-plans")) data = [state.plan, ...state.extraPlans];
    else if (path.endsWith("/vouchers")) data = state.vouchers;
    else if (/platform-fees\/fee-[A-Z]+\/versions$/.test(path)) data = [];
    else if (path.endsWith("/platform-fees/configuration")) data = { maxPartnerTotalRate: 0.25, version: 1 };
    else if (path.endsWith("/platform-fees")) {
      const status = url.searchParams.get("status");
      const items = ["ACTIVE", "DRAFT"].filter((item) => !status || status === item).map((status) => ({ platformFeeTypeId: `fee-${status}`, feeCode: `FEE_${status}`, name: `Phí ${status}`, description: "Mô tả", feeBasis: "AFTER_DISCOUNT", stackable: false, scopeType: "GLOBAL", status, currentFeeRate: 0.1, activeRuleVersion: { feeRate: 0.1, effectiveFrom: "2020-01-01", status: "ACTIVE" } }));
      data = { items, page: 0, size: 10, totalElements: items.length, totalPages: 1 };
    }
    else if (/vehicle-types\/vehicle-[12]\/activate$/.test(path)) {
      const id = path.split("/").at(-2)!;
      if (id === "vehicle-2" && options.failSecondVehicle) return route.fulfill({ status: 409, json: { success: false, message: "Loại xe thứ hai thiếu điều kiện" } });
      const vehicle = state.vehicles.find((item) => item.vehicleTypeId === id)!;
      Object.assign(vehicle, { lifecycleStatus: "ACTIVE", isActive: true }); data = vehicle;
    }
    else if (path.includes("/public/") && path.endsWith("/vehicle-types")) data = [];
    else if (path.endsWith("/vehicle-types")) data = state.vehicles;
    else if (path.endsWith("/ticket-types")) data = state.tickets;
    else if (/availability\/vehicle-types\/vehicle-[12]$/.test(path)) {
      const id = path.split("/").at(-1)!; if (!state.enabledVehicles.includes(id)) state.enabledVehicles.push(id);
      data = { parkingLotId: "lot-1", excludedVehicleTypeIds: state.vehicles.filter((item) => !state.enabledVehicles.includes(item.vehicleTypeId)).map((item) => item.vehicleTypeId), excludedTicketTypeIds: [], drainingVehicleTypeIds: [], drainingTicketTypeIds: [] };
    }
    else if (path.endsWith("/availability")) data = { parkingLotId: "lot-1", excludedVehicleTypeIds: ["vehicle-1", "vehicle-2"].filter((id) => !state.enabledVehicles.includes(id)), excludedTicketTypeIds: [], drainingVehicleTypeIds: [], drainingTicketTypeIds: [] };
    else { state.unexpected.push(`${method} ${path}`); return route.fulfill({ status: 404, json: { success: false, message: "Missing fixture" } }); }
    return route.fulfill({ json: envelope(data) });
  });
  return state;
}

