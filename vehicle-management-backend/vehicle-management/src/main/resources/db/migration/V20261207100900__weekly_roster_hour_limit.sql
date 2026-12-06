ALTER TABLE operations.employee_roster_rules
    ADD COLUMN max_minutes_per_week integer NOT NULL DEFAULT 4320,
    ADD CONSTRAINT ck_roster_rules_max_minutes_per_week
        CHECK (max_minutes_per_week BETWEEN 60 AND 4320);

COMMENT ON COLUMN operations.employee_roster_rules.max_shifts_per_week
    IS 'Legacy field retained for migration compatibility; scheduling now uses max_minutes_per_week.';
