-- Existing schedules retain their previous two-person target.
ALTER TABLE operations.shifts
    ADD COLUMN IF NOT EXISTS target_staff_count integer NOT NULL DEFAULT 2;

ALTER TABLE operations.shifts
    ADD CONSTRAINT ck_shifts_target_staff_count
    CHECK (target_staff_count BETWEEN 1 AND 100);
