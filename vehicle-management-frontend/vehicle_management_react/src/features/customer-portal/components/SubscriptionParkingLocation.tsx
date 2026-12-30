import type { CustomerPortalSubscription } from "../api/customerPortalApi";

export function SubscriptionParkingLocation({ location, className }: {
  location?: CustomerPortalSubscription["parkingLocation"];
  className?: string;
}) {
  if (!location?.parkingSpaceCode) return null;
  const path = [location.parkingLevelName, location.zoneName, `Ô ${location.parkingSpaceCode}`]
    .filter(Boolean).join(" → ");
  return (
    <span className={["tw-block tw-break-words tw-leading-5", className].filter(Boolean).join(" ")} title={path}>
      <span>Chỗ đã đặt: </span><strong className="tw-font-semibold">{path}</strong>
    </span>
  );
}
