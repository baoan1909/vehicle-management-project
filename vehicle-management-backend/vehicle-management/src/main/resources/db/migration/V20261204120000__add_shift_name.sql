ALTER TABLE operations.shifts
    ADD COLUMN name varchar(100);

UPDATE operations.shifts s
SET name = COALESCE(
    (SELECT t.name FROM operations.shift_templates t
     WHERE t.shift_template_id = s.shift_template_id),
    s.shift_code
);

ALTER TABLE operations.shifts
    ALTER COLUMN name SET NOT NULL;
