-- Independently scheduled shifts may share a display type on the same day.
DROP INDEX IF EXISTS operations.uq_shifts_lot_date_type;
