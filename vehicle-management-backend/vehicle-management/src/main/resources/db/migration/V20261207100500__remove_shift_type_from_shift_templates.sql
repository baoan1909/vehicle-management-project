-- Existing shifts retain their type. Templates are now identified by name and time window.
DROP INDEX IF EXISTS operations.idx_shift_templates_type_status;
DROP INDEX IF EXISTS operations.uq_shift_templates_active_lot_type;
ALTER TABLE operations.shift_templates
    DROP CONSTRAINT IF EXISTS ck_shift_templates_shift_type;
ALTER TABLE operations.shift_templates
    DROP COLUMN IF EXISTS shift_type;
