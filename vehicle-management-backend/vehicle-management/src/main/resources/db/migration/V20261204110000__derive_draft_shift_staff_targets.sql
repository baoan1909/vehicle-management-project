-- Refresh existing drafts using one employee per two active lanes at each active gate.
WITH gate_lanes AS (
    SELECT z.parking_lot_id, g.gate_id, COUNT(l.lane_id)::integer AS lane_count
    FROM parking.zones z
    JOIN parking.gates g ON g.zone_id = z.zone_id AND g.status = 'ACTIVE'
    JOIN parking.lanes l ON l.gate_id = g.gate_id AND l.status = 'ACTIVE'
    WHERE z.status = 'ACTIVE'
    GROUP BY z.parking_lot_id, g.gate_id
), lot_staffing AS (
    SELECT parking_lot_id, SUM((lane_count + 1) / 2)::integer AS target_staff_count
    FROM gate_lanes
    GROUP BY parking_lot_id
)
UPDATE operations.shifts s
SET target_staff_count = ls.target_staff_count
FROM lot_staffing ls
WHERE s.parking_lot_id = ls.parking_lot_id
  AND s.status = 'DRAFT'
  AND ls.target_staff_count BETWEEN 1 AND 100;
