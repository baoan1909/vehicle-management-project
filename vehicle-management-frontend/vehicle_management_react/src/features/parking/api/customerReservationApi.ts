import { apiClient, type ApiReadOptions } from "@/core/api/apiClient";
import { createVnpayInvoicePayment, VNPAY_MINIMUM_AMOUNT, type SepayPaymentResponse, type VnpayPaymentResponse } from "@/features/billing/api/invoicePaymentsApi";
import { storeVnpayReturnTarget } from "@/features/billing/utils/vnpayReturnTarget";
import type { LayoutElementApi, LayoutSpaceItemApi } from "@/features/parking/api/parkingLayoutApi";
import {
  clearCurrentGuestReservation,
  clearLegacyGuestReservations,
  readSavedGuestReservations,
  rememberSavedGuestReservation,
  savedGuestReservationAccessToken,
} from "./guestReservationStorage";

type ApiResponse<T> = { data: T; message: string; success: boolean };

export type ReservationOption = {
  zoneId: string;
  zoneName: string;
  trackingMode: "SPACE" | "CAPACITY";
  available: number;
  spaces: { parkingSpaceId: string; code: string }[];
  prepaidAmount: number;
};

export type PublicReservationLayout = {
  items: LayoutSpaceItemApi[];
  elements: LayoutElementApi[];
};

export type CustomerReservation = {
  reservationId: string;
  parkingLotId: string;
  zoneId: string;
  parkingSpaceId: string | null;
  vehicleTypeId: string;
  licensePlate: string;
  status: "PENDING_PAYMENT" | "HELD" | "CHECKED_IN" | "CANCELLED" | "EXPIRED" | "PAYMENT_REVIEW";
  invoiceId: string;
  prepaidAmount: number;
  paymentHoldExpiresAt: string;
  paidAt: string | null;
  checkInDeadline: string | null;
  qrPayload: string | null;
  qrCodeDataUrl: string | null;
  accessToken: string;
  parkingLevelName: string | null;
  zoneName: string | null;
  parkingSpaceCode: string | null;
  parkingLotName: string | null;
};

export type ReservationPaymentMethod = "VNPAY" | "SEPAY";

export type ReservationPaymentStart = {
  paymentMethod: ReservationPaymentMethod;
  paymentUrl: string;
  transactionRef: string;
  bankCode: string | null;
  accountNumber: string | null;
  accountHolder: string | null;
  expiresAt: string;
};

export type ParkingPlateLookup = {
  sessions: {
    parkingLotId: string;
    latitude: number | null;
    longitude: number | null;
    licensePlate: string;
    vehicleTypeName: string | null;
    checkInTime: string;
    parkingLotName: string | null;
    parkingLevelName: string | null;
    zoneName: string | null;
    parkingSpaceCode: string | null;
  }[];
  reservations: {
    parkingLotId: string;
    latitude: number | null;
    longitude: number | null;
    licensePlate: string;
    prepaidAmount: number;
    paidAt: string;
    checkInDeadline: string;
    parkingLotName: string | null;
    parkingLevelName: string | null;
    zoneName: string | null;
    parkingSpaceCode: string | null;
  }[];
};

const publicReservationPath = "/public/parking/reservations";
const reservationStorage = (accountId: string | null) => accountId ? localStorage : sessionStorage;

export function discardGuestReservationAccess() {
  clearCurrentGuestReservation(sessionStorage);
}

export function discardLegacyGuestReservationHistory() {
  clearLegacyGuestReservations(localStorage);
}

export function lookupParkingByPlate(licensePlate: string, parkingLotId: string) {
  const query = new URLSearchParams({ licensePlate, parkingLotId });
  return apiClient<ApiResponse<ParkingPlateLookup>>(`${publicReservationPath}/lookup?${query}`, {
    skipAuth: true,
  });
}

export function getReservationOptions(parkingLotId: string, vehicleTypeId: string, options: ApiReadOptions = {}) {
  const query = new URLSearchParams({ parkingLotId, vehicleTypeId });
  return apiClient<ApiResponse<ReservationOption[]>>(`${publicReservationPath}/options?${query}`, { timeoutMs: 15_000, ...options, skipAuth: true });
}

export function getPublicReservationLayout(parkingLotId: string, zoneId: string, options: ApiReadOptions = {}) {
  const query = new URLSearchParams({ parkingLotId });
  return apiClient<ApiResponse<PublicReservationLayout>>(
    `${publicReservationPath}/options/${zoneId}/layout?${query}`, { timeoutMs: 15_000, ...options, skipAuth: true },
  );
}

export function createCustomerReservation(input: {
  parkingLotId: string;
  zoneId: string;
  parkingSpaceId: string | null;
  vehicleTypeId: string;
  licensePlate: string;
  policyAccepted: boolean;
}, accountId: string | null) {
  return apiClient<ApiResponse<{
    reservation: CustomerReservation;
    paymentUrl: string;
    paymentMethod: ReservationPaymentMethod;
    transactionRef: string;
    bankCode: string | null;
    accountNumber: string | null;
    accountHolder: string | null;
    paymentExpiresAt: string;
  }>>(publicReservationPath, {
    method: "POST",
    body: input,
    skipAuth: true,
  }).then((response) => {
    rememberSavedGuestReservation(reservationStorage(accountId), response.data.reservation, accountId);
    return response;
  });
}

