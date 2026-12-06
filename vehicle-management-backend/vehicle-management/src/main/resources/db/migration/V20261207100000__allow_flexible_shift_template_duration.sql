-- Shift duration belongs to each lot's schedule, not a global eight-hour rule.
ALTER TABLE operations.shift_templates
    DROP CONSTRAINT IF EXISTS ck_shift_templates_duration;
