import { apiClient } from "@/core/api/apiClient";
import { apiEndpoints } from "@/core/api/apiEndpoints";

type ApiResponse<T> = {
  data: T;
  message: string;
  success: boolean;
  timestamp: string;
};

export type ParkingLotStatusApi = "SETUP" | "ACTIVE" | "MAINTENANCE" | "CLOSED";
export type AddressInputSchemeApi = "CURRENT" | "LEGACY";
export type GeocodingStatusApi = "NOT_REQUESTED" | "RESOLVED" | "MANUAL_CONFIRMED" | "FAILED" | "NEEDS_REVIEW";
export type ParkingLotManagementStateApi = "MANAGED" | "HANDOVER" | "PARTNER_SUPERVISED" | "OPERATION_SUSPENDED";

export type ParkingLotApiResponse = {
  addressDisplay: string | null;
  addressInputScheme: AddressInputSchemeApi | null;
  currentWardCode: string | null;
  legacyWardCode: string | null;
  geocodingStatus: GeocodingStatusApi;
  geocodedAt: string | null;
  activationRequestedAt?: string | null;
  activationRequestedBy?: string | null;
  latitude: number | null;
  longitude: number | null;
  code: string;
  createdAt?: string | null;
  createdBy?: string | null;
  name: string;
  organizationId: string;
  parkingLotId: string;
  status: ParkingLotStatusApi;
  managementState?: ParkingLotManagementStateApi;
  managementRevision?: number;
  totalCapacity: number | null;
  updatedAt?: string | null;
  updatedBy?: string | null;
};

export type ParkingLotFilter = {
  keyword?: string;
  status?: ParkingLotStatusApi;
};

export type ParkingLotActivationReadiness = {
  catalogAndPricingReady: boolean;
  vehicleTypesReady: boolean;
  ticketTypesReady: boolean;
  activeZoneReady: boolean;
  activeGateReady: boolean;
  activeInLaneReady: boolean;
  activeOutLaneReady: boolean;
  publishedSpaceLayoutsReady: boolean;
  locationReady: boolean;
  ready: boolean;
  missingItems: string[];
};

export function getParkingLotActivationReadiness(parkingLotId: string) {
  return apiClient<ApiResponse<ParkingLotActivationReadiness>>(
    `${apiEndpoints.parking.parkingLots}/${parkingLotId}/activation-readiness`,
  );
}

export type CreateParkingLotRequest = {
  addressDisplay: string;
  addressInputScheme: AddressInputSchemeApi;
  currentWardCode: string | null;
  legacyWardCode: string | null;
  latitude: number | null;
  longitude: number | null;
  name: string;
  totalCapacity: number;
};

export type UpdateParkingLotRequest = CreateParkingLotRequest;

export function geocodeParkingLot(parkingLotId: string) {
  return apiClient<ApiResponse<ParkingLotApiResponse>>(
    `${apiEndpoints.parking.parkingLots}/${parkingLotId}/geocode`,
    { method: "POST" },
  );
}

export function confirmParkingLotLocation(parkingLotId: string, latitude: number, longitude: number) {
  return apiClient<ApiResponse<ParkingLotApiResponse>>(
    `${apiEndpoints.parking.parkingLots}/${parkingLotId}/location-confirmation`,
    { body: { latitude, longitude }, method: "POST" },
  );
}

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

export function getParkingLots(filter: ParkingLotFilter = {}) {
  return apiClient<ApiResponse<ParkingLotApiResponse[]>>(
    `${apiEndpoints.parking.parkingLots}${buildQuery(filter)}`,
    { timeoutMs: 15_000 },
  );
}

export function createParkingLot(payload: CreateParkingLotRequest) {
  return apiClient<ApiResponse<ParkingLotApiResponse>>(apiEndpoints.parking.parkingLots, {
    body: payload,
    method: "POST",
  });
}

export function updateParkingLot(parkingLotId: string, payload: UpdateParkingLotRequest) {
  return apiClient<ApiResponse<ParkingLotApiResponse>>(`${apiEndpoints.parking.parkingLots}/${parkingLotId}`, {
    body: payload,
    method: "PUT",
  });
}

export function activateParkingLot(parkingLotId: string) {
  return apiClient<ApiResponse<ParkingLotApiResponse>>(`${apiEndpoints.parking.parkingLots}/${parkingLotId}/activate`, {
    method: "PATCH",
  });
}

export function markParkingLotMaintenance(parkingLotId: string) {
  return apiClient<ApiResponse<ParkingLotApiResponse>>(`${apiEndpoints.parking.parkingLots}/${parkingLotId}/maintenance`, {
    method: "PATCH",
  });
}

export function closeParkingLot(parkingLotId: string) {
  return apiClient<ApiResponse<ParkingLotApiResponse>>(`${apiEndpoints.parking.parkingLots}/${parkingLotId}/close`, {
    method: "PATCH",
  });
}

export function deleteParkingLot(parkingLotId: string) {
  return apiClient<ApiResponse<void>>(`${apiEndpoints.parking.parkingLots}/${parkingLotId}`, {
    method: "DELETE",
  });
}

export type ParkingLotResponsibility = {
  organizationName: string | null;
  managers: Array<{ accountId: string; displayName: string }>;
};
export function getParkingLotResponsibility(parkingLotId: string) {
  return apiClient<ApiResponse<ParkingLotResponsibility>>(
    `${apiEndpoints.parking.parkingLots}/${parkingLotId}/responsibility`,
  );
}
