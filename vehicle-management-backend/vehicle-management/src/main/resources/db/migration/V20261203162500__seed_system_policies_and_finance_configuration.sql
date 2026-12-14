-- Consolidated migration 25/28: seed_system_policies_and_finance_configuration
-- Reproduces the final schema/reference data of the 169 migrations through 20261128120000.
-- Fresh local installation only; never apply over the old Flyway history.

-- Canonical final reference data: operations.onboarding_approval_policies
INSERT INTO operations.onboarding_approval_policies (policy_id, policy_type, auto_approve_enabled, effective_from, version, created_at, created_by, updated_at, updated_by) VALUES ('62000000-0000-4000-8000-000000000001', 'CUSTOMER_ONBOARDING', false, NULL, 0, '2026-12-03 16:23:17.297662+07', NULL, NULL, NULL);
INSERT INTO operations.onboarding_approval_policies (policy_id, policy_type, auto_approve_enabled, effective_from, version, created_at, created_by, updated_at, updated_by) VALUES ('62000000-0000-4000-8000-000000000002', 'PARTNER_REGISTRATION', false, NULL, 0, '2026-12-03 16:23:17.297662+07', NULL, NULL, NULL);

-- Canonical final reference data: operations.avatar_approval_policies
INSERT INTO operations.avatar_approval_policies (policy_id, auto_approve_enabled, effective_from, version, created_at, created_by, updated_at, updated_by) VALUES ('62000000-0000-4000-8000-000000000003', false, NULL, 0, '2026-12-03 16:23:17.388817+07', NULL, NULL, NULL);

-- Canonical final reference data: billing.ledger_accounts
INSERT INTO billing.ledger_accounts (ledger_account_id, account_code, account_type, wallet_id, organization_id, currency, status, created_at) VALUES ('00000000-0000-0000-0000-000000011001', 'CUSTOMER_WALLET_LIABILITY', 'CUSTOMER_WALLET_LIABILITY', NULL, NULL, 'VND', 'ACTIVE', '2026-12-03 16:23:17.749823+07');
INSERT INTO billing.ledger_accounts (ledger_account_id, account_code, account_type, wallet_id, organization_id, currency, status, created_at) VALUES ('00000000-0000-0000-0000-000000011002', 'PARTNER_PAYABLE', 'PARTNER_PAYABLE', NULL, NULL, 'VND', 'ACTIVE', '2026-12-03 16:23:17.749823+07');
INSERT INTO billing.ledger_accounts (ledger_account_id, account_code, account_type, wallet_id, organization_id, currency, status, created_at) VALUES ('00000000-0000-0000-0000-000000011003', 'PLATFORM_CASH_CLEARING', 'PLATFORM_CASH_CLEARING', NULL, NULL, 'VND', 'ACTIVE', '2026-12-03 16:23:17.749823+07');
INSERT INTO billing.ledger_accounts (ledger_account_id, account_code, account_type, wallet_id, organization_id, currency, status, created_at) VALUES ('00000000-0000-0000-0000-000000011004', 'PLATFORM_REVENUE', 'PLATFORM_REVENUE', NULL, NULL, 'VND', 'ACTIVE', '2026-12-03 16:23:17.749823+07');
INSERT INTO billing.ledger_accounts (ledger_account_id, account_code, account_type, wallet_id, organization_id, currency, status, created_at) VALUES ('00000000-0000-0000-0000-000000011005', 'PLATFORM_VOUCHER_EXPENSE', 'PLATFORM_VOUCHER_EXPENSE', NULL, NULL, 'VND', 'ACTIVE', '2026-12-03 16:23:17.749823+07');
INSERT INTO billing.ledger_accounts (ledger_account_id, account_code, account_type, wallet_id, organization_id, currency, status, created_at) VALUES ('00000000-0000-0000-0000-000000011006', 'VOUCHER_ISSUER_PAYABLE', 'VOUCHER_ISSUER_PAYABLE', NULL, NULL, 'VND', 'ACTIVE', '2026-12-03 16:23:17.749823+07');
INSERT INTO billing.ledger_accounts (ledger_account_id, account_code, account_type, wallet_id, organization_id, currency, status, created_at) VALUES ('00000000-0000-0000-0000-000000011007', 'PAYMENT_GATEWAY_FEE_EXPENSE', 'PAYMENT_GATEWAY_FEE_EXPENSE', NULL, NULL, 'VND', 'ACTIVE', '2026-12-03 16:23:17.749823+07');
INSERT INTO billing.ledger_accounts (ledger_account_id, account_code, account_type, wallet_id, organization_id, currency, status, created_at) VALUES ('00000000-0000-0000-0000-000000011008', 'SPONSOR_RECEIVABLE', 'SPONSOR_RECEIVABLE', NULL, NULL, 'VND', 'ACTIVE', '2026-12-03 16:23:17.858966+07');
INSERT INTO billing.ledger_accounts (ledger_account_id, account_code, account_type, wallet_id, organization_id, currency, status, created_at) VALUES ('00000000-0000-0000-0000-000000011009', 'PARTNER_RECEIVABLE', 'PARTNER_RECEIVABLE', NULL, NULL, 'VND', 'ACTIVE', '2026-12-03 16:23:17.858966+07');

-- Canonical final reference data: billing.platform_fee_configuration
INSERT INTO billing.platform_fee_configuration (configuration_key, max_partner_total_rate, row_version, created_at, created_by, updated_at, updated_by) VALUES ('GLOBAL', 0.300000, 0, '2026-12-03 16:23:18.067427+07', NULL, NULL, NULL);

