import type { LayoutElementApi, LayoutSpaceItemApi } from "@/features/parking/api/parkingLayoutApi";

type DefaultLayout = {
  items: LayoutSpaceItemApi[];
  elements: LayoutElementApi[];
};

function element(
  elementType: LayoutElementApi["elementType"],
  geometry: Record<string, unknown>,
  displayOrder: number,
  label: string | null = null,
  style: Record<string, unknown> | null = null,
): LayoutElementApi {
  return { layoutElementId: null, elementType, geometry, style, label, displayOrder };
}

function row(
  layoutVersionId: string | null,
  startCode: number,
  count: number,
  startX: number,
  y: number,
): LayoutSpaceItemApi[] {
  return Array.from({ length: count }, (_, index) => ({
    layoutItemId: null,
    layoutVersionId,
    parkingSpaceId: null,
    spaceCode: `A-${String(startCode + index).padStart(2, "0")}`,
    vehicleTypeId: null,
    x: startX + index * 62,
    y,
    width: 50,
    height: 100,
    rotation: 0,
  }));
}

export type VehicleLayoutQuantity = { vehicleTypeId: string; count: number };

export function createDefaultParkingLayout(
  layoutVersionId: string | null,
  options: { spaceCount?: number; vehicleTypeId?: string | null; quantities?: VehicleLayoutQuantity[] } = {},
): DefaultLayout {
  const quantities = options.quantities;
  if (quantities?.some(({ count }) => !Number.isSafeInteger(count) || count < 0))
    throw new Error("Số lượng ô phải là số nguyên không âm.");
  const spaceCount = quantities ? quantities.reduce((sum, item) => sum + item.count, 0)
    : Math.max(1, Math.round(options.spaceCount ?? 28));
  if (!Number.isSafeInteger(spaceCount) || spaceCount < 1) throw new Error("Cần ít nhất một ô để tạo sơ đồ.");
  const columns = Math.max(4, Math.ceil(spaceCount / 2));
  const topCount = Math.min(spaceCount, columns);
  const bottomCount = spaceCount - topCount;
  const leftBottom = Math.ceil(bottomCount / 2);
  const right = 170 + columns * 62;
  const center = (right + 28) / 2;
  const items = [
    ...row(layoutVersionId, 1, topCount, 50, 70),
    ...row(layoutVersionId, topCount + 1, leftBottom, 50, 390),
    ...row(layoutVersionId, topCount + leftBottom + 1, bottomCount - leftBottom, 50 + leftBottom * 62 + 96, 390),
  ];
  let offset = 0;
  for (const group of quantities ?? [{ vehicleTypeId: options.vehicleTypeId ?? "", count: spaceCount }]) {
    for (let index = 0; index < group.count; index += 1) items[offset++].vehicleTypeId = group.vehicleTypeId || null;
  }
  const columnsX = Array.from({ length: Math.ceil((right - 60) / 220) + 1 }, (_, index) => Math.min(right - 12, 40 + index * 220));
  const elements: LayoutElementApi[] = [
    element("BACKGROUND", { x: 20, y: 30, width: right, height: 620 }, 0, "Mặt bằng bãi", { fill: "#f8fafc", stroke: "#dbe4ef" }),
    element("DRIVE_LANE", { x: 40, y: 190, width: right - 40, height: 180, rotation: 0 }, 1, "Làn lưu thông", {
      fill: "#e5e9ed", stroke: "#cbd5e1", variant: "ROAD",
    }),
    element("DRIVE_LANE", { x: right / 4, y: 247, width: 60, height: 28, rotation: 0 }, 2, "Hướng đi", { fill: "#ffffff", variant: "ARROW" }),
    element("DRIVE_LANE", { x: right * 3 / 4 - 60, y: 247, width: 60, height: 28, rotation: 180 }, 3, "Hướng đi", { fill: "#ffffff", variant: "ARROW" }),
    element("DRIVE_LANE", { x: center - 30, y: 302, width: 60, height: 28, rotation: 90 }, 4, "Hướng đi", { fill: "#ffffff", variant: "ARROW" }),
    element("DRIVE_LANE", { x: center - 32, y: 340, width: 64, height: 24, rotation: 0 }, 5, "Vạch qua đường", { fill: "#ffffff", variant: "CROSSWALK" }),
    element("WALL", { x: 28, y: 40, width: right - 16, height: 12 }, 10),
    element("WALL", { x: 28, y: 40, width: 12, height: 470 }, 11),
    element("WALL", { x: right, y: 40, width: 12, height: 470 }, 12),
    element("WALL", { x: 28, y: 510, width: center - 170, height: 12 }, 13),
    element("WALL", { x: center + 142, y: 510, width: right - center - 130, height: 12 }, 14),
    element("WALL", { x: center - 142, y: 510, width: 12, height: 70 }, 15),
    element("WALL", { x: center + 130, y: 510, width: 12, height: 70 }, 16),
    ...columnsX.map((x, index) => element("COLUMN", { x, y: 170, width: 20, height: 20 }, 30 + index)),
    ...columnsX.map((x, index) => element("COLUMN", { x, y: 370, width: 20, height: 20 }, 30 + columnsX.length + index)),
    element("ENTRY", { x: center - 110, y: 520, width: 95, height: 75, rotation: 0 }, 100, "LỐI VÀO"),
    element("EXIT", { x: center + 20, y: 520, width: 95, height: 75, rotation: 0 }, 101, "LỐI RA"),
  ];
  return { items, elements };
}

/** Retain physical identities and custom labels while keeping generated codes unique. */
export function reuseExistingParkingSpaces(template: LayoutSpaceItemApi[], previous: LayoutSpaceItemApi[]): LayoutSpaceItemApi[] {
  const reusable = new Map<string, LayoutSpaceItemApi[]>();
  for (const item of previous) {
    if (item.vehicleTypeId) reusable.set(item.vehicleTypeId, [...(reusable.get(item.vehicleTypeId) ?? []), item]);
  }
  const paired = template.map((item) => {
    const old = reusable.get(item.vehicleTypeId ?? "")?.shift();
    return old ? { ...item, layoutItemId: old.layoutItemId, parkingSpaceId: old.parkingSpaceId, spaceCode: old.spaceCode } : item;
  });
  const key = (code: string) => code.trim().toUpperCase();
  const occupied = new Set(paired.filter((item) => item.parkingSpaceId).map((item) => key(item.spaceCode)));
  let serial = paired.length + 1;
  return paired.map((item) => {
    if (item.parkingSpaceId) return item;
    let code = item.spaceCode;
    if (!key(code) || occupied.has(key(code))) {
      do { code = `A-${String(serial++).padStart(2, "0")}`; } while (occupied.has(key(code)));
    }
    occupied.add(key(code));
    return code === item.spaceCode ? item : { ...item, spaceCode: code };
  });
}
