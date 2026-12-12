const LEGACY_GUEST_RESERVATIONS_KEY = "parking.guest-reservations";
const CURRENT_GUEST_RESERVATION_KEY = "parking.guest-reservation-current";

type SavedGuestReservation = { id: string; token: string };
type ReservationAccess = { reservationId: string; accessToken: string };

function storageKey(accountId: string | null) {
  return accountId
    ? `${LEGACY_GUEST_RESERVATIONS_KEY}:account:${encodeURIComponent(accountId)}`
    : CURRENT_GUEST_RESERVATION_KEY;
}

export function readSavedGuestReservations(storage: Pick<Storage, "getItem">, accountId: string | null): SavedGuestReservation[] {
  try {
    const value: unknown = JSON.parse(storage.getItem(storageKey(accountId)) ?? "[]");
    return Array.isArray(value) ? value.filter((item): item is SavedGuestReservation =>
      typeof item?.id === "string" && typeof item?.token === "string") : [];
  } catch {
    return [];
  }
}

export function rememberSavedGuestReservation(storage: Pick<Storage, "getItem" | "setItem">,
    reservation: ReservationAccess, accountId: string | null) {
  const values = readSavedGuestReservations(storage, accountId)
    .filter((item) => item.id !== reservation.reservationId);
  storage.setItem(storageKey(accountId), JSON.stringify([
    { id: reservation.reservationId, token: reservation.accessToken }, ...values,
  ].slice(0, accountId ? 20 : 1)));
}

export function clearCurrentGuestReservation(storage: Pick<Storage, "removeItem">) {
  storage.removeItem(CURRENT_GUEST_RESERVATION_KEY);
}

export function clearLegacyGuestReservations(storage: Pick<Storage, "removeItem">) {
  storage.removeItem(LEGACY_GUEST_RESERVATIONS_KEY);
}

export function savedGuestReservationAccessToken(storage: Pick<Storage, "getItem">,
    id: string, accountId: string | null) {
  const token = readSavedGuestReservations(storage, accountId).find((item) => item.id === id)?.token;
  if (!token) throw new Error("Trình duyệt này không còn mã truy cập đặt chỗ. Khi đến bãi, hãy cung cấp biển số để nhân viên tra cứu.");
  return token;
}
