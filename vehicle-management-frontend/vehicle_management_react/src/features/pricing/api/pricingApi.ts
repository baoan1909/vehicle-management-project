import { apiClient } from "@/core/api/apiClient";
import { apiEndpoints } from "@/core/api/apiEndpoints";
import type { PricePlanAppliesTo } from "@/features/pricing/components/pricingManageData";

type ApiResponse<T> = {
  success: boolean;
  message: string;
  data: T;
  timestamp: string;
};

export type PricePlanFilter = {
  appliesTo?: PricePlanAppliesTo;
  effectiveDate?: string;
  isActive?: boolean;
  keyword?: string;
  parkingLotId?: string;
};

export type CreatePricePlanRequest = {
  appliesTo: PricePlanAppliesTo;
  code: string;
  description?: string | null;
  effectiveFrom: string;
  effectiveTo?: string | null;
  name: string;
};

export type PriceRuleFilter = {
  parkingLotId?: string;
  isActive?: boolean;
  keyword?: string;
  pricePlanId?: string;
  ticketTypeId?: string;
  vehicleTypeId?: string;
};

export type PriceRuleApproval = {
  approvalRequestId: string;
  priceRuleId: string;
  status: "PENDING" | "APPROVED" | "REJECTED" | "CANCELLED";
  requestedBy: string;
  approvedBy: string | null;
  approvedAt: string | null;
  createdAt: string;
  note: string | null;
};

export function getPriceRuleApprovals(parkingLotId: string) {
  return apiClient<ApiResponse<PriceRuleApproval[]>>(`${apiEndpoints.catalog.priceRules}/approvals?parkingLotId=${encodeURIComponent(parkingLotId)}`);
}

export function submitPriceRule(priceRuleId: string) {
  return apiClient<ApiResponse<PriceRuleApproval>>(`${apiEndpoints.catalog.priceRules}/${priceRuleId}/submit`, { method: "POST" });
}

export function reviewPriceRule(priceRuleId: string, approve: boolean, note: string, approvalRequestId: string) {
  return apiClient<ApiResponse<PriceRuleApproval>>(`${apiEndpoints.catalog.priceRules}/${priceRuleId}/${approve ? "approve" : "reject"}`, { method: "POST", body: { approvalRequestId, note } });
}

export type CreatePriceRuleRequest = {
  basePrice: number;
  lostCardFee?: number | null;
  parkingLotId: string;
  pricePlanId: string;
  priority?: number | null;
  ruleName: string;
  ticketTypeId: string;
  timeFrom?: string | null;
  timeTo?: string | null;
  unit?: string | null;
  vehicleTypeId: string;
};

export type UpdatePriceRuleRequest = Omit<CreatePriceRuleRequest, "parkingLotId" | "pricePlanId">;

export type PricePlanApiResponse = {
  organizationId?: string | null;
  appliesTo: PricePlanAppliesTo;
  code: string;
  createdAt: string | null;
  createdBy: string | null;
  description: string | null;
  effectiveFrom: string | null;
  effectiveTo: string | null;
  isActive: boolean | null;
  lifecycleStatus?: "DRAFT" | "ACTIVE" | "INACTIVE";
  name: string;
  pricePlanId: string;
  updatedAt: string | null;
  updatedBy: string | null;
};

export type PriceRuleApiResponse = {
  basePrice: number | null;
  createdAt: string | null;
  createdBy: string | null;
  isActive: boolean | null;
  lifecycleStatus?: "DRAFT" | "ACTIVE" | "INACTIVE";
  lostCardFee: number | null;
  parkingLotId: string | null;
  pricePlanId: string | null;
  priceRuleId: string;
  priority: number | null;
  ruleName: string;
  ticketTypeId: string | null;
  timeFrom: string | null;
  timeTo: string | null;
  unit: string | null;
  updatedAt: string | null;
  updatedBy: string | null;
  vehicleTypeId: string | null;
};

export type InitializePriceRuleDraftsResponse = {
  alreadyInitialized: boolean;
  createdCount: number;
};

export type VehicleTypeApiResponse = {
  canonicalVehicleTypeId?: string | null;
  code: string;
  description: string | null;
  isActive: boolean | null;
  lifecycleStatus?: "DRAFT" | "ACTIVE" | "INACTIVE";
  name: string;
  vehicleTypeId: string;
};

export type TicketTypeApiResponse = {
  code: string;
  description: string | null;
  durationDays: number | null;
  name: string;
  status: string | null;
  ticketTypeId: string;
};

