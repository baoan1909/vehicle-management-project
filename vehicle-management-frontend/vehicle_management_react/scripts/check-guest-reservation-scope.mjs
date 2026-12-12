import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { runInNewContext } from "node:vm";
import ts from "typescript";

const source = readFileSync(new URL("../src/features/parking/api/guestReservationStorage.ts", import.meta.url), "utf8");
const compiled = ts.transpileModule(source, {
  compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 },
}).outputText;
const module = { exports: {} };
runInNewContext(compiled, { module, exports: module.exports });
const {
  clearCurrentGuestReservation,
  clearLegacyGuestReservations,
  readSavedGuestReservations,
  rememberSavedGuestReservation,
  savedGuestReservationAccessToken,
} = module.exports;

function makeStorage() {
  const values = new Map();
  return {
    getItem: (key) => values.get(key) ?? null,
    setItem: (key, value) => values.set(key, value),
    removeItem: (key) => values.delete(key),
  };
}
const accounts = makeStorage();
const guestSession = makeStorage();

rememberSavedGuestReservation(accounts, { reservationId: "alice-reservation", accessToken: "alice-token" }, "alice");
rememberSavedGuestReservation(accounts, { reservationId: "bob-reservation", accessToken: "bob-token" }, "bob");
rememberSavedGuestReservation(guestSession, { reservationId: "old-guest", accessToken: "old-token" }, null);
rememberSavedGuestReservation(guestSession, { reservationId: "current-guest", accessToken: "current-token" }, null);

assert.deepEqual(Array.from(readSavedGuestReservations(accounts, "alice"), (item) => item.id), ["alice-reservation"]);
assert.deepEqual(Array.from(readSavedGuestReservations(accounts, "bob"), (item) => item.id), ["bob-reservation"]);
assert.deepEqual(Array.from(readSavedGuestReservations(guestSession, null), (item) => item.id), ["current-guest"]);
assert.equal(savedGuestReservationAccessToken(accounts, "alice-reservation", "alice"), "alice-token");
assert.throws(() => savedGuestReservationAccessToken(accounts, "bob-reservation", "alice"));
assert.throws(() => savedGuestReservationAccessToken(accounts, "current-guest", "alice"));
assert.throws(() => savedGuestReservationAccessToken(guestSession, "old-guest", null));

clearCurrentGuestReservation(guestSession);
assert.deepEqual(Array.from(readSavedGuestReservations(guestSession, null)), []);
accounts.setItem("parking.guest-reservations", JSON.stringify([{ id: "legacy-guest", token: "legacy-token" }]));
assert.deepEqual(Array.from(readSavedGuestReservations(accounts, "alice"), (item) => item.id), ["alice-reservation"]);
clearLegacyGuestReservations(accounts);
assert.equal(accounts.getItem("parking.guest-reservations"), null);

console.log("Account reservations stay scoped; guest access is limited to the current booking flow.");
