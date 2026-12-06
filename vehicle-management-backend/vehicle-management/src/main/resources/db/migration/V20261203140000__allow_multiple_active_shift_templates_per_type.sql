-- A lot may use several active time windows with the same display shift type.
DROP INDEX IF EXISTS operations.uq_shift_templates_active_lot_type;
