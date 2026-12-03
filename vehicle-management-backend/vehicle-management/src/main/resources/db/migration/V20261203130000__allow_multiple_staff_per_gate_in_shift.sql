-- A busy gate can have more than one operator in a single shift.
DROP INDEX IF EXISTS operations.uq_shift_assignments_active_gate;
