import { apiClient } from "@/core/api/apiClient";
import { apiEndpoints } from "@/core/api/apiEndpoints";

type ApiResponse<T> = {
  data: T;
  message: string;
  success: boolean;
  timestamp: string;
};

export type ParkingMapFeatureStatus = {
  customerParkingMapEnabled: boolean;
  publicNearbySearchEnabled: boolean;
  geocodingProviderEnabled: boolean;
};

export function getParkingMapFeatures() {
  return apiClient<ApiResponse<ParkingMapFeatureStatus>>(apiEndpoints.public.parkingMapFeatures, {
    skipAuth: true,
  });
}
export type NearbyParkingLot = {
  parkingLotId: string;
  name: string;
  addressDisplay: string | null;
  latitude: number;
  longitude: number;
  status: "SETUP" | "ACTIVE" | "MAINTENANCE" | "CLOSED";
  distanceMeters: number;
  distanceKm: number;
};

export type PublicParkingLotOption = Pick<NearbyParkingLot, "parkingLotId" | "name" | "addressDisplay" | "status">;

export function getPublicParkingLots(options: { signal?: AbortSignal; timeoutMs?: number } = {}) {
  return apiClient<ApiResponse<PublicParkingLotOption[]>>(apiEndpoints.public.parkingLots, {
    timeoutMs: 15_000, ...options, skipAuth: true,
  });
}

export type PublicParkingLotVehicleAvailability = {
  acceptingNew?: boolean;
  serviceStatus?: "AVAILABLE" | "FULL" | "STOPPED" | "REVIEW_REQUIRED" | "UNAVAILABLE";
  vehicleTypeId: string;
  code: string;
  name: string;
  totalCapacity: number;
  visitorAvailable: number;
  subscriptionAvailable: number;
};

export type PublicParkingLotDirectoryItem = {
  parkingLotId: string;
  code: string;
  name: string;
  addressDisplay: string | null;
  latitude: number | null;
  longitude: number | null;
  status: "SETUP" | "ACTIVE" | "MAINTENANCE";
  totalCapacity: number;
  visitorAvailable: number;
  hasAvailability: boolean;
  minimumPrice: number | null;
  maximumPrice: number | null;
  completedSessionCount: number;
  averageRating: number | null;
  reviewCount: number;
  snapshotAt: string;
  vehicleTypes: PublicParkingLotVehicleAvailability[];
};

export function getPublicParkingLotDirectory(options: { signal?: AbortSignal; timeoutMs?: number } = {}) {
  return apiClient<ApiResponse<PublicParkingLotDirectoryItem[]>>(
    apiEndpoints.public.parkingLotDirectory,
    { timeoutMs: 15_000, ...options, skipAuth: true },
  );
}

export type PublicParkingLocation = {
  displayName: string;
  latitude: number;
  longitude: number;
};

export function getNearbyParkingLots(latitude: number, longitude: number, radiusKm: number, limit = 20) {
  const query = new URLSearchParams({
    latitude: String(latitude),
    longitude: String(longitude),
    radiusKm: String(radiusKm),
    limit: String(limit),
  });

  return apiClient<ApiResponse<NearbyParkingLot[]>>(
    `${apiEndpoints.public.nearbyParkingLots}?${query}`,
  );
}

export function searchPublicParkingLocations(query: string) {
  return apiClient<ApiResponse<PublicParkingLocation[]>>(
    `${apiEndpoints.public.parkingLocationSearch}?${new URLSearchParams({ query })}`,
  );
}

export function reversePublicParkingLocation(latitude: number, longitude: number) {
  return apiClient<ApiResponse<PublicParkingLocation[]>>(
    `${apiEndpoints.public.parkingLocationReverse}?${new URLSearchParams({
      latitude: String(latitude),
      longitude: String(longitude),
    })}`,
  );
}

export type GeolocationOutcome =
  | "GRANTED"
  | "DENIED"
  | "TIMEOUT"
  | "UNAVAILABLE"
  | "UNSUPPORTED"
  | "INSECURE_CONTEXT"
  | "LOW_ACCURACY";

export function recordGeolocationOutcome(outcome: GeolocationOutcome) {
  return apiClient<ApiResponse<void>>(apiEndpoints.public.geolocationTelemetry, {
    body: { outcome },
    method: "POST",
    keepalive: true,
  });
}
