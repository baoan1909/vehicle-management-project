-- Consolidated migration 15/28: seed_internal_organization_and_accounts
-- Reproduces the final schema/reference data of the 169 migrations through 20261128120000.
-- Fresh local installation only; never apply over the old Flyway history.

-- Canonical final reference data: iam.organizations
INSERT INTO iam.organizations (organization_id, code, name, status, created_at, created_by, updated_at, updated_by, address_detail, ward_code, district_code, address_display, province_code, closed_at, closed_by, closure_reason, closure_request_id, catalog_seeded_at) VALUES ('00000000-0000-0000-0000-000000009001', 'COPARKING_INTERNAL', 'CoParking Internal', 'ACTIVE', '2026-12-03 16:22:54.91259+07', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, '2026-12-03 16:22:54.91259+07');

-- Canonical final reference data: people.user_profiles
INSERT INTO people.user_profiles (user_profile_id, full_name, date_of_birth, gender, phone_number, identify_card, status, created_at, created_by, updated_at, updated_by, address_detail, ward_code, district_code, address_display, province_code) VALUES ('10000000-0000-0000-0000-00000000a002', 'Vehicle Management System Admin', NULL, NULL, NULL, NULL, 'ACTIVE', '2026-12-03 16:22:52.472004+07', NULL, '2026-12-03 16:22:52.472004+07', NULL, NULL, NULL, NULL, NULL, NULL);

-- Canonical final reference data: iam.accounts
INSERT INTO iam.accounts (account_id, user_profile_id, username, email, role_id, status, last_login_at, failed_login_count, locked_until, password_changed_at, created_at, created_by, updated_at, updated_by, keycloak_user_id) VALUES ('20000000-0000-0000-0000-00000000a001', NULL, 'SYSTEM', 'system@vehicle-management.local', '00000000-0000-0000-0000-000000000001', 'ACTIVE', NULL, 0, NULL, '2026-12-03 16:22:52.472004+07', '2026-12-03 16:22:52.472004+07', NULL, '2026-12-03 16:22:52.472004+07', NULL, NULL);
INSERT INTO iam.accounts (account_id, user_profile_id, username, email, role_id, status, last_login_at, failed_login_count, locked_until, password_changed_at, created_at, created_by, updated_at, updated_by, keycloak_user_id) VALUES ('20000000-0000-0000-0000-00000000a002', '10000000-0000-0000-0000-00000000a002', 'vehiclemanagement.noreply', 'vehiclemanagement.noreply@gmail.com', '00000000-0000-0000-0000-000000000001', 'ACTIVE', NULL, 0, NULL, '2026-12-03 16:22:52.472004+07', '2026-12-03 16:22:52.472004+07', NULL, '2026-12-03 16:22:52.472004+07', NULL, '54fd8e18-9f9d-4d93-8f63-f4f0374da001');

