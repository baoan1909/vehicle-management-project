import { test, expect } from "@playwright/test";
import { createDefaultParkingLayout, reuseExistingParkingSpaces } from "../src/features/parking/utils/defaultParkingLayout";

test("creates exactly 14 car and 14 motorcycle spaces with explicit types", () => {
  const layout = createDefaultParkingLayout("draft", { quantities: [
    { vehicleTypeId: "car", count: 14 }, { vehicleTypeId: "bike", count: 14 },
  ] });
  expect(layout.items.filter((item) => item.vehicleTypeId === "car")).toHaveLength(14);
  expect(layout.items.filter((item) => item.vehicleTypeId === "bike")).toHaveLength(14);
  expect(new Set(layout.items.map((item) => item.spaceCode)).size).toBe(28);
});

for (const count of [1, 5, 27, 28, 50, 100, 201]) {
  test(`generates ${count} spaces without resizing slots, columns or road width`, () => {
    const layout = createDefaultParkingLayout(null, { quantities: [{ vehicleTypeId: "car", count }] });
    expect(layout.items).toHaveLength(count);
    for (const item of layout.items) expect([item.width, item.height]).toEqual([50, 100]);
    for (const column of layout.elements.filter((item) => item.elementType === "COLUMN"))
      expect([column.geometry.width, column.geometry.height]).toEqual([20, 20]);
    const road = layout.elements.find((item) => item.style?.variant === "ROAD")!;
    expect(road.geometry.height).toBe(180);
    const rightWall = Math.max(...layout.elements.filter((item) => item.elementType === "WALL").map((item) => Number(item.geometry.x)));
    expect(Math.max(...layout.items.map((item) => item.x + item.width))).toBeLessThan(rightWall);
    const overlaps: string[] = [];
    for (let i = 0; i < layout.items.length; i += 1) {
      for (let j = i + 1; j < layout.items.length; j += 1) {
        const a = layout.items[i], b = layout.items[j];
        if (!(a.x + a.width <= b.x || b.x + b.width <= a.x || a.y + a.height <= b.y || b.y + b.height <= a.y))
          overlaps.push(`${a.spaceCode}/${b.spaceCode}`);
      }
    }
    expect(overlaps).toEqual([]);
  });
}

test("uses the smaller quantities entered and excludes unselected types", () => {
  const layout = createDefaultParkingLayout(null, { quantities: [
    { vehicleTypeId: "car", count: 30 }, { vehicleTypeId: "bike", count: 20 }, { vehicleTypeId: "truck", count: 0 },
  ] });
  expect(layout.items).toHaveLength(50);
  expect(layout.items.some((item) => item.vehicleTypeId === "truck" || !item.vehicleTypeId)).toBe(false);
});

test("rejects invalid draft counts instead of silently changing them", () => {
  for (const count of [-1, 1.5, Number.NaN, Number.POSITIVE_INFINITY])
    expect(() => createDefaultParkingLayout(null, { quantities: [{ vehicleTypeId: "car", count }] })).toThrow();
});

test("regenerating mixed types retains physical IDs and keeps custom codes unique", () => {
  const previous = createDefaultParkingLayout("old", { quantities: [
    { vehicleTypeId: "car", count: 14 }, { vehicleTypeId: "bike", count: 14 },
  ] }).items.map((item, index) => ({ ...item, parkingSpaceId: `physical-${index}`, layoutItemId: `item-${index}` }));
  previous[0].spaceCode = "A-85";
  previous[1].spaceCode = "A-86";
  const generated = createDefaultParkingLayout("new", { quantities: [
    { vehicleTypeId: "car", count: 50 }, { vehicleTypeId: "bike", count: 20 },
  ] });
  const items = reuseExistingParkingSpaces(generated.items, previous);
  expect(items).toHaveLength(70);
  expect(new Set(items.map((item) => item.spaceCode.toUpperCase())).size).toBe(70);
  for (const old of previous) {
    const retained = items.find((item) => item.parkingSpaceId === old.parkingSpaceId)!;
    expect(retained.spaceCode).toBe(old.spaceCode);
    expect(retained.vehicleTypeId).toBe(old.vehicleTypeId);
    expect([retained.width, retained.height]).toEqual([50, 100]);
  }
});