export function prepareReservationReturn(paymentMethod: ReservationPaymentMethod, reservationId: string, returnToNearby = false) {
  const target = returnToNearby
    ? `/parking-lots/nearby?reservationId=${encodeURIComponent(reservationId)}`
    : `/reservations/${reservationId}`;
  if (paymentMethod === "VNPAY") storeVnpayReturnTarget(target);
}

export function getCustomerReservation(id: string, accountId: string | null, options: ApiReadOptions = {}) {
  return apiClient<ApiResponse<CustomerReservation>>(`${publicReservationPath}/${id}`, {
    timeoutMs: 15_000, ...options,
    headers: { "X-Reservation-Access": savedGuestReservationAccessToken(reservationStorage(accountId), id, accountId) },
    skipAuth: true,
  });
}

export function getOwnedReservation(id: string, options: ApiReadOptions = {}) {
  return apiClient<ApiResponse<CustomerReservation>>(`/parking/reservations/${id}`, { timeoutMs: 15_000, ...options });
}

export function getMyReservations(options: ApiReadOptions = {}) {
  return apiClient<ApiResponse<CustomerReservation[]>>("/parking/reservations/mine", { timeoutMs: 15_000, ...options });
}

export async function getSavedReservations(accountId: string | null, options: ApiReadOptions = {}) {
  if (!accountId) return { reservations: [], error: null };
  const values = await Promise.allSettled(readSavedGuestReservations(localStorage, accountId)
    .map((item) => getCustomerReservation(item.id, accountId, options)));
  return {
    reservations: values.flatMap((value) => value.status === "fulfilled" ? [value.value.data] : []),
    error: values.find((value) => value.status === "rejected")?.reason ?? null,
  };
}

export function cancelCustomerReservation(id: string, accountId: string | null) {
  return apiClient<ApiResponse<CustomerReservation>>(`${publicReservationPath}/${id}/cancel`, {
    method: "POST",
    headers: { "X-Reservation-Access": savedGuestReservationAccessToken(reservationStorage(accountId), id, accountId) },
    skipAuth: true,
  });
}

export function cancelOwnedReservation(id: string) {
  return apiClient<ApiResponse<CustomerReservation>>(`/parking/reservations/${id}/cancel`, { method: "POST" });
}

export async function startReservationPayment(reservation: CustomerReservation, accountId: string | null,
    owned = false, returnToNearby = false) {
  if (owned) {
    if (reservation.prepaidAmount < VNPAY_MINIMUM_AMOUNT) {
      throw new Error("Vui lòng mở đặt chỗ này bằng mã truy cập khách để tiếp tục thanh toán SePay.");
    }
    const target = `/customer/reservations/${reservation.reservationId}`;
    const payment = (await createVnpayInvoicePayment(reservation.invoiceId, target)).data;
    return {
      paymentMethod: "VNPAY",
      paymentUrl: payment.paymentUrl,
      transactionRef: payment.transactionRef,
      bankCode: null,
      accountNumber: null,
      accountHolder: null,
      expiresAt: payment.expiresAt,
    } satisfies ReservationPaymentStart;
  }
  rememberSavedGuestReservation(reservationStorage(accountId), reservation, accountId);
  const target = returnToNearby
    ? `/parking-lots/nearby?reservationId=${encodeURIComponent(reservation.reservationId)}`
    : `/reservations/${reservation.reservationId}`;
  const path = `${publicReservationPath}/${reservation.reservationId}/payments`;
  const headers = { "X-Reservation-Access": reservation.accessToken };
  if (reservation.prepaidAmount < VNPAY_MINIMUM_AMOUNT) {
    const response = await apiClient<ApiResponse<SepayPaymentResponse>>(`${path}/sepay`, {
      method: "POST", headers, skipAuth: true,
    });
    return {
      paymentMethod: "SEPAY",
      paymentUrl: response.data.qrCodeUrl,
      transactionRef: response.data.transactionRef,
      bankCode: response.data.bankCode,
      accountNumber: response.data.accountNumber,
      accountHolder: response.data.accountHolder,
      expiresAt: response.data.expiresAt,
    } satisfies ReservationPaymentStart;
  }
  const response = await apiClient<ApiResponse<VnpayPaymentResponse>>(`${path}/vnpay`, {
    method: "POST", body: { locale: "vn" }, headers, skipAuth: true,
  });
  storeVnpayReturnTarget(target);
  return {
    paymentMethod: "VNPAY",
    paymentUrl: response.data.paymentUrl,
    transactionRef: response.data.transactionRef,
    bankCode: null,
    accountNumber: null,
    accountHolder: null,
    expiresAt: response.data.expiresAt,
  } satisfies ReservationPaymentStart;
}
