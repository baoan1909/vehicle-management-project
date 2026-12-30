-- Per-type limits cannot be represented by zones.capacity. Preserve membership and history.
ALTER TABLE parking.zone_vehicle_types
    ADD COLUMN configured_capacity integer,
    ADD COLUMN unavailable_capacity integer NOT NULL DEFAULT 0,
    ADD COLUMN accepting_new boolean NOT NULL DEFAULT true,
    ADD COLUMN stopped_at timestamp with time zone;

INSERT INTO parking.zone_vehicle_types(zone_id, vehicle_type_id)
SELECT zone_id, vehicle_type_id FROM parking.zones WHERE vehicle_type_id IS NOT NULL
ON CONFLICT (zone_id, vehicle_type_id) DO NOTHING;

WITH single_type AS (
    SELECT zone_id FROM parking.zone_vehicle_types GROUP BY zone_id HAVING count(*) = 1
)
UPDATE parking.zone_vehicle_types type
   SET configured_capacity = zone.capacity, unavailable_capacity = zone.unavailable_capacity
  FROM parking.zones zone, single_type
 WHERE zone.zone_id = type.zone_id AND single_type.zone_id = zone.zone_id
   AND zone.tracking_mode = 'CAPACITY';

WITH published_counts AS (
    SELECT version.zone_id, item.vehicle_type_id, count(DISTINCT item.parking_space_id)::integer AS quantity
      FROM parking.parking_layout_versions version
      JOIN parking.zones zone ON zone.zone_id = version.zone_id AND zone.layout_version = version.version
      JOIN parking.parking_space_layout_items item ON item.layout_version_id = version.layout_version_id
      JOIN parking.parking_spaces space ON space.parking_space_id = item.parking_space_id
     WHERE zone.tracking_mode = 'SPACE' AND version.status = 'PUBLISHED' AND item.vehicle_type_id IS NOT NULL
       AND space.vehicle_type_id = item.vehicle_type_id AND space.lifecycle_status = 'ACTIVE'
     GROUP BY version.zone_id, item.vehicle_type_id
)
UPDATE parking.zone_vehicle_types type SET configured_capacity = published_counts.quantity
  FROM published_counts WHERE type.zone_id = published_counts.zone_id
    AND type.vehicle_type_id = published_counts.vehicle_type_id;

-- Ambiguous legacy quotas remain NULL until explicitly reconciled by the operator.
ALTER TABLE parking.zone_vehicle_types
    ADD CONSTRAINT ck_zone_vehicle_configured_capacity CHECK (configured_capacity IS NULL OR configured_capacity >= 0),
    ADD CONSTRAINT ck_zone_vehicle_unavailable_capacity CHECK (unavailable_capacity >= 0 AND
        (configured_capacity IS NULL OR unavailable_capacity <= configured_capacity));

-- Keep catalog disable history instead of physically deleting exclusion membership on re-enable.
ALTER TABLE catalog.parking_lot_vehicle_type_exclusions
    ADD COLUMN is_disabled boolean NOT NULL DEFAULT true,
    ADD COLUMN stopped_at timestamp with time zone NOT NULL DEFAULT now();

-- Pending renewal periods need their own expiring commitment, separate from the current paid term.
CREATE TABLE parking.subscription_renewal_holds (
    hold_id uuid PRIMARY KEY,
    renewal_id uuid NOT NULL REFERENCES access_control.subscription_renewals(renewal_id),
    zone_id uuid NOT NULL REFERENCES parking.zones(zone_id),
    vehicle_type_id uuid NOT NULL REFERENCES catalog.vehicle_types(vehicle_type_id),
    parking_space_id uuid REFERENCES parking.parking_spaces(parking_space_id),
    effective_from date NOT NULL,
    effective_to date NOT NULL,
    established_at timestamptz NOT NULL,
    expires_at timestamptz NOT NULL,
    status varchar(16) NOT NULL CHECK (status IN ('HELD', 'CONSUMED', 'RELEASED')),
    CONSTRAINT ck_renewal_hold_period CHECK (effective_to >= effective_from AND expires_at > established_at),
    CONSTRAINT uk_renewal_hold UNIQUE (renewal_id),
    CONSTRAINT fk_renewal_hold_zone_type FOREIGN KEY (zone_id, vehicle_type_id) REFERENCES parking.zone_vehicle_types(zone_id, vehicle_type_id)
);
CREATE INDEX ix_renewal_hold_zone_type ON parking.subscription_renewal_holds(zone_id, vehicle_type_id, effective_from, effective_to) WHERE status='HELD';
CREATE INDEX ix_renewal_hold_space ON parking.subscription_renewal_holds(parking_space_id) WHERE status='HELD';
