ALTER TABLE operations.employee_roster_rules
    DROP CONSTRAINT ck_roster_rules_mode_fields;

ALTER TABLE operations.employee_roster_rules
    ALTER COLUMN assignment_mode DROP NOT NULL,
    ADD COLUMN max_shifts_per_week integer NOT NULL DEFAULT 6,
    ADD COLUMN max_minutes_per_24_hours integer NOT NULL DEFAULT 960,
    ADD CONSTRAINT ck_roster_rules_max_shifts_per_week
        CHECK (max_shifts_per_week BETWEEN 1 AND 7),
    ADD CONSTRAINT ck_roster_rules_max_minutes_per_24_hours
        CHECK (max_minutes_per_24_hours BETWEEN 60 AND 1440);
