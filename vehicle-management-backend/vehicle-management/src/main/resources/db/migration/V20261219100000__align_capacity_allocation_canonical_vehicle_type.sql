-- Customer vehicles reference the canonical catalog, while capacity allocations
-- and zone offerings reference the Partner catalog. Comparing those IDs directly
-- rejects valid subscription approvals. Keep the operational Partner type on the
-- allocation and validate its canonical identity and ownership instead.
-- No business rows, foreign keys, capacity constraints or indexes are changed.
CREATE OR REPLACE FUNCTION parking.check_capacity_allocation_topology() RETURNS trigger
    LANGUAGE plpgsql
    AS $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM access_control.subscriptions s
        JOIN people.customer_vehicles cv ON cv.customer_vehicle_id = s.customer_vehicle_id
        JOIN parking.zones z ON z.zone_id = NEW.zone_id
        JOIN parking.parking_lots lot ON lot.parking_lot_id = z.parking_lot_id
        JOIN parking.zone_vehicle_types zvt
          ON zvt.zone_id = z.zone_id AND zvt.vehicle_type_id = NEW.vehicle_type_id
        JOIN catalog.vehicle_types operational_type
          ON operational_type.vehicle_type_id = NEW.vehicle_type_id
        WHERE s.subscription_id = NEW.subscription_id
          AND s.parking_lot_id = z.parking_lot_id
          AND operational_type.organization_id = lot.organization_id
          AND operational_type.canonical_vehicle_type_id = cv.vehicle_type_id
          AND z.tracking_mode = 'CAPACITY'
    ) THEN
        RAISE EXCEPTION 'Capacity allocation subscription, zone and vehicle type are incompatible';
    END IF;
    RETURN NEW;
END;
$$;
