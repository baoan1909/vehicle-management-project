-- Short-lived registration holds share the exclusion constraint with ticket allocations.
-- Existing allocations and foreign keys are preserved; no business data is rewritten.
ALTER TABLE parking.parking_space_allocations
    ALTER COLUMN subscription_id DROP NOT NULL,
    ADD COLUMN registration_request_id uuid,
    ADD COLUMN registration_customer_vehicle_id uuid,
    ADD COLUMN registration_ticket_type_id uuid,
    ADD CONSTRAINT fk_space_allocation_registration_vehicle FOREIGN KEY (registration_customer_vehicle_id)
        REFERENCES people.customer_vehicles(customer_vehicle_id) ON DELETE RESTRICT,
    ADD CONSTRAINT fk_space_allocation_registration_ticket FOREIGN KEY (registration_ticket_type_id)
        REFERENCES catalog.ticket_types(ticket_type_id) ON DELETE RESTRICT,
    ADD CONSTRAINT uq_space_allocation_registration_request UNIQUE (registration_request_id),
    ADD CONSTRAINT ck_space_allocation_source CHECK (
        (subscription_id IS NOT NULL AND registration_request_id IS NULL
            AND registration_customer_vehicle_id IS NULL AND registration_ticket_type_id IS NULL)
        OR (subscription_id IS NULL AND registration_request_id IS NOT NULL
            AND registration_customer_vehicle_id IS NOT NULL AND registration_ticket_type_id IS NOT NULL
            AND allocation_status IN ('HELD', 'CANCELLED', 'RELEASED'))
    );

CREATE OR REPLACE FUNCTION parking.check_space_allocation_topology() RETURNS trigger
    LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.subscription_id IS NULL THEN
        IF NOT EXISTS (
            SELECT 1 FROM parking.parking_spaces ps
            JOIN parking.zones z ON z.zone_id = ps.zone_id
            JOIN parking.parking_lots lot ON lot.parking_lot_id = z.parking_lot_id
            JOIN people.customer_vehicles cv ON cv.customer_vehicle_id = NEW.registration_customer_vehicle_id
            JOIN catalog.ticket_types tt ON tt.ticket_type_id = NEW.registration_ticket_type_id
                AND tt.organization_id = lot.organization_id
            JOIN parking.zone_vehicle_types zvt ON zvt.zone_id = z.zone_id
            JOIN catalog.vehicle_types vt ON vt.vehicle_type_id = zvt.vehicle_type_id
                AND vt.organization_id = lot.organization_id
                AND vt.canonical_vehicle_type_id = cv.vehicle_type_id
            WHERE ps.parking_space_id = NEW.parking_space_id AND z.tracking_mode = 'SPACE'
                AND (ps.vehicle_type_id IS NULL OR ps.vehicle_type_id = vt.vehicle_type_id)
        ) THEN
            RAISE EXCEPTION 'Registration hold space, vehicle and ticket are incompatible';
        END IF;
    ELSIF NOT EXISTS (
        SELECT 1 FROM parking.parking_spaces ps
        JOIN parking.zones z ON z.zone_id = ps.zone_id
        JOIN access_control.subscriptions s ON s.subscription_id = NEW.subscription_id
        WHERE ps.parking_space_id = NEW.parking_space_id
            AND s.parking_lot_id IS NOT NULL AND s.parking_lot_id = z.parking_lot_id
    ) THEN
        RAISE EXCEPTION 'Allocation space and subscription must belong to the same parking lot';
    END IF;
    RETURN NEW;
END;
$$;