function buildQuery(filter: Record<string, string | number | boolean | null | undefined>) {
  const params = new URLSearchParams();

  Object.entries(filter).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== "") {
      params.set(key, String(value));
    }
  });

  const query = params.toString();
  return query ? `?${query}` : "";
}

export function getPricePlans(filter: PricePlanFilter = {}) {
  return apiClient<ApiResponse<PricePlanApiResponse[]>>(
    `${apiEndpoints.catalog.pricePlans}${buildQuery(filter)}`,
  );
}

export function getPublicPricePlans(filter: PricePlanFilter = {}) {
  return apiClient<ApiResponse<PricePlanApiResponse[]>>(
    `${apiEndpoints.public.pricing.pricePlans}${buildQuery(filter)}`,
    { skipAuth: true },
  );
}

export function createPricePlan(payload: CreatePricePlanRequest) {
  return apiClient<ApiResponse<PricePlanApiResponse>>(apiEndpoints.catalog.pricePlans, {
    method: "POST",
    body: payload,
  });
}

export function deactivatePricePlan(pricePlanId: string) {
  return apiClient<ApiResponse<null>>(`${apiEndpoints.catalog.pricePlans}/${pricePlanId}`, {
    method: "DELETE",
  });
}

export function updatePricePlan(pricePlanId: string, payload: Omit<CreatePricePlanRequest, "appliesTo">) {
  return apiClient<ApiResponse<PricePlanApiResponse>>(`${apiEndpoints.catalog.pricePlans}/${pricePlanId}`, {
    method: "PUT",
    body: payload,
  });
}

export function activatePricePlan(pricePlanId: string) {
  return apiClient<ApiResponse<PricePlanApiResponse>>(`${apiEndpoints.catalog.pricePlans}/${pricePlanId}/activate`, {
    method: "PATCH",
  });
}

export function getPriceRules(filter: PriceRuleFilter = {}) {
  return apiClient<ApiResponse<PriceRuleApiResponse[]>>(
    `${apiEndpoints.catalog.priceRules}${buildQuery(filter)}`,
  );
}

export function getPublicPriceRules(filter: PriceRuleFilter = {}) {
  return apiClient<ApiResponse<PriceRuleApiResponse[]>>(
    `${apiEndpoints.public.pricing.priceRules}${buildQuery(filter)}`,
    { skipAuth: true },
  );
}

export function createPriceRule(payload: CreatePriceRuleRequest) {
  return apiClient<ApiResponse<PriceRuleApiResponse>>(apiEndpoints.catalog.priceRules, {
    method: "POST",
    body: payload,
  });
}

export function initializePriceRuleDrafts(parkingLotId: string) {
  return apiClient<ApiResponse<InitializePriceRuleDraftsResponse>>(
    `${apiEndpoints.catalog.priceRules}/parking-lots/${parkingLotId}/initialize-drafts`,
    { method: "POST" },
  );
}

export function updatePriceRule(priceRuleId: string, payload: UpdatePriceRuleRequest) {
  return apiClient<ApiResponse<PriceRuleApiResponse>>(`${apiEndpoints.catalog.priceRules}/${priceRuleId}`, {
    method: "PUT",
    body: payload,
  });
}

export function deactivatePriceRule(priceRuleId: string) {
  return apiClient<ApiResponse<null>>(`${apiEndpoints.catalog.priceRules}/${priceRuleId}`, {
    method: "DELETE",
  });
}

export function activatePriceRule(priceRuleId: string) {
  return apiClient<ApiResponse<PriceRuleApiResponse>>(`${apiEndpoints.catalog.priceRules}/${priceRuleId}/activate`, {
    method: "PATCH",
  });
}

export function getPricingVehicleTypes() {
  return apiClient<ApiResponse<VehicleTypeApiResponse[]>>(
    apiEndpoints.catalog.vehicleTypes,
  );
}

export function getPricingTicketTypes() {
  return apiClient<ApiResponse<TicketTypeApiResponse[]>>(
    apiEndpoints.catalog.ticketTypes,
  );
}

export function getPublicPricingVehicleTypes(parkingLotId?: string) {
  return apiClient<ApiResponse<VehicleTypeApiResponse[]>>(
    `${apiEndpoints.public.pricing.vehicleTypes}${buildQuery({ isActive: true, parkingLotId })}`,
    { skipAuth: true },
  );
}

export function getPublicPricingTicketTypes(parkingLotId?: string) {
  return apiClient<ApiResponse<TicketTypeApiResponse[]>>(
    `${apiEndpoints.public.pricing.ticketTypes}${buildQuery({ status: "ACTIVE", parkingLotId })}`,
    { skipAuth: true },
  );
}
