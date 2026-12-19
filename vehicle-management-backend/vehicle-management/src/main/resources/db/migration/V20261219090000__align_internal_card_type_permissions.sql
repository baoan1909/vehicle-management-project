-- Card types remain a shared catalog. Only grants change; card IDs and FKs are preserved.
-- Partner administrators manage the catalog; assigned managers and employees read it.
UPDATE iam.role_permissions rp
SET is_active = false, updated_at = now()
FROM iam.roles r, iam.permissions p
WHERE rp.role_id = r.role_id AND rp.permission_id = p.permission_id
  AND p.permission_code IN ('CARD_TYPE_CREATE_ALL', 'CARD_TYPE_READ_ALL', 'CARD_TYPE_UPDATE_ALL', 'CARD_TYPE_DELETE_ALL')
  AND (r.code = 'SYSTEM_ADMIN'
       OR (r.code IN ('PARKING_MANAGER', 'EMPLOYEE') AND p.permission_code <> 'CARD_TYPE_READ_ALL'));

INSERT INTO iam.role_permissions (id, role_id, permission_id, is_active, is_system, created_at)
SELECT gen_random_uuid(), r.role_id, p.permission_id, true, true, now()
FROM iam.roles r CROSS JOIN iam.permissions p
WHERE (r.code = 'PARTNER_ADMIN' AND p.permission_code IN
       ('CARD_TYPE_CREATE_ALL', 'CARD_TYPE_READ_ALL', 'CARD_TYPE_UPDATE_ALL', 'CARD_TYPE_DELETE_ALL'))
   OR (r.code IN ('PARKING_MANAGER', 'EMPLOYEE') AND p.permission_code = 'CARD_TYPE_READ_ALL')
ON CONFLICT (role_id, permission_id) DO UPDATE SET is_active = true, updated_at = now();
