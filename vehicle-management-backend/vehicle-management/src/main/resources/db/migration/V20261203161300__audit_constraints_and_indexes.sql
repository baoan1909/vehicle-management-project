-- Consolidated migration 13/28: audit_constraints_and_indexes
-- Reproduces the final schema/reference data of the 169 migrations through 20261128120000.
-- Fresh local installation only; never apply over the old Flyway history.

--
-- Name: audit_logs; Type: TABLE; Schema: audit; Owner: -
--

CREATE TABLE audit.audit_logs (
    audit_log_id uuid DEFAULT gen_random_uuid() NOT NULL,
    actor_account_id uuid,
    action character varying(100) NOT NULL,
    target_schema character varying(50),
    target_table character varying(80),
    target_id uuid,
    old_data jsonb,
    new_data jsonb,
    ip_address character varying(50),
    user_agent text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid
);

--
-- Name: deleted_identity_fingerprints; Type: TABLE; Schema: audit; Owner: -
--

CREATE TABLE audit.deleted_identity_fingerprints (
    identity_fingerprint_id uuid DEFAULT gen_random_uuid() NOT NULL,
    request_id uuid NOT NULL,
    account_id uuid NOT NULL,
    identity_type character varying(40) NOT NULL,
    fingerprint character varying(64) NOT NULL,
    key_version character varying(30) NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT ck_deleted_identity_fingerprint_sha256 CHECK (((fingerprint)::text ~ '^[0-9a-f]{64}$'::text)),
    CONSTRAINT ck_deleted_identity_fingerprint_type CHECK (((identity_type)::text = ANY ((ARRAY['USERNAME'::character varying, 'EMAIL'::character varying, 'PHONE_NUMBER'::character varying, 'IDENTIFY_CARD'::character varying, 'CUSTOMER_CODE'::character varying, 'EMPLOYEE_CODE'::character varying, 'PROVIDER_SUBJECT'::character varying])::text[])))
);

--
-- Name: parking_scope_tenant_violations; Type: VIEW; Schema: iam; Owner: -
--

CREATE VIEW iam.parking_scope_tenant_violations AS
 SELECT 'MANAGER'::character varying AS assignment_kind,
    assignment.assignment_id,
    assignment.organization_id,
    assignment.parking_lot_id
   FROM (iam.parking_lot_management_assignments assignment
     JOIN parking.parking_lots lot ON ((lot.parking_lot_id = assignment.parking_lot_id)))
  WHERE (assignment.organization_id <> lot.organization_id)
UNION ALL
 SELECT 'EMPLOYEE'::character varying AS assignment_kind,
    assignment.assignment_id,
    assignment.organization_id,
    assignment.parking_lot_id
   FROM (people.employee_parking_lot_assignments assignment
     JOIN parking.parking_lots lot ON ((lot.parking_lot_id = assignment.parking_lot_id)))
  WHERE (assignment.organization_id <> lot.organization_id);

--
-- Name: employee_lot_assignment_remediation; Type: VIEW; Schema: operations; Owner: -
--

CREATE VIEW operations.employee_lot_assignment_remediation AS
 SELECT assignment.shift_assignment_id,
    assignment.employee_id,
    shift.parking_lot_id,
    shift.start_time,
    shift.end_time,
    shift.status AS shift_status
   FROM (operations.shift_assignments assignment
     JOIN operations.shifts shift ON ((shift.shift_id = assignment.shift_id)))
  WHERE (((assignment.status)::text <> 'REMOVED'::text) AND (assignment.employee_parking_lot_assignment_id IS NULL));

--
-- Name: cards cards_card_number_key; Type: CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.cards
    ADD CONSTRAINT cards_card_number_key UNIQUE (card_number);

--
-- Name: cards cards_pkey; Type: CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.cards
    ADD CONSTRAINT cards_pkey PRIMARY KEY (card_id);

--
-- Name: cards cards_uid_key; Type: CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.cards
    ADD CONSTRAINT cards_uid_key UNIQUE (uid);

--
-- Name: lost_card_reports lost_card_reports_pkey; Type: CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.lost_card_reports
    ADD CONSTRAINT lost_card_reports_pkey PRIMARY KEY (lost_card_report_id);

--
-- Name: subscription_renewals subscription_renewals_pkey; Type: CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.subscription_renewals
    ADD CONSTRAINT subscription_renewals_pkey PRIMARY KEY (renewal_id);

--
-- Name: subscriptions subscriptions_pkey; Type: CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.subscriptions
    ADD CONSTRAINT subscriptions_pkey PRIMARY KEY (subscription_id);

--
-- Name: subscription_renewals uq_subscription_renewals_invoice; Type: CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.subscription_renewals
    ADD CONSTRAINT uq_subscription_renewals_invoice UNIQUE (invoice_id);

--
-- Name: ai_message_citations ai_message_citations_pkey; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_message_citations
    ADD CONSTRAINT ai_message_citations_pkey PRIMARY KEY (citation_id);

--
-- Name: ai_model_catalog ai_model_catalog_pkey; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_model_catalog
    ADD CONSTRAINT ai_model_catalog_pkey PRIMARY KEY (provider, model_id);

--
-- Name: ai_model_configurations ai_model_configurations_pkey; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_model_configurations
    ADD CONSTRAINT ai_model_configurations_pkey PRIMARY KEY (configuration_id);

--
-- Name: ai_model_warnings ai_model_warnings_pkey; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_model_warnings
    ADD CONSTRAINT ai_model_warnings_pkey PRIMARY KEY (warning_id);

--
-- Name: ai_retrieval_audit_results ai_retrieval_audit_results_pkey; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_retrieval_audit_results
    ADD CONSTRAINT ai_retrieval_audit_results_pkey PRIMARY KEY (audit_result_id);

--
-- Name: ai_retrieval_audits ai_retrieval_audits_pkey; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_retrieval_audits
    ADD CONSTRAINT ai_retrieval_audits_pkey PRIMARY KEY (retrieval_audit_id);

--
-- Name: ai_runs ai_runs_pkey; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_runs
    ADD CONSTRAINT ai_runs_pkey PRIMARY KEY (run_id);

--
-- Name: ai_tool_calls ai_tool_calls_pkey; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_tool_calls
    ADD CONSTRAINT ai_tool_calls_pkey PRIMARY KEY (tool_call_id);

--
-- Name: assistant_jobs assistant_jobs_pkey; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.assistant_jobs
    ADD CONSTRAINT assistant_jobs_pkey PRIMARY KEY (job_id);

--
-- Name: knowledge_chunks knowledge_chunks_pkey; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_chunks
    ADD CONSTRAINT knowledge_chunks_pkey PRIMARY KEY (chunk_id);

--
-- Name: knowledge_document_blocks knowledge_document_blocks_pkey; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_document_blocks
    ADD CONSTRAINT knowledge_document_blocks_pkey PRIMARY KEY (block_id);

--
-- Name: knowledge_documents knowledge_documents_pkey; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_documents
    ADD CONSTRAINT knowledge_documents_pkey PRIMARY KEY (document_id);

--
-- Name: knowledge_embeddings knowledge_embeddings_pkey; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_embeddings
    ADD CONSTRAINT knowledge_embeddings_pkey PRIMARY KEY (embedding_id);

--
-- Name: knowledge_index_versions knowledge_index_versions_pkey; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_index_versions
    ADD CONSTRAINT knowledge_index_versions_pkey PRIMARY KEY (index_version_id);

--
-- Name: knowledge_ingestion_job_events knowledge_ingestion_job_events_pkey; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_ingestion_job_events
    ADD CONSTRAINT knowledge_ingestion_job_events_pkey PRIMARY KEY (event_id);

--
-- Name: knowledge_ingestion_jobs knowledge_ingestion_jobs_pkey; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_ingestion_jobs
    ADD CONSTRAINT knowledge_ingestion_jobs_pkey PRIMARY KEY (ingestion_job_id);

--
-- Name: knowledge_sources knowledge_sources_pkey; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_sources
    ADD CONSTRAINT knowledge_sources_pkey PRIMARY KEY (source_id);

--
-- Name: knowledge_staged_embeddings knowledge_staged_embeddings_pkey; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_staged_embeddings
    ADD CONSTRAINT knowledge_staged_embeddings_pkey PRIMARY KEY (staged_embedding_id);

--
-- Name: retired_provider_records retired_provider_records_pkey; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.retired_provider_records
    ADD CONSTRAINT retired_provider_records_pkey PRIMARY KEY (record_table, record_key);

--
-- Name: ai_retrieval_audit_results uq_ai_retrieval_audit_results_audit_chunk; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_retrieval_audit_results
    ADD CONSTRAINT uq_ai_retrieval_audit_results_audit_chunk UNIQUE (retrieval_audit_id, chunk_id);

--
-- Name: knowledge_document_blocks uq_knowledge_document_blocks_version_index; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_document_blocks
    ADD CONSTRAINT uq_knowledge_document_blocks_version_index UNIQUE (document_id, doc_version, block_index);

--
-- Name: knowledge_index_versions uq_knowledge_index_versions_code; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_index_versions
    ADD CONSTRAINT uq_knowledge_index_versions_code UNIQUE (version_code);

--
-- Name: knowledge_staged_embeddings uq_knowledge_staged_fingerprint; Type: CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_staged_embeddings
    ADD CONSTRAINT uq_knowledge_staged_fingerprint UNIQUE (chunk_id, embedding_fingerprint);

--
-- Name: audit_logs audit_logs_pkey; Type: CONSTRAINT; Schema: audit; Owner: -
--

ALTER TABLE ONLY audit.audit_logs
    ADD CONSTRAINT audit_logs_pkey PRIMARY KEY (audit_log_id);

--
-- Name: deleted_identity_fingerprints deleted_identity_fingerprints_pkey; Type: CONSTRAINT; Schema: audit; Owner: -
--

ALTER TABLE ONLY audit.deleted_identity_fingerprints
    ADD CONSTRAINT deleted_identity_fingerprints_pkey PRIMARY KEY (identity_fingerprint_id);

--
-- Name: deleted_identity_fingerprints uq_deleted_identity_fingerprint_request_value; Type: CONSTRAINT; Schema: audit; Owner: -
--

ALTER TABLE ONLY audit.deleted_identity_fingerprints
    ADD CONSTRAINT uq_deleted_identity_fingerprint_request_value UNIQUE (request_id, identity_type, fingerprint, key_version);

--
-- Name: platform_fee_rule_versions ex_platform_fee_rule_versions_active_period; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.platform_fee_rule_versions
    ADD CONSTRAINT ex_platform_fee_rule_versions_active_period EXCLUDE USING gist (platform_fee_type_id WITH =, tstzrange(effective_from, effective_to, '[)'::text) WITH &&) WHERE (((status)::text = 'ACTIVE'::text));

--
-- Name: financial_transactions financial_transactions_pkey; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.financial_transactions
    ADD CONSTRAINT financial_transactions_pkey PRIMARY KEY (financial_transaction_id);

--
-- Name: invoices invoices_invoice_no_key; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.invoices
    ADD CONSTRAINT invoices_invoice_no_key UNIQUE (invoice_no);

--
-- Name: invoices invoices_pkey; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.invoices
    ADD CONSTRAINT invoices_pkey PRIMARY KEY (invoice_id);

--
-- Name: ledger_accounts ledger_accounts_pkey; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.ledger_accounts
    ADD CONSTRAINT ledger_accounts_pkey PRIMARY KEY (ledger_account_id);

--
-- Name: ledger_entries ledger_entries_pkey; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.ledger_entries
    ADD CONSTRAINT ledger_entries_pkey PRIMARY KEY (ledger_entry_id);

--
-- Name: outbox_events outbox_events_pkey; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.outbox_events
    ADD CONSTRAINT outbox_events_pkey PRIMARY KEY (event_id);

--
-- Name: partner_bank_accounts partner_bank_accounts_pkey; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.partner_bank_accounts
    ADD CONSTRAINT partner_bank_accounts_pkey PRIMARY KEY (bank_account_id);

--
-- Name: payments payments_pkey; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.payments
    ADD CONSTRAINT payments_pkey PRIMARY KEY (payment_id);

--
-- Name: payout_requests payout_requests_pkey; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.payout_requests
    ADD CONSTRAINT payout_requests_pkey PRIMARY KEY (payout_request_id);

--
-- Name: platform_fee_configuration pk_platform_fee_configuration; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.platform_fee_configuration
    ADD CONSTRAINT pk_platform_fee_configuration PRIMARY KEY (configuration_key);

--
-- Name: platform_fee_rule_versions pk_platform_fee_rule_versions; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.platform_fee_rule_versions
    ADD CONSTRAINT pk_platform_fee_rule_versions PRIMARY KEY (platform_fee_rule_version_id);

--
-- Name: platform_fee_types pk_platform_fee_types; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.platform_fee_types
    ADD CONSTRAINT pk_platform_fee_types PRIMARY KEY (platform_fee_type_id);

--
-- Name: platform_fee_assessment_lines platform_fee_assessment_lines_pkey; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.platform_fee_assessment_lines
    ADD CONSTRAINT platform_fee_assessment_lines_pkey PRIMARY KEY (platform_fee_assessment_line_id);

--
-- Name: platform_fee_assessments platform_fee_assessments_pkey; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.platform_fee_assessments
    ADD CONSTRAINT platform_fee_assessments_pkey PRIMARY KEY (platform_fee_assessment_id);

--
-- Name: revenue_allocation_reversals revenue_allocation_reversals_pkey; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.revenue_allocation_reversals
    ADD CONSTRAINT revenue_allocation_reversals_pkey PRIMARY KEY (revenue_allocation_reversal_id);

--
-- Name: revenue_allocations revenue_allocations_pkey; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.revenue_allocations
    ADD CONSTRAINT revenue_allocations_pkey PRIMARY KEY (revenue_allocation_id);

--
-- Name: outbox_events uq_billing_outbox_business_event; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.outbox_events
    ADD CONSTRAINT uq_billing_outbox_business_event UNIQUE (aggregate_type, aggregate_id, event_type);

--
-- Name: financial_transactions uq_financial_transactions_code; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.financial_transactions
    ADD CONSTRAINT uq_financial_transactions_code UNIQUE (transaction_code);

--
-- Name: financial_transactions uq_financial_transactions_idempotency; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.financial_transactions
    ADD CONSTRAINT uq_financial_transactions_idempotency UNIQUE (idempotency_key);

--
-- Name: ledger_accounts uq_ledger_accounts_code; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.ledger_accounts
    ADD CONSTRAINT uq_ledger_accounts_code UNIQUE (account_code);

--
-- Name: partner_bank_accounts uq_partner_bank_account; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.partner_bank_accounts
    ADD CONSTRAINT uq_partner_bank_account UNIQUE (organization_id, bank_code, account_number);

--
-- Name: payout_requests uq_payout_requests_idempotency; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.payout_requests
    ADD CONSTRAINT uq_payout_requests_idempotency UNIQUE (idempotency_key);

--
-- Name: platform_fee_assessments uq_platform_fee_assessments_payment; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.platform_fee_assessments
    ADD CONSTRAINT uq_platform_fee_assessments_payment UNIQUE (payment_id);

--
-- Name: platform_fee_rule_versions uq_platform_fee_rule_versions_type_version; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.platform_fee_rule_versions
    ADD CONSTRAINT uq_platform_fee_rule_versions_type_version UNIQUE (platform_fee_type_id, version);

--
-- Name: platform_fee_types uq_platform_fee_types_fee_code; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.platform_fee_types
    ADD CONSTRAINT uq_platform_fee_types_fee_code UNIQUE (fee_code);

--
-- Name: revenue_allocation_reversals uq_revenue_allocation_reversal_refund; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.revenue_allocation_reversals
    ADD CONSTRAINT uq_revenue_allocation_reversal_refund UNIQUE (refund_payment_id);

--
-- Name: revenue_allocations uq_revenue_allocations_payment; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.revenue_allocations
    ADD CONSTRAINT uq_revenue_allocations_payment UNIQUE (payment_id);

--
-- Name: voucher_redemptions uq_voucher_redemptions_invoice; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.voucher_redemptions
    ADD CONSTRAINT uq_voucher_redemptions_invoice UNIQUE (invoice_id);

--
-- Name: wallet_topup_orders uq_wallet_topup_orders_idempotency; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.wallet_topup_orders
    ADD CONSTRAINT uq_wallet_topup_orders_idempotency UNIQUE (idempotency_key);

--
-- Name: wallet_topup_orders uq_wallet_topup_orders_ref; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.wallet_topup_orders
    ADD CONSTRAINT uq_wallet_topup_orders_ref UNIQUE (transaction_ref);

--
-- Name: voucher_redemptions voucher_redemptions_pkey; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.voucher_redemptions
    ADD CONSTRAINT voucher_redemptions_pkey PRIMARY KEY (voucher_redemption_id);

--
-- Name: wallet_adjustments wallet_adjustments_pkey; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.wallet_adjustments
    ADD CONSTRAINT wallet_adjustments_pkey PRIMARY KEY (wallet_adjustment_id);

--
-- Name: wallet_topup_orders wallet_topup_orders_pkey; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.wallet_topup_orders
    ADD CONSTRAINT wallet_topup_orders_pkey PRIMARY KEY (topup_order_id);

--
-- Name: wallets wallets_pkey; Type: CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.wallets
    ADD CONSTRAINT wallets_pkey PRIMARY KEY (wallet_id);

--
-- Name: card_types card_types_code_key; Type: CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.card_types
    ADD CONSTRAINT card_types_code_key UNIQUE (code);

--
-- Name: card_types card_types_pkey; Type: CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.card_types
    ADD CONSTRAINT card_types_pkey PRIMARY KEY (card_type_id);

--
-- Name: holiday_calendar holiday_calendar_holiday_date_key; Type: CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.holiday_calendar
    ADD CONSTRAINT holiday_calendar_holiday_date_key UNIQUE (holiday_date);

--
-- Name: holiday_calendar holiday_calendar_pkey; Type: CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.holiday_calendar
    ADD CONSTRAINT holiday_calendar_pkey PRIMARY KEY (holiday_id);

--
-- Name: parking_lot_ticket_type_enrollments parking_lot_ticket_type_enrollments_pkey; Type: CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.parking_lot_ticket_type_enrollments
    ADD CONSTRAINT parking_lot_ticket_type_enrollments_pkey PRIMARY KEY (parking_lot_id, ticket_type_id);

--
-- Name: parking_lot_ticket_type_exclusions parking_lot_ticket_type_exclusions_pkey; Type: CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.parking_lot_ticket_type_exclusions
    ADD CONSTRAINT parking_lot_ticket_type_exclusions_pkey PRIMARY KEY (parking_lot_id, ticket_type_id);

--
-- Name: parking_lot_vehicle_type_enrollments parking_lot_vehicle_type_enrollments_pkey; Type: CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.parking_lot_vehicle_type_enrollments
    ADD CONSTRAINT parking_lot_vehicle_type_enrollments_pkey PRIMARY KEY (parking_lot_id, vehicle_type_id);

--
-- Name: parking_lot_vehicle_type_exclusions parking_lot_vehicle_type_exclusions_pkey; Type: CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.parking_lot_vehicle_type_exclusions
    ADD CONSTRAINT parking_lot_vehicle_type_exclusions_pkey PRIMARY KEY (parking_lot_id, vehicle_type_id);

--
-- Name: price_plans price_plans_pkey; Type: CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.price_plans
    ADD CONSTRAINT price_plans_pkey PRIMARY KEY (price_plan_id);

--
-- Name: price_rules price_rules_pkey; Type: CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.price_rules
    ADD CONSTRAINT price_rules_pkey PRIMARY KEY (price_rule_id);

--
-- Name: ticket_types ticket_types_pkey; Type: CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.ticket_types
    ADD CONSTRAINT ticket_types_pkey PRIMARY KEY (ticket_type_id);

--
-- Name: price_plans uq_price_plans_org_code; Type: CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.price_plans
    ADD CONSTRAINT uq_price_plans_org_code UNIQUE (organization_id, code);

--
-- Name: price_plans uq_price_plans_org_id; Type: CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.price_plans
    ADD CONSTRAINT uq_price_plans_org_id UNIQUE (organization_id, price_plan_id);

--
-- Name: ticket_types uq_ticket_types_org_id; Type: CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.ticket_types
    ADD CONSTRAINT uq_ticket_types_org_id UNIQUE (organization_id, ticket_type_id);

--
-- Name: vehicle_types uq_vehicle_types_org_code; Type: CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.vehicle_types
    ADD CONSTRAINT uq_vehicle_types_org_code UNIQUE (organization_id, code);

--
-- Name: vehicle_types uq_vehicle_types_org_id; Type: CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.vehicle_types
    ADD CONSTRAINT uq_vehicle_types_org_id UNIQUE (organization_id, vehicle_type_id);

--
-- Name: vehicle_types vehicle_types_pkey; Type: CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.vehicle_types
    ADD CONSTRAINT vehicle_types_pkey PRIMARY KEY (vehicle_type_id);

--
-- Name: voucher_financial_terms voucher_financial_terms_pkey; Type: CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.voucher_financial_terms
    ADD CONSTRAINT voucher_financial_terms_pkey PRIMARY KEY (voucher_financial_term_id);

--
-- Name: vouchers vouchers_pkey; Type: CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.vouchers
    ADD CONSTRAINT vouchers_pkey PRIMARY KEY (voucher_id);

--
-- Name: devices devices_device_code_key; Type: CONSTRAINT; Schema: hardware; Owner: -
--

ALTER TABLE ONLY hardware.devices
    ADD CONSTRAINT devices_device_code_key UNIQUE (device_code);

--
-- Name: devices devices_pkey; Type: CONSTRAINT; Schema: hardware; Owner: -
--

ALTER TABLE ONLY hardware.devices
    ADD CONSTRAINT devices_pkey PRIMARY KEY (device_id);

--
-- Name: account_deletion_cleanup_items account_deletion_cleanup_items_pkey; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.account_deletion_cleanup_items
    ADD CONSTRAINT account_deletion_cleanup_items_pkey PRIMARY KEY (cleanup_item_id);

--
-- Name: account_deletion_organization_scopes account_deletion_organization_scopes_pkey; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.account_deletion_organization_scopes
    ADD CONSTRAINT account_deletion_organization_scopes_pkey PRIMARY KEY (scope_id);

--
-- Name: account_deletion_requests account_deletion_requests_pkey; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.account_deletion_requests
    ADD CONSTRAINT account_deletion_requests_pkey PRIMARY KEY (request_id);

--
-- Name: account_status_history account_status_history_pkey; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.account_status_history
    ADD CONSTRAINT account_status_history_pkey PRIMARY KEY (account_status_history_id);

--
-- Name: accounts accounts_email_key; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.accounts
    ADD CONSTRAINT accounts_email_key UNIQUE (email);

--
-- Name: accounts accounts_pkey; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.accounts
    ADD CONSTRAINT accounts_pkey PRIMARY KEY (account_id);

--
-- Name: accounts accounts_user_profile_id_key; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.accounts
    ADD CONSTRAINT accounts_user_profile_id_key UNIQUE (user_profile_id);

--
-- Name: accounts accounts_username_key; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.accounts
    ADD CONSTRAINT accounts_username_key UNIQUE (username);

--
-- Name: parking_lot_management_assignments ex_manager_lot_assignment_period; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.parking_lot_management_assignments
    ADD CONSTRAINT ex_manager_lot_assignment_period EXCLUDE USING gist (manager_account_id WITH =, parking_lot_id WITH =, tstzrange(effective_from, COALESCE(effective_to, 'infinity'::timestamp with time zone), '[)'::text) WITH &&) WHERE (((status)::text = ANY ((ARRAY['PENDING_ACCEPTANCE'::character varying, 'ACTIVE'::character varying])::text[])));

--
-- Name: parking_lot_management_assignments ex_primary_management_assignment_period; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.parking_lot_management_assignments
    ADD CONSTRAINT ex_primary_management_assignment_period EXCLUDE USING gist (parking_lot_id WITH =, tstzrange(effective_from, COALESCE(effective_to, 'infinity'::timestamp with time zone), '[)'::text) WITH &&) WHERE ((((management_role)::text = 'PRIMARY'::text) AND ((status)::text = ANY ((ARRAY['PENDING_ACCEPTANCE'::character varying, 'ACTIVE'::character varying])::text[]))));

--
-- Name: member_parking_lot_scopes member_parking_lot_scopes_pkey; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.member_parking_lot_scopes
    ADD CONSTRAINT member_parking_lot_scopes_pkey PRIMARY KEY (member_parking_lot_scope_id);

--
-- Name: organization_memberships organization_memberships_pkey; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.organization_memberships
    ADD CONSTRAINT organization_memberships_pkey PRIMARY KEY (organization_membership_id);

--
-- Name: organizations organizations_pkey; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.organizations
    ADD CONSTRAINT organizations_pkey PRIMARY KEY (organization_id);

--
-- Name: parking_lot_management_assignments parking_lot_management_assignments_pkey; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.parking_lot_management_assignments
    ADD CONSTRAINT parking_lot_management_assignments_pkey PRIMARY KEY (assignment_id);

--
-- Name: permission_actions permission_actions_code_key; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.permission_actions
    ADD CONSTRAINT permission_actions_code_key UNIQUE (code);

--
-- Name: permission_actions permission_actions_pkey; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.permission_actions
    ADD CONSTRAINT permission_actions_pkey PRIMARY KEY (action_id);

--
-- Name: permission_modules permission_modules_code_key; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.permission_modules
    ADD CONSTRAINT permission_modules_code_key UNIQUE (code);

--
-- Name: permission_modules permission_modules_pkey; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.permission_modules
    ADD CONSTRAINT permission_modules_pkey PRIMARY KEY (module_id);

--
-- Name: permission_scopes permission_scopes_code_key; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.permission_scopes
    ADD CONSTRAINT permission_scopes_code_key UNIQUE (code);

--
-- Name: permission_scopes permission_scopes_pkey; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.permission_scopes
    ADD CONSTRAINT permission_scopes_pkey PRIMARY KEY (scope_id);

--
-- Name: permissions permissions_permission_code_key; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.permissions
    ADD CONSTRAINT permissions_permission_code_key UNIQUE (permission_code);

--
-- Name: permissions permissions_pkey; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.permissions
    ADD CONSTRAINT permissions_pkey PRIMARY KEY (permission_id);

--
-- Name: account_identities pk_account_identities; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.account_identities
    ADD CONSTRAINT pk_account_identities PRIMARY KEY (account_identity_id);

--
-- Name: role_permissions role_permissions_pkey; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.role_permissions
    ADD CONSTRAINT role_permissions_pkey PRIMARY KEY (id);

--
-- Name: roles roles_code_key; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.roles
    ADD CONSTRAINT roles_code_key UNIQUE (code);

--
-- Name: roles roles_pkey; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.roles
    ADD CONSTRAINT roles_pkey PRIMARY KEY (role_id);

--
-- Name: account_deletion_cleanup_items uq_account_deletion_cleanup_resource; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.account_deletion_cleanup_items
    ADD CONSTRAINT uq_account_deletion_cleanup_resource UNIQUE (request_id, resource_type, external_identifier);

--
-- Name: account_deletion_organization_scopes uq_account_deletion_organization_scope; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.account_deletion_organization_scopes
    ADD CONSTRAINT uq_account_deletion_organization_scope UNIQUE (request_id, organization_id);

--
-- Name: account_identities uq_account_identities_account_provider; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.account_identities
    ADD CONSTRAINT uq_account_identities_account_provider UNIQUE (account_id, provider);

--
-- Name: account_identities uq_account_identities_provider_subject; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.account_identities
    ADD CONSTRAINT uq_account_identities_provider_subject UNIQUE (provider, provider_subject);

--
-- Name: accounts uq_accounts_keycloak_user_id; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.accounts
    ADD CONSTRAINT uq_accounts_keycloak_user_id UNIQUE (keycloak_user_id);

--
-- Name: member_parking_lot_scopes uq_member_parking_lot_scopes_membership_lot; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.member_parking_lot_scopes
    ADD CONSTRAINT uq_member_parking_lot_scopes_membership_lot UNIQUE (organization_membership_id, parking_lot_id);

--
-- Name: organization_memberships uq_organization_memberships_organization_account; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.organization_memberships
    ADD CONSTRAINT uq_organization_memberships_organization_account UNIQUE (organization_id, account_id);

--
-- Name: organizations uq_organizations_code; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.organizations
    ADD CONSTRAINT uq_organizations_code UNIQUE (code);

--
-- Name: permissions uq_permissions_module_action_scope; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.permissions
    ADD CONSTRAINT uq_permissions_module_action_scope UNIQUE (module_id, action_id, scope_id);

--
-- Name: role_permissions uq_role_permissions; Type: CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.role_permissions
    ADD CONSTRAINT uq_role_permissions UNIQUE (role_id, permission_id);

--
-- Name: broadcast_announcements broadcast_announcements_pkey; Type: CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.broadcast_announcements
    ADD CONSTRAINT broadcast_announcements_pkey PRIMARY KEY (broadcast_id);

--
-- Name: notifications notifications_pkey; Type: CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.notifications
    ADD CONSTRAINT notifications_pkey PRIMARY KEY (notification_id);

--
-- Name: user_guide_journey_step_configs uq_user_guide_journey_step_config_version_key; Type: CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_journey_step_configs
    ADD CONSTRAINT uq_user_guide_journey_step_config_version_key UNIQUE (guide_version_id, step_key);

--
-- Name: user_guide_steps uq_user_guide_steps_version_order; Type: CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_steps
    ADD CONSTRAINT uq_user_guide_steps_version_order UNIQUE (guide_version_id, display_order);

--
-- Name: user_guide_user_states uq_user_guide_user_states_account_guide; Type: CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_user_states
    ADD CONSTRAINT uq_user_guide_user_states_account_guide UNIQUE (account_id, guide_id);

--
-- Name: user_guide_versions uq_user_guide_versions_guide_number; Type: CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_versions
    ADD CONSTRAINT uq_user_guide_versions_guide_number UNIQUE (guide_id, version_number);

--
-- Name: user_guide_audiences user_guide_audiences_pkey; Type: CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_audiences
    ADD CONSTRAINT user_guide_audiences_pkey PRIMARY KEY (audience_id);

--
-- Name: user_guide_features user_guide_features_code_key; Type: CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_features
    ADD CONSTRAINT user_guide_features_code_key UNIQUE (code);

--
-- Name: user_guide_features user_guide_features_pkey; Type: CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_features
    ADD CONSTRAINT user_guide_features_pkey PRIMARY KEY (feature_id);

--
-- Name: user_guide_journey_step_configs user_guide_journey_step_configs_pkey; Type: CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_journey_step_configs
    ADD CONSTRAINT user_guide_journey_step_configs_pkey PRIMARY KEY (step_id);

--
-- Name: user_guide_steps user_guide_steps_pkey; Type: CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_steps
    ADD CONSTRAINT user_guide_steps_pkey PRIMARY KEY (step_id);

--
-- Name: user_guide_user_states user_guide_user_states_pkey; Type: CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_user_states
    ADD CONSTRAINT user_guide_user_states_pkey PRIMARY KEY (user_guide_state_id);

--
-- Name: user_guide_versions user_guide_versions_pkey; Type: CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_versions
    ADD CONSTRAINT user_guide_versions_pkey PRIMARY KEY (guide_version_id);

--
-- Name: user_guides user_guides_code_key; Type: CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guides
    ADD CONSTRAINT user_guides_code_key UNIQUE (code);

--
-- Name: user_guides user_guides_pkey; Type: CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guides
    ADD CONSTRAINT user_guides_pkey PRIMARY KEY (guide_id);

--
-- Name: approval_requests approval_requests_pkey; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.approval_requests
    ADD CONSTRAINT approval_requests_pkey PRIMARY KEY (approval_request_id);

--
-- Name: avatar_approval_policies avatar_approval_policies_pkey; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.avatar_approval_policies
    ADD CONSTRAINT avatar_approval_policies_pkey PRIMARY KEY (policy_id);

--
-- Name: chat_conversation_members chat_conversation_members_pkey; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.chat_conversation_members
    ADD CONSTRAINT chat_conversation_members_pkey PRIMARY KEY (conversation_member_id);

--
-- Name: chat_conversations chat_conversations_pkey; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.chat_conversations
    ADD CONSTRAINT chat_conversations_pkey PRIMARY KEY (conversation_id);

--
-- Name: chat_message_attachments chat_message_attachments_pkey; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.chat_message_attachments
    ADD CONSTRAINT chat_message_attachments_pkey PRIMARY KEY (attachment_id);

--
-- Name: chat_messages chat_messages_pkey; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.chat_messages
    ADD CONSTRAINT chat_messages_pkey PRIMARY KEY (message_id);

--
-- Name: employee_roster_rules employee_roster_rules_pkey; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.employee_roster_rules
    ADD CONSTRAINT employee_roster_rules_pkey PRIMARY KEY (roster_rule_id);

--
-- Name: guest_support_requests guest_support_requests_pkey; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.guest_support_requests
    ADD CONSTRAINT guest_support_requests_pkey PRIMARY KEY (guest_support_request_id);

--
-- Name: onboarding_approval_policies onboarding_approval_policies_pkey; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.onboarding_approval_policies
    ADD CONSTRAINT onboarding_approval_policies_pkey PRIMARY KEY (policy_id);

--
-- Name: onboarding_approval_policies onboarding_approval_policies_policy_type_key; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.onboarding_approval_policies
    ADD CONSTRAINT onboarding_approval_policies_policy_type_key UNIQUE (policy_type);

--
-- Name: parking_lot_work_queue parking_lot_work_queue_pkey; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.parking_lot_work_queue
    ADD CONSTRAINT parking_lot_work_queue_pkey PRIMARY KEY (work_item_id);

--
-- Name: shift_assignments shift_assignments_pkey; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shift_assignments
    ADD CONSTRAINT shift_assignments_pkey PRIMARY KEY (shift_assignment_id);

--
-- Name: shift_templates shift_templates_pkey; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shift_templates
    ADD CONSTRAINT shift_templates_pkey PRIMARY KEY (shift_template_id);

--
-- Name: shifts shifts_pkey; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shifts
    ADD CONSTRAINT shifts_pkey PRIMARY KEY (shift_id);

--
-- Name: shifts shifts_shift_code_key; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shifts
    ADD CONSTRAINT shifts_shift_code_key UNIQUE (shift_code);

--
-- Name: support_ticket_categories support_ticket_categories_pkey; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_ticket_categories
    ADD CONSTRAINT support_ticket_categories_pkey PRIMARY KEY (category_id);

--
-- Name: support_ticket_category_permissions support_ticket_category_permissions_pkey; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_ticket_category_permissions
    ADD CONSTRAINT support_ticket_category_permissions_pkey PRIMARY KEY (category_permission_id);

--
-- Name: support_ticket_conversation_links support_ticket_conversation_links_pkey; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_ticket_conversation_links
    ADD CONSTRAINT support_ticket_conversation_links_pkey PRIMARY KEY (support_ticket_conversation_link_id);

--
-- Name: support_ticket_events support_ticket_events_pkey; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_ticket_events
    ADD CONSTRAINT support_ticket_events_pkey PRIMARY KEY (event_id);

--
-- Name: support_tickets support_tickets_pkey; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_tickets
    ADD CONSTRAINT support_tickets_pkey PRIMARY KEY (support_ticket_id);

--
-- Name: chat_conversation_members uq_chat_members_conversation_account; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.chat_conversation_members
    ADD CONSTRAINT uq_chat_members_conversation_account UNIQUE (conversation_id, account_id);

--
-- Name: guest_support_requests uq_guest_support_idempotency; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.guest_support_requests
    ADD CONSTRAINT uq_guest_support_idempotency UNIQUE (contact_hash, idempotency_hash);

--
-- Name: guest_support_requests uq_guest_support_reference; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.guest_support_requests
    ADD CONSTRAINT uq_guest_support_reference UNIQUE (public_reference_code);

--
-- Name: support_ticket_category_permissions uq_support_ticket_category_permission; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_ticket_category_permissions
    ADD CONSTRAINT uq_support_ticket_category_permission UNIQUE (category_id, permission_id);

--
-- Name: support_ticket_events uq_support_ticket_events_conversation_idempotency; Type: CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_ticket_events
    ADD CONSTRAINT uq_support_ticket_events_conversation_idempotency UNIQUE (conversation_id, idempotency_key);

--
-- Name: check_in_space_holds check_in_space_holds_pkey; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.check_in_space_holds
    ADD CONSTRAINT check_in_space_holds_pkey PRIMARY KEY (hold_id);

--
-- Name: check_in_space_holds check_in_space_holds_request_id_key; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.check_in_space_holds
    ADD CONSTRAINT check_in_space_holds_request_id_key UNIQUE (request_id);

--
-- Name: customer_reservations customer_reservations_invoice_id_key; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.customer_reservations
    ADD CONSTRAINT customer_reservations_invoice_id_key UNIQUE (invoice_id);

--
-- Name: customer_reservations customer_reservations_parking_session_id_key; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.customer_reservations
    ADD CONSTRAINT customer_reservations_parking_session_id_key UNIQUE (parking_session_id);

--
-- Name: customer_reservations customer_reservations_pkey; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.customer_reservations
    ADD CONSTRAINT customer_reservations_pkey PRIMARY KEY (reservation_id);

--
-- Name: customer_reservations customer_reservations_qr_token_key; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.customer_reservations
    ADD CONSTRAINT customer_reservations_qr_token_key UNIQUE (qr_token);

--
-- Name: parking_space_allocations ex_parking_space_allocations_no_overlap; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_space_allocations
    ADD CONSTRAINT ex_parking_space_allocations_no_overlap EXCLUDE USING gist (parking_space_id WITH =, daterange(effective_from, effective_to, '[]'::text) WITH &&) WHERE (((allocation_status)::text = ANY ((ARRAY['HELD'::character varying, 'ACTIVE'::character varying])::text[])));

--
-- Name: gates gates_pkey; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.gates
    ADD CONSTRAINT gates_pkey PRIMARY KEY (gate_id);

--
-- Name: lanes lanes_pkey; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.lanes
    ADD CONSTRAINT lanes_pkey PRIMARY KEY (lane_id);

--
-- Name: parking_events parking_events_pkey; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_events
    ADD CONSTRAINT parking_events_pkey PRIMARY KEY (parking_event_id);

--
-- Name: parking_layout_elements parking_layout_elements_pkey; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_layout_elements
    ADD CONSTRAINT parking_layout_elements_pkey PRIMARY KEY (layout_element_id);

--
-- Name: parking_layout_versions parking_layout_versions_pkey; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_layout_versions
    ADD CONSTRAINT parking_layout_versions_pkey PRIMARY KEY (layout_version_id);

--
-- Name: parking_levels parking_levels_pkey; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_levels
    ADD CONSTRAINT parking_levels_pkey PRIMARY KEY (parking_level_id);

--
-- Name: parking_lot_reviews parking_lot_reviews_pkey; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_lot_reviews
    ADD CONSTRAINT parking_lot_reviews_pkey PRIMARY KEY (review_id);

--
-- Name: parking_lots parking_lots_pkey; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_lots
    ADD CONSTRAINT parking_lots_pkey PRIMARY KEY (parking_lot_id);

--
-- Name: parking_session_prepayments parking_session_prepayments_invoice_id_key; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_session_prepayments
    ADD CONSTRAINT parking_session_prepayments_invoice_id_key UNIQUE (invoice_id);

--
-- Name: parking_session_prepayments parking_session_prepayments_pkey; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_session_prepayments
    ADD CONSTRAINT parking_session_prepayments_pkey PRIMARY KEY (prepayment_id);

--
-- Name: parking_sessions parking_sessions_pkey; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_sessions
    ADD CONSTRAINT parking_sessions_pkey PRIMARY KEY (parking_session_id);

--
-- Name: parking_space_allocations parking_space_allocations_pkey; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_space_allocations
    ADD CONSTRAINT parking_space_allocations_pkey PRIMARY KEY (allocation_id);

--
-- Name: parking_space_layout_items parking_space_layout_items_pkey; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_space_layout_items
    ADD CONSTRAINT parking_space_layout_items_pkey PRIMARY KEY (layout_item_id);

--
-- Name: parking_spaces parking_spaces_pkey; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_spaces
    ADD CONSTRAINT parking_spaces_pkey PRIMARY KEY (parking_space_id);

--
-- Name: subscription_capacity_allocations subscription_capacity_allocations_pkey; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.subscription_capacity_allocations
    ADD CONSTRAINT subscription_capacity_allocations_pkey PRIMARY KEY (allocation_id);

--
-- Name: gates uq_gates_zone_code; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.gates
    ADD CONSTRAINT uq_gates_zone_code UNIQUE (zone_id, code);

--
-- Name: lanes uq_lanes_gate_code; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.lanes
    ADD CONSTRAINT uq_lanes_gate_code UNIQUE (gate_id, code);

--
-- Name: parking_layout_versions uq_parking_layout_versions_zone_version; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_layout_versions
    ADD CONSTRAINT uq_parking_layout_versions_zone_version UNIQUE (zone_id, version);

--
-- Name: parking_levels uq_parking_levels_lot_code; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_levels
    ADD CONSTRAINT uq_parking_levels_lot_code UNIQUE (parking_lot_id, code);

--
-- Name: parking_lot_reviews uq_parking_lot_reviews_customer_lot; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_lot_reviews
    ADD CONSTRAINT uq_parking_lot_reviews_customer_lot UNIQUE (customer_id, parking_lot_id);

--
-- Name: parking_lots uq_parking_lots_organization_code; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_lots
    ADD CONSTRAINT uq_parking_lots_organization_code UNIQUE (organization_id, code);

--
-- Name: parking_lots uq_parking_lots_organization_id; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_lots
    ADD CONSTRAINT uq_parking_lots_organization_id UNIQUE (organization_id, parking_lot_id);

--
-- Name: parking_space_layout_items uq_parking_space_layout_items_version_space; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_space_layout_items
    ADD CONSTRAINT uq_parking_space_layout_items_version_space UNIQUE (layout_version_id, parking_space_id);

--
-- Name: parking_spaces uq_parking_spaces_zone_code; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_spaces
    ADD CONSTRAINT uq_parking_spaces_zone_code UNIQUE (zone_id, code);

--
-- Name: zones uq_zones_lot_code; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.zones
    ADD CONSTRAINT uq_zones_lot_code UNIQUE (parking_lot_id, code);

--
-- Name: zone_vehicle_types zone_vehicle_types_pkey; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.zone_vehicle_types
    ADD CONSTRAINT zone_vehicle_types_pkey PRIMARY KEY (zone_id, vehicle_type_id);

--
-- Name: zones zones_pkey; Type: CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.zones
    ADD CONSTRAINT zones_pkey PRIMARY KEY (zone_id);

--
-- Name: customer_vehicles customer_vehicles_pkey; Type: CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.customer_vehicles
    ADD CONSTRAINT customer_vehicles_pkey PRIMARY KEY (customer_vehicle_id);

--
-- Name: customers customers_customer_code_key; Type: CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.customers
    ADD CONSTRAINT customers_customer_code_key UNIQUE (customer_code);

--
-- Name: customers customers_pkey; Type: CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.customers
    ADD CONSTRAINT customers_pkey PRIMARY KEY (customer_id);

--
-- Name: customers customers_user_profile_id_key; Type: CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.customers
    ADD CONSTRAINT customers_user_profile_id_key UNIQUE (user_profile_id);

--
-- Name: employee_parking_lot_assignments employee_parking_lot_assignments_pkey; Type: CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.employee_parking_lot_assignments
    ADD CONSTRAINT employee_parking_lot_assignments_pkey PRIMARY KEY (assignment_id);

--
-- Name: employees employees_employee_code_key; Type: CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.employees
    ADD CONSTRAINT employees_employee_code_key UNIQUE (employee_code);

--
-- Name: employees employees_pkey; Type: CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.employees
    ADD CONSTRAINT employees_pkey PRIMARY KEY (employee_id);

--
-- Name: employees employees_user_profile_id_key; Type: CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.employees
    ADD CONSTRAINT employees_user_profile_id_key UNIQUE (user_profile_id);

--
-- Name: employee_parking_lot_assignments ex_employee_lot_assignment_period; Type: CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.employee_parking_lot_assignments
    ADD CONSTRAINT ex_employee_lot_assignment_period EXCLUDE USING gist (employee_id WITH =, parking_lot_id WITH =, tstzrange(effective_from, COALESCE(effective_to, 'infinity'::timestamp with time zone), '[)'::text) WITH &&) WHERE (((status)::text = ANY ((ARRAY['SCHEDULED'::character varying, 'ACTIVE'::character varying])::text[])));

--
-- Name: customer_favorite_parking_lots pk_customer_favorite_parking_lots; Type: CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.customer_favorite_parking_lots
    ADD CONSTRAINT pk_customer_favorite_parking_lots PRIMARY KEY (customer_id, parking_lot_id);

--
-- Name: user_profile_avatars user_profile_avatars_pkey; Type: CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.user_profile_avatars
    ADD CONSTRAINT user_profile_avatars_pkey PRIMARY KEY (avatar_id);

--
-- Name: user_profiles user_profiles_identify_card_key; Type: CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.user_profiles
    ADD CONSTRAINT user_profiles_identify_card_key UNIQUE (identify_card);

--
-- Name: user_profiles user_profiles_phone_number_key; Type: CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.user_profiles
    ADD CONSTRAINT user_profiles_phone_number_key UNIQUE (phone_number);

--
-- Name: user_profiles user_profiles_pkey; Type: CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.user_profiles
    ADD CONSTRAINT user_profiles_pkey PRIMARY KEY (user_profile_id);

--
-- Name: administrative_dataset_metadata administrative_dataset_metadata_pkey; Type: CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.administrative_dataset_metadata
    ADD CONSTRAINT administrative_dataset_metadata_pkey PRIMARY KEY (dataset_key);

--
-- Name: administrative_units administrative_units_code_name_key; Type: CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.administrative_units
    ADD CONSTRAINT administrative_units_code_name_key UNIQUE (code_name);

--
-- Name: administrative_units administrative_units_pkey; Type: CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.administrative_units
    ADD CONSTRAINT administrative_units_pkey PRIMARY KEY (administrative_unit_id);

--
-- Name: gis_dataset_metadata gis_dataset_metadata_pkey; Type: CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.gis_dataset_metadata
    ADD CONSTRAINT gis_dataset_metadata_pkey PRIMARY KEY (dataset_key);

--
-- Name: gis_wards gis_wards_pkey; Type: CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.gis_wards
    ADD CONSTRAINT gis_wards_pkey PRIMARY KEY (ward_code);

--
-- Name: legacy_dataset_metadata legacy_dataset_metadata_pkey; Type: CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.legacy_dataset_metadata
    ADD CONSTRAINT legacy_dataset_metadata_pkey PRIMARY KEY (dataset_key);

--
-- Name: legacy_districts legacy_districts_pkey; Type: CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.legacy_districts
    ADD CONSTRAINT legacy_districts_pkey PRIMARY KEY (code);

--
-- Name: legacy_provinces legacy_provinces_code_name_key; Type: CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.legacy_provinces
    ADD CONSTRAINT legacy_provinces_code_name_key UNIQUE (code_name);

--
-- Name: legacy_provinces legacy_provinces_pkey; Type: CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.legacy_provinces
    ADD CONSTRAINT legacy_provinces_pkey PRIMARY KEY (code);

--
-- Name: legacy_ward_mappings legacy_ward_mappings_pkey; Type: CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.legacy_ward_mappings
    ADD CONSTRAINT legacy_ward_mappings_pkey PRIMARY KEY (legacy_ward_code, current_ward_code);

--
-- Name: legacy_wards legacy_wards_pkey; Type: CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.legacy_wards
    ADD CONSTRAINT legacy_wards_pkey PRIMARY KEY (code);

--
-- Name: provinces provinces_code_name_key; Type: CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.provinces
    ADD CONSTRAINT provinces_code_name_key UNIQUE (code_name);

--
-- Name: provinces provinces_pkey; Type: CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.provinces
    ADD CONSTRAINT provinces_pkey PRIMARY KEY (code);

--
-- Name: wards wards_pkey; Type: CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.wards
    ADD CONSTRAINT wards_pkey PRIMARY KEY (code);

--
-- Name: idx_cards_parking_lot_status; Type: INDEX; Schema: access_control; Owner: -
--

CREATE INDEX idx_cards_parking_lot_status ON access_control.cards USING btree (parking_lot_id, status);

--
-- Name: idx_cards_status; Type: INDEX; Schema: access_control; Owner: -
--

CREATE INDEX idx_cards_status ON access_control.cards USING btree (status);

--
-- Name: idx_cards_status_before_blocked; Type: INDEX; Schema: access_control; Owner: -
--

CREATE INDEX idx_cards_status_before_blocked ON access_control.cards USING btree (status, status_before_blocked);

--
-- Name: idx_lost_card_reports_card_status; Type: INDEX; Schema: access_control; Owner: -
--

CREATE INDEX idx_lost_card_reports_card_status ON access_control.lost_card_reports USING btree (card_id, status);

--
-- Name: idx_lost_card_reports_context_status; Type: INDEX; Schema: access_control; Owner: -
--

CREATE INDEX idx_lost_card_reports_context_status ON access_control.lost_card_reports USING btree (context, status);

--
-- Name: idx_lost_card_reports_parking_lot_status; Type: INDEX; Schema: access_control; Owner: -
--

CREATE INDEX idx_lost_card_reports_parking_lot_status ON access_control.lost_card_reports USING btree (parking_lot_id, status);

--
-- Name: idx_lost_card_reports_subscription; Type: INDEX; Schema: access_control; Owner: -
--

CREATE INDEX idx_lost_card_reports_subscription ON access_control.lost_card_reports USING btree (subscription_id);

--
-- Name: idx_subscription_renewals_scheduled; Type: INDEX; Schema: access_control; Owner: -
--

CREATE INDEX idx_subscription_renewals_scheduled ON access_control.subscription_renewals USING btree (status, effective_from);

--
-- Name: idx_subscriptions_account_deletion_request; Type: INDEX; Schema: access_control; Owner: -
--

CREATE INDEX idx_subscriptions_account_deletion_request ON access_control.subscriptions USING btree (account_deletion_request_id) WHERE (account_deletion_request_id IS NOT NULL);

--
-- Name: idx_subscriptions_card_status; Type: INDEX; Schema: access_control; Owner: -
--

CREATE INDEX idx_subscriptions_card_status ON access_control.subscriptions USING btree (card_id, status);

--
-- Name: idx_subscriptions_customer_effective_from; Type: INDEX; Schema: access_control; Owner: -
--

CREATE INDEX idx_subscriptions_customer_effective_from ON access_control.subscriptions USING btree (customer_id, effective_from DESC, subscription_id DESC);

--
-- Name: idx_subscriptions_customer_id; Type: INDEX; Schema: access_control; Owner: -
--

CREATE INDEX idx_subscriptions_customer_id ON access_control.subscriptions USING btree (customer_id);

--
-- Name: idx_subscriptions_customer_status; Type: INDEX; Schema: access_control; Owner: -
--

CREATE INDEX idx_subscriptions_customer_status ON access_control.subscriptions USING btree (customer_id, status);

--
-- Name: idx_subscriptions_customer_vehicle_status_period; Type: INDEX; Schema: access_control; Owner: -
--

CREATE INDEX idx_subscriptions_customer_vehicle_status_period ON access_control.subscriptions USING btree (customer_vehicle_id, status, effective_from, effective_to);

--
-- Name: idx_subscriptions_effective_period; Type: INDEX; Schema: access_control; Owner: -
--

CREATE INDEX idx_subscriptions_effective_period ON access_control.subscriptions USING btree (effective_from, effective_to);

--
-- Name: idx_subscriptions_parking_lot_status; Type: INDEX; Schema: access_control; Owner: -
--

CREATE INDEX idx_subscriptions_parking_lot_status ON access_control.subscriptions USING btree (parking_lot_id, status);

--
-- Name: idx_subscriptions_requested_effective; Type: INDEX; Schema: access_control; Owner: -
--

CREATE INDEX idx_subscriptions_requested_effective ON access_control.subscriptions USING btree (requested_effective_from, status);

--
-- Name: idx_subscriptions_space_selection_expiry; Type: INDEX; Schema: access_control; Owner: -
--

CREATE INDEX idx_subscriptions_space_selection_expiry ON access_control.subscriptions USING btree (space_selection_expires_at) WHERE ((space_selection_required = true) AND (space_selection_confirmed_at IS NULL));

--
-- Name: idx_subscriptions_vehicle_status; Type: INDEX; Schema: access_control; Owner: -
--

CREATE INDEX idx_subscriptions_vehicle_status ON access_control.subscriptions USING btree (customer_vehicle_id, status);

--
-- Name: uq_subscription_renewals_idempotency; Type: INDEX; Schema: access_control; Owner: -
--

CREATE UNIQUE INDEX uq_subscription_renewals_idempotency ON access_control.subscription_renewals USING btree (subscription_id, idempotency_key) WHERE (idempotency_key IS NOT NULL);

--
-- Name: uq_subscription_renewals_live; Type: INDEX; Schema: access_control; Owner: -
--

CREATE UNIQUE INDEX uq_subscription_renewals_live ON access_control.subscription_renewals USING btree (subscription_id) WHERE ((status)::text = 'PENDING_PAYMENT'::text);

--
-- Name: uq_subscriptions_customer_idempotency; Type: INDEX; Schema: access_control; Owner: -
--

CREATE UNIQUE INDEX uq_subscriptions_customer_idempotency ON access_control.subscriptions USING btree (customer_id, idempotency_key) WHERE (idempotency_key IS NOT NULL);

--
-- Name: uq_subscriptions_qr_access_token; Type: INDEX; Schema: access_control; Owner: -
--

CREATE UNIQUE INDEX uq_subscriptions_qr_access_token ON access_control.subscriptions USING btree (qr_access_token) WHERE (qr_access_token IS NOT NULL);

--
-- Name: ux_lost_card_reports_open_parking_session; Type: INDEX; Schema: access_control; Owner: -
--

CREATE UNIQUE INDEX ux_lost_card_reports_open_parking_session ON access_control.lost_card_reports USING btree (parking_session_id) WHERE ((parking_session_id IS NOT NULL) AND ((status)::text = 'OPEN'::text));

--
-- Name: idx_ai_message_citations_message; Type: INDEX; Schema: ai; Owner: -
--

CREATE INDEX idx_ai_message_citations_message ON ai.ai_message_citations USING btree (message_id);

--
-- Name: idx_ai_message_citations_retrieval_audit; Type: INDEX; Schema: ai; Owner: -
--

CREATE INDEX idx_ai_message_citations_retrieval_audit ON ai.ai_message_citations USING btree (retrieval_audit_id);

--
-- Name: idx_ai_model_config_lookup; Type: INDEX; Schema: ai; Owner: -
--

CREATE INDEX idx_ai_model_config_lookup ON ai.ai_model_configurations USING btree (use_case, provider, status, priority, created_at);

--
-- Name: idx_ai_retrieval_audit_results_audit; Type: INDEX; Schema: ai; Owner: -
--

CREATE INDEX idx_ai_retrieval_audit_results_audit ON ai.ai_retrieval_audit_results USING btree (retrieval_audit_id);

--
-- Name: idx_ai_runs_conversation_created; Type: INDEX; Schema: ai; Owner: -
--

CREATE INDEX idx_ai_runs_conversation_created ON ai.ai_runs USING btree (conversation_id, created_at DESC);

--
-- Name: idx_ai_tool_calls_pending_confirmation; Type: INDEX; Schema: ai; Owner: -
--

CREATE INDEX idx_ai_tool_calls_pending_confirmation ON ai.ai_tool_calls USING btree (requested_by, status, expires_at);

--
-- Name: idx_ai_tool_calls_run; Type: INDEX; Schema: ai; Owner: -
--

CREATE INDEX idx_ai_tool_calls_run ON ai.ai_tool_calls USING btree (run_id, created_at);

--
-- Name: idx_assistant_jobs_due; Type: INDEX; Schema: ai; Owner: -
--

CREATE INDEX idx_assistant_jobs_due ON ai.assistant_jobs USING btree (status, next_attempt_at, created_at);

--
-- Name: idx_assistant_jobs_expired_processing; Type: INDEX; Schema: ai; Owner: -
--

CREATE INDEX idx_assistant_jobs_expired_processing ON ai.assistant_jobs USING btree (lock_expires_at, created_at) WHERE ((status)::text = 'PROCESSING'::text);

--
-- Name: idx_knowledge_chunks_ready_scope; Type: INDEX; Schema: ai; Owner: -
--

CREATE INDEX idx_knowledge_chunks_ready_scope ON ai.knowledge_chunks USING btree (status, access_scope, tenant_id, document_id);

--
-- Name: idx_knowledge_chunks_search; Type: INDEX; Schema: ai; Owner: -
--

CREATE INDEX idx_knowledge_chunks_search ON ai.knowledge_chunks USING gin (search_vector);

--
-- Name: idx_knowledge_chunks_search_unaccent; Type: INDEX; Schema: ai; Owner: -
--

CREATE INDEX idx_knowledge_chunks_search_unaccent ON ai.knowledge_chunks USING gin (search_vector_unaccent);

--
-- Name: idx_knowledge_documents_list; Type: INDEX; Schema: ai; Owner: -
--

CREATE INDEX idx_knowledge_documents_list ON ai.knowledge_documents USING btree (source_id, status, created_at DESC);

--
-- Name: idx_knowledge_embeddings_hnsw_cosine; Type: INDEX; Schema: ai; Owner: -
--

CREATE INDEX idx_knowledge_embeddings_hnsw_cosine ON ai.knowledge_embeddings USING hnsw (embedding public.vector_cosine_ops);

--
-- Name: idx_knowledge_embeddings_index_version; Type: INDEX; Schema: ai; Owner: -
--

CREATE INDEX idx_knowledge_embeddings_index_version ON ai.knowledge_embeddings USING btree (index_version_id);

--
-- Name: idx_knowledge_index_versions_lookup; Type: INDEX; Schema: ai; Owner: -
--

CREATE INDEX idx_knowledge_index_versions_lookup ON ai.knowledge_index_versions USING btree (status, created_at);

--
-- Name: idx_knowledge_ingestion_job_events_job; Type: INDEX; Schema: ai; Owner: -
--

CREATE INDEX idx_knowledge_ingestion_job_events_job ON ai.knowledge_ingestion_job_events USING btree (ingestion_job_id, created_at);

--
-- Name: idx_knowledge_ingestion_jobs_document; Type: INDEX; Schema: ai; Owner: -
--

CREATE INDEX idx_knowledge_ingestion_jobs_document ON ai.knowledge_ingestion_jobs USING btree (document_id, created_at DESC);

--
-- Name: idx_knowledge_ingestion_jobs_due; Type: INDEX; Schema: ai; Owner: -
--

CREATE INDEX idx_knowledge_ingestion_jobs_due ON ai.knowledge_ingestion_jobs USING btree (status, next_attempt_at, lock_expires_at, created_at);

--
-- Name: idx_knowledge_staged_chunk_created; Type: INDEX; Schema: ai; Owner: -
--

CREATE INDEX idx_knowledge_staged_chunk_created ON ai.knowledge_staged_embeddings USING btree (chunk_id, created_at DESC);

--
-- Name: uq_ai_message_citations_message_chunk; Type: INDEX; Schema: ai; Owner: -
--

CREATE UNIQUE INDEX uq_ai_message_citations_message_chunk ON ai.ai_message_citations USING btree (message_id, chunk_id);

--
-- Name: uq_ai_message_citations_message_label; Type: INDEX; Schema: ai; Owner: -
--

CREATE UNIQUE INDEX uq_ai_message_citations_message_label ON ai.ai_message_citations USING btree (message_id, label);

--
-- Name: uq_ai_model_warnings_open; Type: INDEX; Schema: ai; Owner: -
--

CREATE UNIQUE INDEX uq_ai_model_warnings_open ON ai.ai_model_warnings USING btree (provider, COALESCE(model_id, ''::character varying), COALESCE(configuration_id, '00000000-0000-0000-0000-000000000000'::uuid), warning_code) WHERE ((status)::text = ANY ((ARRAY['OPEN'::character varying, 'ACKNOWLEDGED'::character varying])::text[]));

--
-- Name: uq_ai_runs_success_input_message; Type: INDEX; Schema: ai; Owner: -
--

CREATE UNIQUE INDEX uq_ai_runs_success_input_message ON ai.ai_runs USING btree (input_message_id) WHERE ((status)::text = 'SUCCEEDED'::text);

--
-- Name: uq_ai_tool_calls_idempotency; Type: INDEX; Schema: ai; Owner: -
--

CREATE UNIQUE INDEX uq_ai_tool_calls_idempotency ON ai.ai_tool_calls USING btree (idempotency_key) WHERE (idempotency_key IS NOT NULL);

--
-- Name: uq_assistant_jobs_input_message; Type: INDEX; Schema: ai; Owner: -
--

CREATE UNIQUE INDEX uq_assistant_jobs_input_message ON ai.assistant_jobs USING btree (input_message_id);

--
-- Name: uq_knowledge_chunks_document_version_index; Type: INDEX; Schema: ai; Owner: -
--

CREATE UNIQUE INDEX uq_knowledge_chunks_document_version_index ON ai.knowledge_chunks USING btree (document_id, document_version, chunk_index);

--
-- Name: uq_knowledge_documents_logical_version; Type: INDEX; Schema: ai; Owner: -
--

CREATE UNIQUE INDEX uq_knowledge_documents_logical_version ON ai.knowledge_documents USING btree (document_key, document_version);

--
-- Name: uq_knowledge_documents_source_checksum_version; Type: INDEX; Schema: ai; Owner: -
--

CREATE UNIQUE INDEX uq_knowledge_documents_source_checksum_version ON ai.knowledge_documents USING btree (source_id, checksum_sha256, document_version) WHERE (checksum_sha256 IS NOT NULL);

--
-- Name: uq_knowledge_embeddings_chunk_index; Type: INDEX; Schema: ai; Owner: -
--

CREATE UNIQUE INDEX uq_knowledge_embeddings_chunk_index ON ai.knowledge_embeddings USING btree (chunk_id, index_version_id);

--
-- Name: uq_knowledge_index_versions_single_active; Type: INDEX; Schema: ai; Owner: -
--

CREATE UNIQUE INDEX uq_knowledge_index_versions_single_active ON ai.knowledge_index_versions USING btree (provider) WHERE ((status)::text = 'ACTIVE'::text);

--
-- Name: uq_knowledge_index_versions_single_pending; Type: INDEX; Schema: ai; Owner: -
--

CREATE UNIQUE INDEX uq_knowledge_index_versions_single_pending ON ai.knowledge_index_versions USING btree ((1)) WHERE ((status)::text = ANY ((ARRAY['DRAFT'::character varying, 'BUILDING'::character varying])::text[]));

--
-- Name: uq_knowledge_ingestion_jobs_idempotency; Type: INDEX; Schema: ai; Owner: -
--

CREATE UNIQUE INDEX uq_knowledge_ingestion_jobs_idempotency ON ai.knowledge_ingestion_jobs USING btree (requested_by, idempotency_key) WHERE (idempotency_key IS NOT NULL);

--
-- Name: uq_knowledge_ingestion_jobs_open_document; Type: INDEX; Schema: ai; Owner: -
--

CREATE UNIQUE INDEX uq_knowledge_ingestion_jobs_open_document ON ai.knowledge_ingestion_jobs USING btree (document_id) WHERE ((status)::text = ANY ((ARRAY['PENDING'::character varying, 'PROCESSING'::character varying, 'RETRYING'::character varying, 'REVIEW'::character varying])::text[]));

--
-- Name: idx_audit_logs_target; Type: INDEX; Schema: audit; Owner: -
--

CREATE INDEX idx_audit_logs_target ON audit.audit_logs USING btree (target_schema, target_table, target_id);

--
-- Name: idx_deleted_identity_fingerprint_account; Type: INDEX; Schema: audit; Owner: -
--

CREATE INDEX idx_deleted_identity_fingerprint_account ON audit.deleted_identity_fingerprints USING btree (account_id, created_at DESC);

--
-- Name: idx_deleted_identity_fingerprint_lookup; Type: INDEX; Schema: audit; Owner: -
--

CREATE INDEX idx_deleted_identity_fingerprint_lookup ON audit.deleted_identity_fingerprints USING btree (identity_type, fingerprint, key_version);

--
-- Name: idx_billing_outbox_due; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_billing_outbox_due ON billing.outbox_events USING btree (status, next_retry_at, created_at) WHERE ((status)::text = ANY ((ARRAY['PENDING'::character varying, 'RETRY'::character varying, 'PROCESSING'::character varying])::text[]));

--
-- Name: idx_financial_transactions_reference; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_financial_transactions_reference ON billing.financial_transactions USING btree (reference_type, reference_id);

--
-- Name: idx_invoices_parking_lot_issued_at; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_invoices_parking_lot_issued_at ON billing.invoices USING btree (parking_lot_id, issued_at DESC);

--
-- Name: idx_invoices_status; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_invoices_status ON billing.invoices USING btree (status);

--
-- Name: idx_invoices_subscription_purpose_status; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_invoices_subscription_purpose_status ON billing.invoices USING btree (subscription_id, purpose, status);

--
-- Name: idx_ledger_entries_account; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_ledger_entries_account ON billing.ledger_entries USING btree (ledger_account_id);

--
-- Name: idx_ledger_entries_transaction; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_ledger_entries_transaction ON billing.ledger_entries USING btree (financial_transaction_id);

--
-- Name: idx_payments_invoice_id; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_payments_invoice_id ON billing.payments USING btree (invoice_id);

--
-- Name: idx_payments_sepay_monthly_usage; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_payments_sepay_monthly_usage ON billing.payments USING btree (status, paid_at, expires_at, created_at) WHERE ((payment_method)::text = 'SEPAY'::text);

--
-- Name: idx_payout_requests_org_status; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_payout_requests_org_status ON billing.payout_requests USING btree (organization_id, status);

--
-- Name: idx_platform_fee_assessment_lines_assessment; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_platform_fee_assessment_lines_assessment ON billing.platform_fee_assessment_lines USING btree (platform_fee_assessment_id);

--
-- Name: idx_platform_fee_assessments_invoice; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_platform_fee_assessments_invoice ON billing.platform_fee_assessments USING btree (invoice_id, created_at DESC);

--
-- Name: idx_platform_fee_assessments_organization; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_platform_fee_assessments_organization ON billing.platform_fee_assessments USING btree (organization_id, created_at DESC) WHERE (organization_id IS NOT NULL);

--
-- Name: idx_platform_fee_rule_versions_status_effective; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_platform_fee_rule_versions_status_effective ON billing.platform_fee_rule_versions USING btree (status, effective_from, effective_to);

--
-- Name: idx_platform_fee_rule_versions_type_status; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_platform_fee_rule_versions_type_status ON billing.platform_fee_rule_versions USING btree (platform_fee_type_id, status);

--
-- Name: idx_platform_fee_rule_versions_type_version; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_platform_fee_rule_versions_type_version ON billing.platform_fee_rule_versions USING btree (platform_fee_type_id, version);

--
-- Name: idx_platform_fee_types_scope_transaction_status; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_platform_fee_types_scope_transaction_status ON billing.platform_fee_types USING btree (scope_type, transaction_type, status);

--
-- Name: idx_platform_fee_types_status; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_platform_fee_types_status ON billing.platform_fee_types USING btree (status);

--
-- Name: idx_platform_fee_types_transaction_status; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_platform_fee_types_transaction_status ON billing.platform_fee_types USING btree (transaction_type, status);

--
-- Name: idx_revenue_allocation_reversals_allocation; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_revenue_allocation_reversals_allocation ON billing.revenue_allocation_reversals USING btree (revenue_allocation_id, created_at);

--
-- Name: idx_revenue_allocations_available; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_revenue_allocations_available ON billing.revenue_allocations USING btree (status, available_at) WHERE (settled_at IS NULL);

--
-- Name: idx_revenue_allocations_org; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_revenue_allocations_org ON billing.revenue_allocations USING btree (organization_id, status);

--
-- Name: idx_voucher_redemptions_customer_voucher; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_voucher_redemptions_customer_voucher ON billing.voucher_redemptions USING btree (customer_id, voucher_id, status);

--
-- Name: idx_voucher_redemptions_subscription; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_voucher_redemptions_subscription ON billing.voucher_redemptions USING btree (subscription_id, status);

--
-- Name: idx_voucher_redemptions_voucher_status; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_voucher_redemptions_voucher_status ON billing.voucher_redemptions USING btree (voucher_id, status);

--
-- Name: idx_wallet_adjustments_wallet_status; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_wallet_adjustments_wallet_status ON billing.wallet_adjustments USING btree (wallet_id, status);

--
-- Name: idx_wallet_topup_orders_provider_no; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_wallet_topup_orders_provider_no ON billing.wallet_topup_orders USING btree (provider_transaction_no) WHERE (provider_transaction_no IS NOT NULL);

--
-- Name: idx_wallet_topup_orders_status_expires; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_wallet_topup_orders_status_expires ON billing.wallet_topup_orders USING btree (status, expires_at);

--
-- Name: idx_wallet_topup_orders_wallet_status; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_wallet_topup_orders_wallet_status ON billing.wallet_topup_orders USING btree (wallet_id, status);

--
-- Name: idx_wallets_customer; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_wallets_customer ON billing.wallets USING btree (customer_id) WHERE (customer_id IS NOT NULL);

--
-- Name: idx_wallets_organization; Type: INDEX; Schema: billing; Owner: -
--

CREATE INDEX idx_wallets_organization ON billing.wallets USING btree (organization_id) WHERE (organization_id IS NOT NULL);

--
-- Name: uq_payments_idempotency_key; Type: INDEX; Schema: billing; Owner: -
--

CREATE UNIQUE INDEX uq_payments_idempotency_key ON billing.payments USING btree (idempotency_key) WHERE (idempotency_key IS NOT NULL);

--
-- Name: uq_payments_sepay_provider_transaction; Type: INDEX; Schema: billing; Owner: -
--

CREATE UNIQUE INDEX uq_payments_sepay_provider_transaction ON billing.payments USING btree (provider_transaction_no) WHERE (((payment_method)::text = 'SEPAY'::text) AND (provider_transaction_no IS NOT NULL));

--
-- Name: uq_payments_transaction_ref; Type: INDEX; Schema: billing; Owner: -
--

CREATE UNIQUE INDEX uq_payments_transaction_ref ON billing.payments USING btree (transaction_ref) WHERE (transaction_ref IS NOT NULL);

--
-- Name: uq_wallets_customer_currency_purpose; Type: INDEX; Schema: billing; Owner: -
--

CREATE UNIQUE INDEX uq_wallets_customer_currency_purpose ON billing.wallets USING btree (customer_id, currency, wallet_purpose) WHERE ((owner_type)::text = 'CUSTOMER'::text);

--
-- Name: uq_wallets_organization_currency_purpose; Type: INDEX; Schema: billing; Owner: -
--

CREATE UNIQUE INDEX uq_wallets_organization_currency_purpose ON billing.wallets USING btree (organization_id, currency, wallet_purpose) WHERE ((owner_type)::text = 'ORGANIZATION'::text);

--
-- Name: uq_wallets_platform_currency_purpose; Type: INDEX; Schema: billing; Owner: -
--

CREATE UNIQUE INDEX uq_wallets_platform_currency_purpose ON billing.wallets USING btree (currency, wallet_purpose) WHERE ((owner_type)::text = 'PLATFORM'::text);

--
-- Name: idx_price_plans_organization; Type: INDEX; Schema: catalog; Owner: -
--

CREATE INDEX idx_price_plans_organization ON catalog.price_plans USING btree (organization_id);

--
-- Name: idx_price_rules_lot_active_lookup; Type: INDEX; Schema: catalog; Owner: -
--

CREATE INDEX idx_price_rules_lot_active_lookup ON catalog.price_rules USING btree (parking_lot_id, vehicle_type_id, ticket_type_id, is_active);

--
-- Name: idx_price_rules_organization; Type: INDEX; Schema: catalog; Owner: -
--

CREATE INDEX idx_price_rules_organization ON catalog.price_rules USING btree (organization_id);

--
-- Name: idx_price_rules_parking_lot; Type: INDEX; Schema: catalog; Owner: -
--

CREATE INDEX idx_price_rules_parking_lot ON catalog.price_rules USING btree (parking_lot_id);

--
-- Name: idx_ticket_types_organization; Type: INDEX; Schema: catalog; Owner: -
--

CREATE INDEX idx_ticket_types_organization ON catalog.ticket_types USING btree (organization_id);

--
-- Name: idx_vehicle_types_org_canonical; Type: INDEX; Schema: catalog; Owner: -
--

CREATE INDEX idx_vehicle_types_org_canonical ON catalog.vehicle_types USING btree (organization_id, canonical_vehicle_type_id);

--
-- Name: idx_vehicle_types_organization; Type: INDEX; Schema: catalog; Owner: -
--

CREATE INDEX idx_vehicle_types_organization ON catalog.vehicle_types USING btree (organization_id);

--
-- Name: idx_voucher_terms_voucher; Type: INDEX; Schema: catalog; Owner: -
--

CREATE INDEX idx_voucher_terms_voucher ON catalog.voucher_financial_terms USING btree (voucher_id, status);

--
-- Name: idx_vouchers_organization; Type: INDEX; Schema: catalog; Owner: -
--

CREATE INDEX idx_vouchers_organization ON catalog.vouchers USING btree (organization_id) WHERE (organization_id IS NOT NULL);

--
-- Name: idx_vouchers_parking_lot; Type: INDEX; Schema: catalog; Owner: -
--

CREATE INDEX idx_vouchers_parking_lot ON catalog.vouchers USING btree (parking_lot_id) WHERE (parking_lot_id IS NOT NULL);

--
-- Name: idx_vouchers_scope_type; Type: INDEX; Schema: catalog; Owner: -
--

CREATE INDEX idx_vouchers_scope_type ON catalog.vouchers USING btree (scope_type);

--
-- Name: idx_vouchers_status_period; Type: INDEX; Schema: catalog; Owner: -
--

CREATE INDEX idx_vouchers_status_period ON catalog.vouchers USING btree (status, valid_from, valid_to);

--
-- Name: uq_price_plans_seed_source; Type: INDEX; Schema: catalog; Owner: -
--

CREATE UNIQUE INDEX uq_price_plans_seed_source ON catalog.price_plans USING btree (organization_id, source_catalog_id);

--
-- Name: uq_price_rules_lot_seed_source; Type: INDEX; Schema: catalog; Owner: -
--

CREATE UNIQUE INDEX uq_price_rules_lot_seed_source ON catalog.price_rules USING btree (parking_lot_id, source_catalog_id) WHERE ((parking_lot_id IS NOT NULL) AND (source_catalog_id IS NOT NULL));

--
-- Name: uq_ticket_types_org_active_code; Type: INDEX; Schema: catalog; Owner: -
--

CREATE UNIQUE INDEX uq_ticket_types_org_active_code ON catalog.ticket_types USING btree (organization_id, code) WHERE ((status)::text = 'ACTIVE'::text);

--
-- Name: uq_ticket_types_seed_source; Type: INDEX; Schema: catalog; Owner: -
--

CREATE UNIQUE INDEX uq_ticket_types_seed_source ON catalog.ticket_types USING btree (organization_id, source_catalog_id);

--
-- Name: uq_vehicle_types_seed_source; Type: INDEX; Schema: catalog; Owner: -
--

CREATE UNIQUE INDEX uq_vehicle_types_seed_source ON catalog.vehicle_types USING btree (organization_id, source_catalog_id);

--
-- Name: uq_vouchers_code_ci; Type: INDEX; Schema: catalog; Owner: -
--

CREATE UNIQUE INDEX uq_vouchers_code_ci ON catalog.vouchers USING btree (upper((code)::text));

--
-- Name: idx_account_deletion_account; Type: INDEX; Schema: iam; Owner: -
--

CREATE INDEX idx_account_deletion_account ON iam.account_deletion_requests USING btree (account_id, requested_at DESC);

--
-- Name: idx_account_deletion_cleanup_due; Type: INDEX; Schema: iam; Owner: -
--

CREATE INDEX idx_account_deletion_cleanup_due ON iam.account_deletion_cleanup_items USING btree (status, scheduled_at, next_retry_at);

--
-- Name: idx_account_deletion_due; Type: INDEX; Schema: iam; Owner: -
--

CREATE INDEX idx_account_deletion_due ON iam.account_deletion_requests USING btree (status, scheduled_deletion_at, next_retry_at);

--
-- Name: idx_account_deletion_scope_request; Type: INDEX; Schema: iam; Owner: -
--

CREATE INDEX idx_account_deletion_scope_request ON iam.account_deletion_organization_scopes USING btree (request_id, closure_status);

--
-- Name: idx_accounts_role_id; Type: INDEX; Schema: iam; Owner: -
--

CREATE INDEX idx_accounts_role_id ON iam.accounts USING btree (role_id);

--
-- Name: idx_accounts_status; Type: INDEX; Schema: iam; Owner: -
--

CREATE INDEX idx_accounts_status ON iam.accounts USING btree (status);

--
-- Name: idx_management_assignment_lot_effective; Type: INDEX; Schema: iam; Owner: -
--

CREATE INDEX idx_management_assignment_lot_effective ON iam.parking_lot_management_assignments USING btree (parking_lot_id, status, effective_from, effective_to);

--
-- Name: idx_management_assignment_manager_effective; Type: INDEX; Schema: iam; Owner: -
--

CREATE INDEX idx_management_assignment_manager_effective ON iam.parking_lot_management_assignments USING btree (manager_account_id, status, effective_from, effective_to);

--
-- Name: idx_management_assignment_org_lot; Type: INDEX; Schema: iam; Owner: -
--

CREATE INDEX idx_management_assignment_org_lot ON iam.parking_lot_management_assignments USING btree (organization_id, parking_lot_id);

--
-- Name: idx_member_parking_lot_scopes_parking_lot; Type: INDEX; Schema: iam; Owner: -
--

CREATE INDEX idx_member_parking_lot_scopes_parking_lot ON iam.member_parking_lot_scopes USING btree (parking_lot_id);

--
-- Name: idx_organization_memberships_account_status; Type: INDEX; Schema: iam; Owner: -
--

CREATE INDEX idx_organization_memberships_account_status ON iam.organization_memberships USING btree (account_id, status);

--
-- Name: idx_organizations_district_code; Type: INDEX; Schema: iam; Owner: -
--

CREATE INDEX idx_organizations_district_code ON iam.organizations USING btree (district_code);

--
-- Name: idx_organizations_province_code; Type: INDEX; Schema: iam; Owner: -
--

CREATE INDEX idx_organizations_province_code ON iam.organizations USING btree (province_code);

--
-- Name: idx_organizations_ward_code; Type: INDEX; Schema: iam; Owner: -
--

CREATE INDEX idx_organizations_ward_code ON iam.organizations USING btree (ward_code);

--
-- Name: idx_role_permissions_role_id; Type: INDEX; Schema: iam; Owner: -
--

CREATE INDEX idx_role_permissions_role_id ON iam.role_permissions USING btree (role_id);

--
-- Name: uq_account_deletion_active_organization_scope; Type: INDEX; Schema: iam; Owner: -
--

CREATE UNIQUE INDEX uq_account_deletion_active_organization_scope ON iam.account_deletion_organization_scopes USING btree (organization_id) WHERE ((closure_status)::text = ANY ((ARRAY['GRACE_PERIOD'::character varying, 'PROCESSING'::character varying])::text[]));

--
-- Name: uq_account_deletion_active_request; Type: INDEX; Schema: iam; Owner: -
--

CREATE UNIQUE INDEX uq_account_deletion_active_request ON iam.account_deletion_requests USING btree (account_id) WHERE ((status)::text = ANY ((ARRAY['GRACE_PERIOD'::character varying, 'PROCESSING'::character varying, 'RETRY'::character varying, 'REVIEW_REQUIRED'::character varying])::text[]));

--
-- Name: idx_broadcast_announcements_active_window; Type: INDEX; Schema: notification; Owner: -
--

CREATE INDEX idx_broadcast_announcements_active_window ON notification.broadcast_announcements USING btree (enabled, start_at, end_at);

--
-- Name: idx_broadcast_announcements_related; Type: INDEX; Schema: notification; Owner: -
--

CREATE INDEX idx_broadcast_announcements_related ON notification.broadcast_announcements USING btree (related_schema, related_table, related_id);

--
-- Name: idx_broadcast_announcements_status_created; Type: INDEX; Schema: notification; Owner: -
--

CREATE INDEX idx_broadcast_announcements_status_created ON notification.broadcast_announcements USING btree (status, created_at DESC);

--
-- Name: idx_broadcast_announcements_ticker_order; Type: INDEX; Schema: notification; Owner: -
--

CREATE INDEX idx_broadcast_announcements_ticker_order ON notification.broadcast_announcements USING btree (status, enabled, display_order, start_at, published_at);

--
-- Name: idx_notifications_account_id; Type: INDEX; Schema: notification; Owner: -
--

CREATE INDEX idx_notifications_account_id ON notification.notifications USING btree (account_id);

--
-- Name: idx_notifications_account_type_created; Type: INDEX; Schema: notification; Owner: -
--

CREATE INDEX idx_notifications_account_type_created ON notification.notifications USING btree (account_id, notification_type, created_at DESC);

--
-- Name: idx_notifications_broadcast_id; Type: INDEX; Schema: notification; Owner: -
--

CREATE INDEX idx_notifications_broadcast_id ON notification.notifications USING btree (broadcast_id);

--
-- Name: idx_notifications_realtime_pending; Type: INDEX; Schema: notification; Owner: -
--

CREATE INDEX idx_notifications_realtime_pending ON notification.notifications USING btree (account_id, created_at) WHERE (((channel)::text = 'WEB'::text) AND ((status)::text = 'SENT'::text) AND (read_at IS NULL) AND (realtime_delivered_at IS NULL));

--
-- Name: idx_user_guide_journey_step_config_linked; Type: INDEX; Schema: notification; Owner: -
--

CREATE INDEX idx_user_guide_journey_step_config_linked ON notification.user_guide_journey_step_configs USING btree (linked_guide_id);

--
-- Name: idx_user_guide_journey_step_config_version; Type: INDEX; Schema: notification; Owner: -
--

CREATE INDEX idx_user_guide_journey_step_config_version ON notification.user_guide_journey_step_configs USING btree (guide_version_id);

--
-- Name: idx_user_guide_user_states_guide_id; Type: INDEX; Schema: notification; Owner: -
--

CREATE INDEX idx_user_guide_user_states_guide_id ON notification.user_guide_user_states USING btree (guide_id);

--
-- Name: idx_user_guides_feature_id; Type: INDEX; Schema: notification; Owner: -
--

CREATE INDEX idx_user_guides_feature_id ON notification.user_guides USING btree (feature_id);

--
-- Name: uq_user_guide_audiences_version_permission; Type: INDEX; Schema: notification; Owner: -
--

CREATE UNIQUE INDEX uq_user_guide_audiences_version_permission ON notification.user_guide_audiences USING btree (guide_version_id, permission_id) WHERE ((target_type)::text = 'PERMISSION'::text);

--
-- Name: uq_user_guide_audiences_version_role; Type: INDEX; Schema: notification; Owner: -
--

CREATE UNIQUE INDEX uq_user_guide_audiences_version_role ON notification.user_guide_audiences USING btree (guide_version_id, role_id) WHERE ((target_type)::text = 'ROLE'::text);

--
-- Name: idx_approval_requests_request_type_status; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_approval_requests_request_type_status ON operations.approval_requests USING btree (request_type, status);

--
-- Name: idx_approval_requests_requester_latest; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_approval_requests_requester_latest ON operations.approval_requests USING btree (requested_by, request_type, target_schema, target_table, created_at DESC, approval_request_id DESC);

--
-- Name: idx_approval_requests_target_latest; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_approval_requests_target_latest ON operations.approval_requests USING btree (request_type, target_schema, target_table, target_id, created_at DESC, approval_request_id DESC);

--
-- Name: idx_approval_requests_target_lookup; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_approval_requests_target_lookup ON operations.approval_requests USING btree (target_schema, target_table, target_id);

--
-- Name: idx_chat_attachments_message; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_chat_attachments_message ON operations.chat_message_attachments USING btree (message_id);

--
-- Name: idx_chat_attachments_object_key; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_chat_attachments_object_key ON operations.chat_message_attachments USING btree (object_key);

--
-- Name: idx_chat_conversations_assigned_to_status; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_chat_conversations_assigned_to_status ON operations.chat_conversations USING btree (assigned_to, status);

--
-- Name: idx_chat_conversations_customer; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_chat_conversations_customer ON operations.chat_conversations USING btree (customer_id);

--
-- Name: idx_chat_conversations_last_message_at; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_chat_conversations_last_message_at ON operations.chat_conversations USING btree (last_message_at DESC, conversation_id DESC);

--
-- Name: idx_chat_conversations_organization_status; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_chat_conversations_organization_status ON operations.chat_conversations USING btree (organization_id, status);

--
-- Name: idx_chat_conversations_related; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_chat_conversations_related ON operations.chat_conversations USING btree (related_schema, related_table, related_id);

--
-- Name: idx_chat_conversations_support_ticket; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_chat_conversations_support_ticket ON operations.chat_conversations USING btree (support_ticket_id);

--
-- Name: idx_chat_members_account_status; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_chat_members_account_status ON operations.chat_conversation_members USING btree (account_id, status);

--
-- Name: idx_chat_members_conversation_account_status; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_chat_members_conversation_account_status ON operations.chat_conversation_members USING btree (conversation_id, account_id, status);

--
-- Name: idx_chat_members_conversation_status; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_chat_members_conversation_status ON operations.chat_conversation_members USING btree (conversation_id, status);

--
-- Name: idx_chat_messages_context_activity; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_chat_messages_context_activity ON operations.chat_messages USING btree (context_ticket_id, created_at DESC) WHERE (context_ticket_id IS NOT NULL);

--
-- Name: idx_chat_messages_context_ticket; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_chat_messages_context_ticket ON operations.chat_messages USING btree (context_ticket_id, created_at DESC) WHERE (deleted = false);

--
-- Name: idx_chat_messages_conversation_created_at; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_chat_messages_conversation_created_at ON operations.chat_messages USING btree (conversation_id, created_at DESC, message_id DESC);

--
-- Name: idx_chat_messages_related; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_chat_messages_related ON operations.chat_messages USING btree (related_schema, related_table, related_id);

--
-- Name: idx_chat_messages_sender_created_at; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_chat_messages_sender_created_at ON operations.chat_messages USING btree (sender_account_id, created_at DESC);

--
-- Name: idx_guest_support_contact_created; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_guest_support_contact_created ON operations.guest_support_requests USING btree (contact_hash, created_at DESC);

--
-- Name: idx_guest_support_ip_created; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_guest_support_ip_created ON operations.guest_support_requests USING btree (ip_hash, created_at DESC);

--
-- Name: idx_guest_support_retention; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_guest_support_retention ON operations.guest_support_requests USING btree (retention_expires_at);

--
-- Name: idx_guest_support_session_created; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_guest_support_session_created ON operations.guest_support_requests USING btree (session_hash, created_at DESC) WHERE (session_hash IS NOT NULL);

--
-- Name: idx_partner_registration_applicant_created; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_partner_registration_applicant_created ON operations.approval_requests USING btree (requested_by, created_at DESC) WHERE ((request_type)::text = 'PARTNER_REGISTRATION'::text);

--
-- Name: idx_roster_rules_effective_period; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_roster_rules_effective_period ON operations.employee_roster_rules USING btree (effective_from, effective_to);

--
-- Name: idx_roster_rules_employee_period; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_roster_rules_employee_period ON operations.employee_roster_rules USING btree (employee_id, effective_from, effective_to);

--
-- Name: idx_roster_rules_fixed_position; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_roster_rules_fixed_position ON operations.employee_roster_rules USING btree (parking_lot_id, preferred_shift_type, preferred_gate_id, status);

--
-- Name: idx_roster_rules_lot_status; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_roster_rules_lot_status ON operations.employee_roster_rules USING btree (parking_lot_id, status);

--
-- Name: idx_shift_assignment_employee_lot_assignment; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_shift_assignment_employee_lot_assignment ON operations.shift_assignments USING btree (employee_parking_lot_assignment_id);

--
-- Name: idx_shift_assignments_employee_status; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_shift_assignments_employee_status ON operations.shift_assignments USING btree (employee_id, status);

--
-- Name: idx_shift_assignments_gate_status; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_shift_assignments_gate_status ON operations.shift_assignments USING btree (gate_id, status);

--
-- Name: idx_shift_templates_lot_status; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_shift_templates_lot_status ON operations.shift_templates USING btree (parking_lot_id, status);

--
-- Name: idx_shift_templates_type_status; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_shift_templates_type_status ON operations.shift_templates USING btree (shift_type, status);

--
-- Name: idx_shifts_lot_date_status; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_shifts_lot_date_status ON operations.shifts USING btree (parking_lot_id, shift_date, status);

--
-- Name: idx_shifts_template; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_shifts_template ON operations.shifts USING btree (shift_template_id);

--
-- Name: idx_shifts_time_range; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_shifts_time_range ON operations.shifts USING btree (start_time, end_time);

--
-- Name: idx_support_ticket_categories_code; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_support_ticket_categories_code ON operations.support_ticket_categories USING btree (code);

--
-- Name: idx_support_ticket_categories_status; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_support_ticket_categories_status ON operations.support_ticket_categories USING btree (status);

--
-- Name: idx_support_ticket_category_permissions_permission; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_support_ticket_category_permissions_permission ON operations.support_ticket_category_permissions USING btree (permission_id, category_id);

--
-- Name: idx_support_ticket_conversation_links_active_conversation; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_support_ticket_conversation_links_active_conversation ON operations.support_ticket_conversation_links USING btree (conversation_id) WHERE ((status)::text = 'ACTIVE'::text);

--
-- Name: idx_support_ticket_conversation_links_conversation; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_support_ticket_conversation_links_conversation ON operations.support_ticket_conversation_links USING btree (conversation_id);

--
-- Name: idx_support_ticket_events_conversation_created; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_support_ticket_events_conversation_created ON operations.support_ticket_events USING btree (conversation_id, created_at DESC);

--
-- Name: idx_support_ticket_events_ticket_created; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_support_ticket_events_ticket_created ON operations.support_ticket_events USING btree (support_ticket_id, created_at DESC);

--
-- Name: idx_support_ticket_links_ticket_conversation; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_support_ticket_links_ticket_conversation ON operations.support_ticket_conversation_links USING btree (support_ticket_id, conversation_id, linked_at DESC);

--
-- Name: idx_support_tickets_assigned_status; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_support_tickets_assigned_status ON operations.support_tickets USING btree (assigned_to, status, created_at DESC);

--
-- Name: idx_support_tickets_assigned_to; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_support_tickets_assigned_to ON operations.support_tickets USING btree (assigned_to);

--
-- Name: idx_support_tickets_auto_close_due; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_support_tickets_auto_close_due ON operations.support_tickets USING btree (auto_close_at, support_ticket_id) WHERE ((status)::text = 'RESOLVED'::text);

--
-- Name: idx_support_tickets_category; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_support_tickets_category ON operations.support_tickets USING btree (category_id);

--
-- Name: idx_support_tickets_feature; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_support_tickets_feature ON operations.support_tickets USING btree (feature_code) WHERE (feature_code IS NOT NULL);

--
-- Name: idx_support_tickets_organization; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_support_tickets_organization ON operations.support_tickets USING btree (organization_id) WHERE (organization_id IS NOT NULL);

--
-- Name: idx_support_tickets_parking_lot; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_support_tickets_parking_lot ON operations.support_tickets USING btree (parking_lot_id) WHERE (parking_lot_id IS NOT NULL);

--
-- Name: idx_support_tickets_requester_created_at; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_support_tickets_requester_created_at ON operations.support_tickets USING btree (requester_account_id, created_at DESC, support_ticket_id DESC);

--
-- Name: idx_support_tickets_requester_role; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_support_tickets_requester_role ON operations.support_tickets USING btree (requester_role_code);

--
-- Name: idx_support_tickets_status; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_support_tickets_status ON operations.support_tickets USING btree (status);

--
-- Name: idx_support_tickets_status_created_at; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_support_tickets_status_created_at ON operations.support_tickets USING btree (status, created_at DESC);

--
-- Name: idx_work_queue_assignee_status; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_work_queue_assignee_status ON operations.parking_lot_work_queue USING btree (current_assignee, status);

--
-- Name: idx_work_queue_lot_status; Type: INDEX; Schema: operations; Owner: -
--

CREATE INDEX idx_work_queue_lot_status ON operations.parking_lot_work_queue USING btree (parking_lot_id, status, created_at);

--
-- Name: uq_approval_requests_pending_support_ticket_escalation; Type: INDEX; Schema: operations; Owner: -
--

CREATE UNIQUE INDEX uq_approval_requests_pending_support_ticket_escalation ON operations.approval_requests USING btree (target_id) WHERE (((request_type)::text = 'SUPPORT_TICKET_ESCALATION'::text) AND ((target_schema)::text = 'operations'::text) AND ((target_table)::text = 'support_tickets'::text) AND ((status)::text = 'PENDING'::text));

--
-- Name: uq_approval_requests_requester_idempotency; Type: INDEX; Schema: operations; Owner: -
--

CREATE UNIQUE INDEX uq_approval_requests_requester_idempotency ON operations.approval_requests USING btree (requested_by, request_type, idempotency_key) WHERE (idempotency_key IS NOT NULL);

--
-- Name: uq_chat_conversations_active_assistant_owner; Type: INDEX; Schema: operations; Owner: -
--

CREATE UNIQUE INDEX uq_chat_conversations_active_assistant_owner ON operations.chat_conversations USING btree (owner_account_id) WHERE (((conversation_type)::text = 'ASSISTANT_SUPPORT'::text) AND ((status)::text = 'ACTIVE'::text));

--
-- Name: uq_chat_conversations_active_support_ticket; Type: INDEX; Schema: operations; Owner: -
--

CREATE UNIQUE INDEX uq_chat_conversations_active_support_ticket ON operations.chat_conversations USING btree (support_ticket_id) WHERE ((support_ticket_id IS NOT NULL) AND ((conversation_type)::text = 'SUPPORT_TICKET'::text) AND ((status)::text = 'ACTIVE'::text));

--
-- Name: uq_chat_conversations_customer_staff_in_use; Type: INDEX; Schema: operations; Owner: -
--

CREATE UNIQUE INDEX uq_chat_conversations_customer_staff_in_use ON operations.chat_conversations USING btree (customer_id, assigned_to) WHERE (((conversation_type)::text = 'CUSTOMER_DIRECT'::text) AND ((status)::text <> 'CLOSED'::text) AND (customer_id IS NOT NULL) AND (assigned_to IS NOT NULL));

--
-- Name: uq_chat_messages_ai_reply_input; Type: INDEX; Schema: operations; Owner: -
--

CREATE UNIQUE INDEX uq_chat_messages_ai_reply_input ON operations.chat_messages USING btree (reply_to_message_id) WHERE (((message_type)::text = 'SYSTEM'::text) AND (sender_account_id IS NULL) AND ((related_schema)::text = 'ai'::text) AND ((related_table)::text = 'assistant_jobs'::text) AND (reply_to_message_id IS NOT NULL));

--
-- Name: uq_chat_messages_ai_reply_input_v2; Type: INDEX; Schema: operations; Owner: -
--

CREATE UNIQUE INDEX uq_chat_messages_ai_reply_input_v2 ON operations.chat_messages USING btree (reply_to_message_id) WHERE (((message_type)::text = 'ASSISTANT_TEXT'::text) AND ((related_schema)::text = 'ai'::text) AND ((related_table)::text = 'assistant_jobs'::text));

--
-- Name: uq_chat_messages_support_ticket_event; Type: INDEX; Schema: operations; Owner: -
--

CREATE UNIQUE INDEX uq_chat_messages_support_ticket_event ON operations.chat_messages USING btree (support_ticket_event_id) WHERE (support_ticket_event_id IS NOT NULL);

--
-- Name: uq_partner_registration_pending_applicant; Type: INDEX; Schema: operations; Owner: -
--

CREATE UNIQUE INDEX uq_partner_registration_pending_applicant ON operations.approval_requests USING btree (requested_by) WHERE (((request_type)::text = 'PARTNER_REGISTRATION'::text) AND ((status)::text = 'PENDING'::text) AND (requested_by IS NOT NULL));

--
-- Name: uq_partner_registration_pending_email; Type: INDEX; Schema: operations; Owner: -
--

CREATE UNIQUE INDEX uq_partner_registration_pending_email ON operations.approval_requests USING btree (lower((request_data ->> 'email'::text))) WHERE (((request_type)::text = 'PARTNER_REGISTRATION'::text) AND ((status)::text = 'PENDING'::text) AND (requested_by IS NOT NULL));

--
-- Name: uq_partner_registration_pending_organization_code; Type: INDEX; Schema: operations; Owner: -
--

CREATE UNIQUE INDEX uq_partner_registration_pending_organization_code ON operations.approval_requests USING btree (upper((request_data ->> 'organizationCode'::text))) WHERE (((request_type)::text = 'PARTNER_REGISTRATION'::text) AND ((status)::text = 'PENDING'::text) AND (requested_by IS NOT NULL));

--
-- Name: uq_shift_assignments_active_employee; Type: INDEX; Schema: operations; Owner: -
--

CREATE UNIQUE INDEX uq_shift_assignments_active_employee ON operations.shift_assignments USING btree (shift_id, employee_id) WHERE ((status)::text = 'ACTIVE'::text);

--
-- Name: uq_shift_assignments_active_gate; Type: INDEX; Schema: operations; Owner: -
--

CREATE UNIQUE INDEX uq_shift_assignments_active_gate ON operations.shift_assignments USING btree (shift_id, gate_id) WHERE ((status)::text = 'ACTIVE'::text);

--
-- Name: uq_shift_templates_active_lot_type; Type: INDEX; Schema: operations; Owner: -
--

CREATE UNIQUE INDEX uq_shift_templates_active_lot_type ON operations.shift_templates USING btree (parking_lot_id, shift_type) WHERE ((status)::text = 'ACTIVE'::text);

--
-- Name: uq_shifts_lot_date_type; Type: INDEX; Schema: operations; Owner: -
--

CREATE UNIQUE INDEX uq_shifts_lot_date_type ON operations.shifts USING btree (parking_lot_id, shift_date, shift_type);

--
-- Name: uq_support_ticket_categories_code; Type: INDEX; Schema: operations; Owner: -
--

CREATE UNIQUE INDEX uq_support_ticket_categories_code ON operations.support_ticket_categories USING btree (code);

--
-- Name: uq_support_ticket_conversation_links_active_ticket; Type: INDEX; Schema: operations; Owner: -
--

CREATE UNIQUE INDEX uq_support_ticket_conversation_links_active_ticket ON operations.support_ticket_conversation_links USING btree (support_ticket_id) WHERE ((status)::text = 'ACTIVE'::text);

--
-- Name: uq_support_tickets_requester_idempotency; Type: INDEX; Schema: operations; Owner: -
--

CREATE UNIQUE INDEX uq_support_tickets_requester_idempotency ON operations.support_tickets USING btree (requester_account_id, idempotency_key) WHERE (idempotency_key IS NOT NULL);

--
-- Name: idx_check_in_space_holds_expiry; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_check_in_space_holds_expiry ON parking.check_in_space_holds USING btree (status, expires_at);

--
-- Name: idx_check_in_space_holds_operator; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_check_in_space_holds_operator ON parking.check_in_space_holds USING btree (operator_account_id, status);

--
-- Name: idx_check_in_space_holds_zone_space; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_check_in_space_holds_zone_space ON parking.check_in_space_holds USING btree (zone_id, parking_space_id, status);

--
-- Name: idx_customer_reservations_plate_active; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_customer_reservations_plate_active ON parking.customer_reservations USING btree (parking_lot_id, license_plate, status);

--
-- Name: idx_customer_reservations_zone_active; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_customer_reservations_zone_active ON parking.customer_reservations USING btree (zone_id, status, payment_hold_expires_at, check_in_deadline);

--
-- Name: idx_gates_zone_status; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_gates_zone_status ON parking.gates USING btree (zone_id, status);

--
-- Name: idx_lanes_direction_status; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_lanes_direction_status ON parking.lanes USING btree (direction, status);

--
-- Name: idx_lanes_gate; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_lanes_gate ON parking.lanes USING btree (gate_id);

--
-- Name: idx_parking_events_session_id; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_events_session_id ON parking.parking_events USING btree (parking_session_id);

--
-- Name: idx_parking_layout_elements_version; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_layout_elements_version ON parking.parking_layout_elements USING btree (layout_version_id);

--
-- Name: idx_parking_layout_versions_status; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_layout_versions_status ON parking.parking_layout_versions USING btree (status);

--
-- Name: idx_parking_layout_versions_zone; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_layout_versions_zone ON parking.parking_layout_versions USING btree (zone_id);

--
-- Name: idx_parking_levels_parking_lot; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_levels_parking_lot ON parking.parking_levels USING btree (parking_lot_id);

--
-- Name: idx_parking_levels_status; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_levels_status ON parking.parking_levels USING btree (status);

--
-- Name: idx_parking_lot_reviews_lot_created; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_lot_reviews_lot_created ON parking.parking_lot_reviews USING btree (parking_lot_id, created_at DESC, review_id DESC);

--
-- Name: idx_parking_lot_reviews_lot_rating; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_lot_reviews_lot_rating ON parking.parking_lot_reviews USING btree (parking_lot_id, rating);

--
-- Name: idx_parking_lot_reviews_org_lot_created; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_lot_reviews_org_lot_created ON parking.parking_lot_reviews USING btree (organization_id, parking_lot_id, created_at DESC);

--
-- Name: idx_parking_lots_active_location_gist; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_lots_active_location_gist ON parking.parking_lots USING gist (location) WHERE ((location IS NOT NULL) AND ((status)::text = 'ACTIVE'::text));

--
-- Name: idx_parking_lots_current_ward_code; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_lots_current_ward_code ON parking.parking_lots USING btree (current_ward_code);

--
-- Name: idx_parking_lots_legacy_ward_code; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_lots_legacy_ward_code ON parking.parking_lots USING btree (legacy_ward_code);

--
-- Name: idx_parking_lots_organization_status; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_lots_organization_status ON parking.parking_lots USING btree (organization_id, status);

--
-- Name: idx_parking_lots_public_location_gist; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_lots_public_location_gist ON parking.parking_lots USING gist (location) WHERE ((location IS NOT NULL) AND ((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'SETUP'::character varying, 'MAINTENANCE'::character varying])::text[])));

--
-- Name: idx_parking_session_prepayments_paid; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_session_prepayments_paid ON parking.parking_session_prepayments USING btree (parking_session_id, status, paid_at);

--
-- Name: idx_parking_sessions_card_id; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_sessions_card_id ON parking.parking_sessions USING btree (card_id);

--
-- Name: idx_parking_sessions_card_status; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_sessions_card_status ON parking.parking_sessions USING btree (card_id, status);

--
-- Name: idx_parking_sessions_check_in_time; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_sessions_check_in_time ON parking.parking_sessions USING btree (check_in_time);

--
-- Name: idx_parking_sessions_license_plate_in_status; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_sessions_license_plate_in_status ON parking.parking_sessions USING btree (license_plate_in, status);

--
-- Name: idx_parking_sessions_lot_check_in; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_sessions_lot_check_in ON parking.parking_sessions USING btree (parking_lot_id, check_in_time DESC);

--
-- Name: idx_parking_sessions_space; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_sessions_space ON parking.parking_sessions USING btree (parking_space_id);

--
-- Name: idx_parking_sessions_status; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_sessions_status ON parking.parking_sessions USING btree (status);

--
-- Name: idx_parking_sessions_subscription; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_sessions_subscription ON parking.parking_sessions USING btree (subscription_id);

--
-- Name: idx_parking_sessions_zone_status; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_sessions_zone_status ON parking.parking_sessions USING btree (zone_id, status);

--
-- Name: idx_parking_space_allocations_dates; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_space_allocations_dates ON parking.parking_space_allocations USING btree (effective_from, effective_to);

--
-- Name: idx_parking_space_allocations_space; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_space_allocations_space ON parking.parking_space_allocations USING btree (parking_space_id);

--
-- Name: idx_parking_space_allocations_status; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_space_allocations_status ON parking.parking_space_allocations USING btree (allocation_status);

--
-- Name: idx_parking_space_allocations_subscription; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_space_allocations_subscription ON parking.parking_space_allocations USING btree (subscription_id);

--
-- Name: idx_parking_space_layout_items_space; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_space_layout_items_space ON parking.parking_space_layout_items USING btree (parking_space_id);

--
-- Name: idx_parking_space_layout_items_version; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_space_layout_items_version ON parking.parking_space_layout_items USING btree (layout_version_id);

--
-- Name: idx_parking_spaces_lifecycle_status; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_spaces_lifecycle_status ON parking.parking_spaces USING btree (lifecycle_status);

--
-- Name: idx_parking_spaces_status; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_spaces_status ON parking.parking_spaces USING btree (status);

--
-- Name: idx_parking_spaces_version; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_spaces_version ON parking.parking_spaces USING btree (version);

--
-- Name: idx_parking_spaces_zone; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_parking_spaces_zone ON parking.parking_spaces USING btree (zone_id);

--
-- Name: idx_subscription_capacity_allocations_zone_dates; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_subscription_capacity_allocations_zone_dates ON parking.subscription_capacity_allocations USING btree (zone_id, effective_from, effective_to) WHERE ((allocation_status)::text = ANY ((ARRAY['HELD'::character varying, 'ACTIVE'::character varying])::text[]));

--
-- Name: idx_zone_vehicle_types_vehicle_type; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_zone_vehicle_types_vehicle_type ON parking.zone_vehicle_types USING btree (vehicle_type_id);

--
-- Name: idx_zones_layout_status; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_zones_layout_status ON parking.zones USING btree (layout_status);

--
-- Name: idx_zones_lot_vehicle_type; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_zones_lot_vehicle_type ON parking.zones USING btree (parking_lot_id, vehicle_type_id);

--
-- Name: idx_zones_parking_level; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_zones_parking_level ON parking.zones USING btree (parking_level_id);

--
-- Name: idx_zones_status; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_zones_status ON parking.zones USING btree (status);

--
-- Name: idx_zones_tracking_mode; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX idx_zones_tracking_mode ON parking.zones USING btree (tracking_mode);

--
-- Name: ix_parking_events_plate_detected_normalized; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX ix_parking_events_plate_detected_normalized ON parking.parking_events USING btree (license_plate_detected_normalized) WHERE (license_plate_detected_normalized IS NOT NULL);

--
-- Name: ix_parking_sessions_plate_in_normalized_status; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX ix_parking_sessions_plate_in_normalized_status ON parking.parking_sessions USING btree (license_plate_in_normalized, status);

--
-- Name: ix_parking_sessions_plate_out_normalized; Type: INDEX; Schema: parking; Owner: -
--

CREATE INDEX ix_parking_sessions_plate_out_normalized ON parking.parking_sessions USING btree (license_plate_out_normalized) WHERE (license_plate_out_normalized IS NOT NULL);

--
-- Name: uq_check_in_space_holds_held_card; Type: INDEX; Schema: parking; Owner: -
--

CREATE UNIQUE INDEX uq_check_in_space_holds_held_card ON parking.check_in_space_holds USING btree (card_id) WHERE (((status)::text = 'HELD'::text) AND (card_id IS NOT NULL));

--
-- Name: uq_check_in_space_holds_held_plate_lot; Type: INDEX; Schema: parking; Owner: -
--

CREATE UNIQUE INDEX uq_check_in_space_holds_held_plate_lot ON parking.check_in_space_holds USING btree (parking_lot_id, license_plate_normalized) WHERE ((status)::text = 'HELD'::text);

--
-- Name: uq_check_in_space_holds_held_space; Type: INDEX; Schema: parking; Owner: -
--

CREATE UNIQUE INDEX uq_check_in_space_holds_held_space ON parking.check_in_space_holds USING btree (parking_space_id) WHERE ((status)::text = 'HELD'::text);

--
-- Name: uq_customer_reservations_active_space; Type: INDEX; Schema: parking; Owner: -
--

CREATE UNIQUE INDEX uq_customer_reservations_active_space ON parking.customer_reservations USING btree (parking_space_id) WHERE ((parking_space_id IS NOT NULL) AND ((status)::text = ANY ((ARRAY['PENDING_PAYMENT'::character varying, 'HELD'::character varying])::text[])));

--
-- Name: uq_layout_items_version_code; Type: INDEX; Schema: parking; Owner: -
--

CREATE UNIQUE INDEX uq_layout_items_version_code ON parking.parking_space_layout_items USING btree (layout_version_id, code);

--
-- Name: uq_layout_one_draft_per_zone; Type: INDEX; Schema: parking; Owner: -
--

CREATE UNIQUE INDEX uq_layout_one_draft_per_zone ON parking.parking_layout_versions USING btree (zone_id) WHERE ((status)::text = 'DRAFT'::text);

--
-- Name: uq_layout_one_published_per_zone; Type: INDEX; Schema: parking; Owner: -
--

CREATE UNIQUE INDEX uq_layout_one_published_per_zone ON parking.parking_layout_versions USING btree (zone_id) WHERE ((status)::text = 'PUBLISHED'::text);

--
-- Name: uq_parking_events_pending_checkout; Type: INDEX; Schema: parking; Owner: -
--

CREATE UNIQUE INDEX uq_parking_events_pending_checkout ON parking.parking_events USING btree (parking_session_id) WHERE ((event_type)::text = 'CHECK_OUT_PENDING'::text);

--
-- Name: uq_parking_session_prepayments_pending; Type: INDEX; Schema: parking; Owner: -
--

CREATE UNIQUE INDEX uq_parking_session_prepayments_pending ON parking.parking_session_prepayments USING btree (parking_session_id) WHERE ((status)::text = 'PENDING_PAYMENT'::text);

--
-- Name: uq_parking_sessions_open_card; Type: INDEX; Schema: parking; Owner: -
--

CREATE UNIQUE INDEX uq_parking_sessions_open_card ON parking.parking_sessions USING btree (card_id) WHERE ((status)::text = 'OPEN'::text);

--
-- Name: uq_parking_sessions_open_customer_vehicle; Type: INDEX; Schema: parking; Owner: -
--

CREATE UNIQUE INDEX uq_parking_sessions_open_customer_vehicle ON parking.parking_sessions USING btree (customer_vehicle_id) WHERE (((status)::text = 'OPEN'::text) AND (customer_vehicle_id IS NOT NULL));

--
-- Name: uq_parking_sessions_open_space; Type: INDEX; Schema: parking; Owner: -
--

CREATE UNIQUE INDEX uq_parking_sessions_open_space ON parking.parking_sessions USING btree (parking_space_id) WHERE (((status)::text = 'OPEN'::text) AND (parking_space_id IS NOT NULL));

--
-- Name: uq_parking_sessions_open_subscription; Type: INDEX; Schema: parking; Owner: -
--

CREATE UNIQUE INDEX uq_parking_sessions_open_subscription ON parking.parking_sessions USING btree (subscription_id) WHERE (((status)::text = 'OPEN'::text) AND (subscription_id IS NOT NULL));

--
-- Name: uq_parking_space_allocation_live_subscription; Type: INDEX; Schema: parking; Owner: -
--

CREATE UNIQUE INDEX uq_parking_space_allocation_live_subscription ON parking.parking_space_allocations USING btree (subscription_id) WHERE ((allocation_status)::text = ANY ((ARRAY['HELD'::character varying, 'ACTIVE'::character varying])::text[]));

--
-- Name: uq_subscription_capacity_allocation_live_subscription; Type: INDEX; Schema: parking; Owner: -
--

CREATE UNIQUE INDEX uq_subscription_capacity_allocation_live_subscription ON parking.subscription_capacity_allocations USING btree (subscription_id) WHERE ((allocation_status)::text = ANY ((ARRAY['HELD'::character varying, 'ACTIVE'::character varying])::text[]));

--
-- Name: idx_customer_favorite_parking_lots_active_customer; Type: INDEX; Schema: people; Owner: -
--

CREATE INDEX idx_customer_favorite_parking_lots_active_customer ON people.customer_favorite_parking_lots USING btree (customer_id, favorited_at DESC) WHERE (is_favorite = true);

--
-- Name: idx_customer_vehicles_customer_id; Type: INDEX; Schema: people; Owner: -
--

CREATE INDEX idx_customer_vehicles_customer_id ON people.customer_vehicles USING btree (customer_id);

--
-- Name: idx_employee_lot_assignment_employee_effective; Type: INDEX; Schema: people; Owner: -
--

CREATE INDEX idx_employee_lot_assignment_employee_effective ON people.employee_parking_lot_assignments USING btree (employee_id, status, effective_from, effective_to);

--
-- Name: idx_employee_lot_assignment_lot_effective; Type: INDEX; Schema: people; Owner: -
--

CREATE INDEX idx_employee_lot_assignment_lot_effective ON people.employee_parking_lot_assignments USING btree (parking_lot_id, status, effective_from, effective_to);

--
-- Name: idx_employee_lot_assignment_org_lot; Type: INDEX; Schema: people; Owner: -
--

CREATE INDEX idx_employee_lot_assignment_org_lot ON people.employee_parking_lot_assignments USING btree (organization_id, parking_lot_id);

--
-- Name: idx_user_profile_avatars_object_key; Type: INDEX; Schema: people; Owner: -
--

CREATE INDEX idx_user_profile_avatars_object_key ON people.user_profile_avatars USING btree (object_key);

--
-- Name: idx_user_profile_avatars_profile; Type: INDEX; Schema: people; Owner: -
--

CREATE INDEX idx_user_profile_avatars_profile ON people.user_profile_avatars USING btree (user_profile_id);

--
-- Name: idx_user_profile_avatars_uploaded_by; Type: INDEX; Schema: people; Owner: -
--

CREATE INDEX idx_user_profile_avatars_uploaded_by ON people.user_profile_avatars USING btree (uploaded_by_account_id);

--
-- Name: idx_user_profiles_district_code; Type: INDEX; Schema: people; Owner: -
--

CREATE INDEX idx_user_profiles_district_code ON people.user_profiles USING btree (district_code);

--
-- Name: idx_user_profiles_province_code; Type: INDEX; Schema: people; Owner: -
--

CREATE INDEX idx_user_profiles_province_code ON people.user_profiles USING btree (province_code);

--
-- Name: idx_user_profiles_ward_code; Type: INDEX; Schema: people; Owner: -
--

CREATE INDEX idx_user_profiles_ward_code ON people.user_profiles USING btree (ward_code);

--
-- Name: uq_user_profile_current_avatar; Type: INDEX; Schema: people; Owner: -
--

CREATE UNIQUE INDEX uq_user_profile_current_avatar ON people.user_profile_avatars USING btree (user_profile_id) WHERE (is_current = true);

--
-- Name: uq_user_profile_pending_avatar; Type: INDEX; Schema: people; Owner: -
--

CREATE UNIQUE INDEX uq_user_profile_pending_avatar ON people.user_profile_avatars USING btree (user_profile_id) WHERE ((status)::text = 'PENDING'::text);

--
-- Name: ux_customer_vehicles_license_plate_normalized; Type: INDEX; Schema: people; Owner: -
--

CREATE UNIQUE INDEX ux_customer_vehicles_license_plate_normalized ON people.customer_vehicles USING btree (license_plate_normalized) WHERE (license_plate_normalized IS NOT NULL);

--
-- Name: idx_gis_wards_bbox_gist; Type: INDEX; Schema: reference; Owner: -
--

CREATE INDEX idx_gis_wards_bbox_gist ON reference.gis_wards USING gist (bbox);

--
-- Name: idx_gis_wards_geom_gist; Type: INDEX; Schema: reference; Owner: -
--

CREATE INDEX idx_gis_wards_geom_gist ON reference.gis_wards USING gist (geom);

--
-- Name: idx_legacy_districts_province_code; Type: INDEX; Schema: reference; Owner: -
--

CREATE INDEX idx_legacy_districts_province_code ON reference.legacy_districts USING btree (province_code, code);

--
-- Name: idx_legacy_ward_mappings_current_ward; Type: INDEX; Schema: reference; Owner: -
--

CREATE INDEX idx_legacy_ward_mappings_current_ward ON reference.legacy_ward_mappings USING btree (current_ward_code);

--
-- Name: idx_legacy_wards_district_code; Type: INDEX; Schema: reference; Owner: -
--

CREATE INDEX idx_legacy_wards_district_code ON reference.legacy_wards USING btree (district_code, code);

--
-- Name: idx_wards_province_code; Type: INDEX; Schema: reference; Owner: -
--

CREATE INDEX idx_wards_province_code ON reference.wards USING btree (province_code, code);

--
-- Name: cards fk_cards_blocked_by; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.cards
    ADD CONSTRAINT fk_cards_blocked_by FOREIGN KEY (blocked_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: cards fk_cards_card_type; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.cards
    ADD CONSTRAINT fk_cards_card_type FOREIGN KEY (card_type_id) REFERENCES catalog.card_types(card_type_id) ON DELETE RESTRICT;

--
-- Name: cards fk_cards_parking_lot; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.cards
    ADD CONSTRAINT fk_cards_parking_lot FOREIGN KEY (parking_lot_id) REFERENCES parking.parking_lots(parking_lot_id) ON DELETE RESTRICT;

--
-- Name: cards fk_cards_recovered_by; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.cards
    ADD CONSTRAINT fk_cards_recovered_by FOREIGN KEY (recovered_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: cards fk_cards_retired_by; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.cards
    ADD CONSTRAINT fk_cards_retired_by FOREIGN KEY (retired_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: lost_card_reports fk_lost_card_reports_cancelled_by; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.lost_card_reports
    ADD CONSTRAINT fk_lost_card_reports_cancelled_by FOREIGN KEY (cancelled_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: lost_card_reports fk_lost_card_reports_card; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.lost_card_reports
    ADD CONSTRAINT fk_lost_card_reports_card FOREIGN KEY (card_id) REFERENCES access_control.cards(card_id) ON DELETE RESTRICT;

--
-- Name: lost_card_reports fk_lost_card_reports_customer; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.lost_card_reports
    ADD CONSTRAINT fk_lost_card_reports_customer FOREIGN KEY (customer_id) REFERENCES people.customers(customer_id) ON DELETE SET NULL;

--
-- Name: lost_card_reports fk_lost_card_reports_parking_lot; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.lost_card_reports
    ADD CONSTRAINT fk_lost_card_reports_parking_lot FOREIGN KEY (parking_lot_id) REFERENCES parking.parking_lots(parking_lot_id) ON DELETE RESTRICT;

--
-- Name: lost_card_reports fk_lost_card_reports_resolved_by; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.lost_card_reports
    ADD CONSTRAINT fk_lost_card_reports_resolved_by FOREIGN KEY (resolved_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: lost_card_reports fk_lost_card_reports_session; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.lost_card_reports
    ADD CONSTRAINT fk_lost_card_reports_session FOREIGN KEY (parking_session_id) REFERENCES parking.parking_sessions(parking_session_id) ON DELETE SET NULL;

--
-- Name: lost_card_reports fk_lost_card_reports_subscription; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.lost_card_reports
    ADD CONSTRAINT fk_lost_card_reports_subscription FOREIGN KEY (subscription_id) REFERENCES access_control.subscriptions(subscription_id) ON DELETE SET NULL;

--
-- Name: subscription_renewals fk_subscription_renewals_invoice; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.subscription_renewals
    ADD CONSTRAINT fk_subscription_renewals_invoice FOREIGN KEY (invoice_id) REFERENCES billing.invoices(invoice_id) ON DELETE RESTRICT;

--
-- Name: subscription_renewals fk_subscription_renewals_price_rule; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.subscription_renewals
    ADD CONSTRAINT fk_subscription_renewals_price_rule FOREIGN KEY (price_rule_id) REFERENCES catalog.price_rules(price_rule_id) ON DELETE RESTRICT;

--
-- Name: subscription_renewals fk_subscription_renewals_subscription; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.subscription_renewals
    ADD CONSTRAINT fk_subscription_renewals_subscription FOREIGN KEY (subscription_id) REFERENCES access_control.subscriptions(subscription_id) ON DELETE RESTRICT;

--
-- Name: subscription_renewals fk_subscription_renewals_ticket_type; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.subscription_renewals
    ADD CONSTRAINT fk_subscription_renewals_ticket_type FOREIGN KEY (ticket_type_id) REFERENCES catalog.ticket_types(ticket_type_id) ON DELETE RESTRICT;

--
-- Name: subscriptions fk_subscriptions_access_blocked_by; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.subscriptions
    ADD CONSTRAINT fk_subscriptions_access_blocked_by FOREIGN KEY (access_blocked_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: subscriptions fk_subscriptions_access_restored_by; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.subscriptions
    ADD CONSTRAINT fk_subscriptions_access_restored_by FOREIGN KEY (access_restored_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: subscriptions fk_subscriptions_account_deletion_request; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.subscriptions
    ADD CONSTRAINT fk_subscriptions_account_deletion_request FOREIGN KEY (account_deletion_request_id) REFERENCES iam.account_deletion_requests(request_id) ON DELETE SET NULL;

--
-- Name: subscriptions fk_subscriptions_approved_by; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.subscriptions
    ADD CONSTRAINT fk_subscriptions_approved_by FOREIGN KEY (approved_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: subscriptions fk_subscriptions_card; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.subscriptions
    ADD CONSTRAINT fk_subscriptions_card FOREIGN KEY (card_id) REFERENCES access_control.cards(card_id) ON DELETE SET NULL;

--
-- Name: subscriptions fk_subscriptions_customer; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.subscriptions
    ADD CONSTRAINT fk_subscriptions_customer FOREIGN KEY (customer_id) REFERENCES people.customers(customer_id) ON DELETE RESTRICT;

--
-- Name: subscriptions fk_subscriptions_parking_lot; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.subscriptions
    ADD CONSTRAINT fk_subscriptions_parking_lot FOREIGN KEY (parking_lot_id) REFERENCES parking.parking_lots(parking_lot_id) ON DELETE RESTRICT;

--
-- Name: subscriptions fk_subscriptions_price_rule; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.subscriptions
    ADD CONSTRAINT fk_subscriptions_price_rule FOREIGN KEY (price_rule_id) REFERENCES catalog.price_rules(price_rule_id) ON DELETE SET NULL;

--
-- Name: subscriptions fk_subscriptions_rejected_by; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.subscriptions
    ADD CONSTRAINT fk_subscriptions_rejected_by FOREIGN KEY (rejected_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: subscriptions fk_subscriptions_ticket_type; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.subscriptions
    ADD CONSTRAINT fk_subscriptions_ticket_type FOREIGN KEY (ticket_type_id) REFERENCES catalog.ticket_types(ticket_type_id) ON DELETE RESTRICT;

--
-- Name: subscriptions fk_subscriptions_vehicle; Type: FK CONSTRAINT; Schema: access_control; Owner: -
--

ALTER TABLE ONLY access_control.subscriptions
    ADD CONSTRAINT fk_subscriptions_vehicle FOREIGN KEY (customer_vehicle_id) REFERENCES people.customer_vehicles(customer_vehicle_id) ON DELETE RESTRICT;

--
-- Name: ai_message_citations ai_message_citations_chunk_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_message_citations
    ADD CONSTRAINT ai_message_citations_chunk_id_fkey FOREIGN KEY (chunk_id) REFERENCES ai.knowledge_chunks(chunk_id) ON DELETE CASCADE;

--
-- Name: ai_message_citations ai_message_citations_document_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_message_citations
    ADD CONSTRAINT ai_message_citations_document_id_fkey FOREIGN KEY (document_id) REFERENCES ai.knowledge_documents(document_id) ON DELETE CASCADE;

--
-- Name: ai_message_citations ai_message_citations_message_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_message_citations
    ADD CONSTRAINT ai_message_citations_message_id_fkey FOREIGN KEY (message_id) REFERENCES operations.chat_messages(message_id) ON DELETE CASCADE;

--
-- Name: ai_message_citations ai_message_citations_retrieval_audit_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_message_citations
    ADD CONSTRAINT ai_message_citations_retrieval_audit_id_fkey FOREIGN KEY (retrieval_audit_id) REFERENCES ai.ai_retrieval_audits(retrieval_audit_id) ON DELETE SET NULL;

--
-- Name: ai_model_warnings ai_model_warnings_configuration_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_model_warnings
    ADD CONSTRAINT ai_model_warnings_configuration_id_fkey FOREIGN KEY (configuration_id) REFERENCES ai.ai_model_configurations(configuration_id) ON DELETE CASCADE;

--
-- Name: ai_retrieval_audit_results ai_retrieval_audit_results_chunk_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_retrieval_audit_results
    ADD CONSTRAINT ai_retrieval_audit_results_chunk_id_fkey FOREIGN KEY (chunk_id) REFERENCES ai.knowledge_chunks(chunk_id) ON DELETE CASCADE;

--
-- Name: ai_retrieval_audit_results ai_retrieval_audit_results_document_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_retrieval_audit_results
    ADD CONSTRAINT ai_retrieval_audit_results_document_id_fkey FOREIGN KEY (document_id) REFERENCES ai.knowledge_documents(document_id) ON DELETE CASCADE;

--
-- Name: ai_retrieval_audit_results ai_retrieval_audit_results_retrieval_audit_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_retrieval_audit_results
    ADD CONSTRAINT ai_retrieval_audit_results_retrieval_audit_id_fkey FOREIGN KEY (retrieval_audit_id) REFERENCES ai.ai_retrieval_audits(retrieval_audit_id) ON DELETE CASCADE;

--
-- Name: ai_retrieval_audits ai_retrieval_audits_conversation_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_retrieval_audits
    ADD CONSTRAINT ai_retrieval_audits_conversation_id_fkey FOREIGN KEY (conversation_id) REFERENCES operations.chat_conversations(conversation_id) ON DELETE CASCADE;

--
-- Name: ai_retrieval_audits ai_retrieval_audits_input_message_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_retrieval_audits
    ADD CONSTRAINT ai_retrieval_audits_input_message_id_fkey FOREIGN KEY (input_message_id) REFERENCES operations.chat_messages(message_id) ON DELETE SET NULL;

--
-- Name: ai_retrieval_audits ai_retrieval_audits_output_message_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_retrieval_audits
    ADD CONSTRAINT ai_retrieval_audits_output_message_id_fkey FOREIGN KEY (output_message_id) REFERENCES operations.chat_messages(message_id) ON DELETE SET NULL;

--
-- Name: ai_retrieval_audits ai_retrieval_audits_requested_by_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_retrieval_audits
    ADD CONSTRAINT ai_retrieval_audits_requested_by_fkey FOREIGN KEY (requested_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: ai_retrieval_audits ai_retrieval_audits_run_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_retrieval_audits
    ADD CONSTRAINT ai_retrieval_audits_run_id_fkey FOREIGN KEY (run_id) REFERENCES ai.ai_runs(run_id) ON DELETE SET NULL;

--
-- Name: ai_runs ai_runs_configuration_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_runs
    ADD CONSTRAINT ai_runs_configuration_id_fkey FOREIGN KEY (configuration_id) REFERENCES ai.ai_model_configurations(configuration_id) ON DELETE SET NULL;

--
-- Name: ai_runs ai_runs_conversation_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_runs
    ADD CONSTRAINT ai_runs_conversation_id_fkey FOREIGN KEY (conversation_id) REFERENCES operations.chat_conversations(conversation_id) ON DELETE CASCADE;

--
-- Name: ai_runs ai_runs_input_message_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_runs
    ADD CONSTRAINT ai_runs_input_message_id_fkey FOREIGN KEY (input_message_id) REFERENCES operations.chat_messages(message_id) ON DELETE CASCADE;

--
-- Name: ai_runs ai_runs_output_message_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_runs
    ADD CONSTRAINT ai_runs_output_message_id_fkey FOREIGN KEY (output_message_id) REFERENCES operations.chat_messages(message_id) ON DELETE SET NULL;

--
-- Name: ai_tool_calls ai_tool_calls_conversation_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_tool_calls
    ADD CONSTRAINT ai_tool_calls_conversation_id_fkey FOREIGN KEY (conversation_id) REFERENCES operations.chat_conversations(conversation_id) ON DELETE CASCADE;

--
-- Name: ai_tool_calls ai_tool_calls_input_message_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_tool_calls
    ADD CONSTRAINT ai_tool_calls_input_message_id_fkey FOREIGN KEY (input_message_id) REFERENCES operations.chat_messages(message_id) ON DELETE CASCADE;

--
-- Name: ai_tool_calls ai_tool_calls_requested_by_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_tool_calls
    ADD CONSTRAINT ai_tool_calls_requested_by_fkey FOREIGN KEY (requested_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: ai_tool_calls ai_tool_calls_run_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.ai_tool_calls
    ADD CONSTRAINT ai_tool_calls_run_id_fkey FOREIGN KEY (run_id) REFERENCES ai.ai_runs(run_id) ON DELETE CASCADE;

--
-- Name: assistant_jobs assistant_jobs_conversation_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.assistant_jobs
    ADD CONSTRAINT assistant_jobs_conversation_id_fkey FOREIGN KEY (conversation_id) REFERENCES operations.chat_conversations(conversation_id) ON DELETE CASCADE;

--
-- Name: assistant_jobs assistant_jobs_input_message_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.assistant_jobs
    ADD CONSTRAINT assistant_jobs_input_message_id_fkey FOREIGN KEY (input_message_id) REFERENCES operations.chat_messages(message_id) ON DELETE CASCADE;

--
-- Name: knowledge_embeddings fk_knowledge_embeddings_index_version; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_embeddings
    ADD CONSTRAINT fk_knowledge_embeddings_index_version FOREIGN KEY (index_version_id) REFERENCES ai.knowledge_index_versions(index_version_id) ON DELETE RESTRICT;

--
-- Name: knowledge_chunks knowledge_chunks_document_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_chunks
    ADD CONSTRAINT knowledge_chunks_document_id_fkey FOREIGN KEY (document_id) REFERENCES ai.knowledge_documents(document_id) ON DELETE CASCADE;

--
-- Name: knowledge_document_blocks knowledge_document_blocks_document_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_document_blocks
    ADD CONSTRAINT knowledge_document_blocks_document_id_fkey FOREIGN KEY (document_id) REFERENCES ai.knowledge_documents(document_id) ON DELETE CASCADE;

--
-- Name: knowledge_documents knowledge_documents_source_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_documents
    ADD CONSTRAINT knowledge_documents_source_id_fkey FOREIGN KEY (source_id) REFERENCES ai.knowledge_sources(source_id) ON DELETE CASCADE;

--
-- Name: knowledge_embeddings knowledge_embeddings_chunk_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_embeddings
    ADD CONSTRAINT knowledge_embeddings_chunk_id_fkey FOREIGN KEY (chunk_id) REFERENCES ai.knowledge_chunks(chunk_id) ON DELETE CASCADE;

--
-- Name: knowledge_index_versions knowledge_index_versions_model_configuration_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_index_versions
    ADD CONSTRAINT knowledge_index_versions_model_configuration_id_fkey FOREIGN KEY (model_configuration_id) REFERENCES ai.ai_model_configurations(configuration_id) ON DELETE RESTRICT;

--
-- Name: knowledge_ingestion_job_events knowledge_ingestion_job_events_ingestion_job_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_ingestion_job_events
    ADD CONSTRAINT knowledge_ingestion_job_events_ingestion_job_id_fkey FOREIGN KEY (ingestion_job_id) REFERENCES ai.knowledge_ingestion_jobs(ingestion_job_id) ON DELETE CASCADE;

--
-- Name: knowledge_ingestion_jobs knowledge_ingestion_jobs_document_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_ingestion_jobs
    ADD CONSTRAINT knowledge_ingestion_jobs_document_id_fkey FOREIGN KEY (document_id) REFERENCES ai.knowledge_documents(document_id) ON DELETE CASCADE;

--
-- Name: knowledge_ingestion_jobs knowledge_ingestion_jobs_requested_by_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_ingestion_jobs
    ADD CONSTRAINT knowledge_ingestion_jobs_requested_by_fkey FOREIGN KEY (requested_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: knowledge_staged_embeddings knowledge_staged_embeddings_chunk_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_staged_embeddings
    ADD CONSTRAINT knowledge_staged_embeddings_chunk_id_fkey FOREIGN KEY (chunk_id) REFERENCES ai.knowledge_chunks(chunk_id) ON DELETE CASCADE;

--
-- Name: knowledge_staged_embeddings knowledge_staged_embeddings_model_configuration_id_fkey; Type: FK CONSTRAINT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_staged_embeddings
    ADD CONSTRAINT knowledge_staged_embeddings_model_configuration_id_fkey FOREIGN KEY (model_configuration_id) REFERENCES ai.ai_model_configurations(configuration_id) ON DELETE RESTRICT;

--
-- Name: deleted_identity_fingerprints deleted_identity_fingerprints_account_id_fkey; Type: FK CONSTRAINT; Schema: audit; Owner: -
--

ALTER TABLE ONLY audit.deleted_identity_fingerprints
    ADD CONSTRAINT deleted_identity_fingerprints_account_id_fkey FOREIGN KEY (account_id) REFERENCES iam.accounts(account_id) ON DELETE RESTRICT;

--
-- Name: deleted_identity_fingerprints deleted_identity_fingerprints_request_id_fkey; Type: FK CONSTRAINT; Schema: audit; Owner: -
--

ALTER TABLE ONLY audit.deleted_identity_fingerprints
    ADD CONSTRAINT deleted_identity_fingerprints_request_id_fkey FOREIGN KEY (request_id) REFERENCES iam.account_deletion_requests(request_id) ON DELETE RESTRICT;

--
-- Name: audit_logs fk_audit_logs_actor; Type: FK CONSTRAINT; Schema: audit; Owner: -
--

ALTER TABLE ONLY audit.audit_logs
    ADD CONSTRAINT fk_audit_logs_actor FOREIGN KEY (actor_account_id) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: audit_logs fk_audit_logs_created_by; Type: FK CONSTRAINT; Schema: audit; Owner: -
--

ALTER TABLE ONLY audit.audit_logs
    ADD CONSTRAINT fk_audit_logs_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: audit_logs fk_audit_logs_updated_by; Type: FK CONSTRAINT; Schema: audit; Owner: -
--

ALTER TABLE ONLY audit.audit_logs
    ADD CONSTRAINT fk_audit_logs_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: financial_transactions fk_financial_transactions_created_by; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.financial_transactions
    ADD CONSTRAINT fk_financial_transactions_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: financial_transactions fk_financial_transactions_reversed; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.financial_transactions
    ADD CONSTRAINT fk_financial_transactions_reversed FOREIGN KEY (reversed_transaction_id) REFERENCES billing.financial_transactions(financial_transaction_id) ON DELETE RESTRICT;

--
-- Name: invoices fk_invoices_created_by; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.invoices
    ADD CONSTRAINT fk_invoices_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: invoices fk_invoices_customer; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.invoices
    ADD CONSTRAINT fk_invoices_customer FOREIGN KEY (customer_id) REFERENCES people.customers(customer_id) ON DELETE SET NULL;

--
-- Name: invoices fk_invoices_lost_card; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.invoices
    ADD CONSTRAINT fk_invoices_lost_card FOREIGN KEY (lost_card_report_id) REFERENCES access_control.lost_card_reports(lost_card_report_id) ON DELETE SET NULL;

--
-- Name: invoices fk_invoices_parking_lot; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.invoices
    ADD CONSTRAINT fk_invoices_parking_lot FOREIGN KEY (parking_lot_id) REFERENCES parking.parking_lots(parking_lot_id) ON DELETE RESTRICT;

--
-- Name: invoices fk_invoices_session; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.invoices
    ADD CONSTRAINT fk_invoices_session FOREIGN KEY (parking_session_id) REFERENCES parking.parking_sessions(parking_session_id) ON DELETE SET NULL;

--
-- Name: invoices fk_invoices_subscription; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.invoices
    ADD CONSTRAINT fk_invoices_subscription FOREIGN KEY (subscription_id) REFERENCES access_control.subscriptions(subscription_id) ON DELETE SET NULL;

--
-- Name: invoices fk_invoices_updated_by; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.invoices
    ADD CONSTRAINT fk_invoices_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: ledger_accounts fk_ledger_accounts_organization; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.ledger_accounts
    ADD CONSTRAINT fk_ledger_accounts_organization FOREIGN KEY (organization_id) REFERENCES iam.organizations(organization_id) ON DELETE RESTRICT;

--
-- Name: ledger_accounts fk_ledger_accounts_wallet; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.ledger_accounts
    ADD CONSTRAINT fk_ledger_accounts_wallet FOREIGN KEY (wallet_id) REFERENCES billing.wallets(wallet_id) ON DELETE RESTRICT;

--
-- Name: ledger_entries fk_ledger_entries_account; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.ledger_entries
    ADD CONSTRAINT fk_ledger_entries_account FOREIGN KEY (ledger_account_id) REFERENCES billing.ledger_accounts(ledger_account_id) ON DELETE RESTRICT;

--
-- Name: ledger_entries fk_ledger_entries_transaction; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.ledger_entries
    ADD CONSTRAINT fk_ledger_entries_transaction FOREIGN KEY (financial_transaction_id) REFERENCES billing.financial_transactions(financial_transaction_id) ON DELETE RESTRICT;

--
-- Name: payments fk_payments_invoice; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.payments
    ADD CONSTRAINT fk_payments_invoice FOREIGN KEY (invoice_id) REFERENCES billing.invoices(invoice_id) ON DELETE CASCADE;

--
-- Name: payments fk_payments_received_by; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.payments
    ADD CONSTRAINT fk_payments_received_by FOREIGN KEY (received_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: payments fk_payments_wallet; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.payments
    ADD CONSTRAINT fk_payments_wallet FOREIGN KEY (wallet_id) REFERENCES billing.wallets(wallet_id) ON DELETE RESTRICT;

--
-- Name: payout_requests fk_payout_bank; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.payout_requests
    ADD CONSTRAINT fk_payout_bank FOREIGN KEY (bank_account_id) REFERENCES billing.partner_bank_accounts(bank_account_id) ON DELETE RESTRICT;

--
-- Name: payout_requests fk_payout_wallet; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.payout_requests
    ADD CONSTRAINT fk_payout_wallet FOREIGN KEY (wallet_id) REFERENCES billing.wallets(wallet_id) ON DELETE RESTRICT;

--
-- Name: platform_fee_assessment_lines fk_platform_fee_assessment_lines_assessment; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.platform_fee_assessment_lines
    ADD CONSTRAINT fk_platform_fee_assessment_lines_assessment FOREIGN KEY (platform_fee_assessment_id) REFERENCES billing.platform_fee_assessments(platform_fee_assessment_id) ON DELETE RESTRICT;

--
-- Name: platform_fee_assessment_lines fk_platform_fee_assessment_lines_type; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.platform_fee_assessment_lines
    ADD CONSTRAINT fk_platform_fee_assessment_lines_type FOREIGN KEY (fee_type_id) REFERENCES billing.platform_fee_types(platform_fee_type_id) ON DELETE RESTRICT;

--
-- Name: platform_fee_assessment_lines fk_platform_fee_assessment_lines_version; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.platform_fee_assessment_lines
    ADD CONSTRAINT fk_platform_fee_assessment_lines_version FOREIGN KEY (fee_rule_version_id) REFERENCES billing.platform_fee_rule_versions(platform_fee_rule_version_id) ON DELETE RESTRICT;

--
-- Name: platform_fee_assessments fk_platform_fee_assessments_invoice; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.platform_fee_assessments
    ADD CONSTRAINT fk_platform_fee_assessments_invoice FOREIGN KEY (invoice_id) REFERENCES billing.invoices(invoice_id) ON DELETE RESTRICT;

--
-- Name: platform_fee_assessments fk_platform_fee_assessments_organization; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.platform_fee_assessments
    ADD CONSTRAINT fk_platform_fee_assessments_organization FOREIGN KEY (organization_id) REFERENCES iam.organizations(organization_id) ON DELETE RESTRICT;

--
-- Name: platform_fee_assessments fk_platform_fee_assessments_payment; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.platform_fee_assessments
    ADD CONSTRAINT fk_platform_fee_assessments_payment FOREIGN KEY (payment_id) REFERENCES billing.payments(payment_id) ON DELETE RESTRICT;

--
-- Name: platform_fee_configuration fk_platform_fee_configuration_created_by; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.platform_fee_configuration
    ADD CONSTRAINT fk_platform_fee_configuration_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE RESTRICT;

--
-- Name: platform_fee_configuration fk_platform_fee_configuration_updated_by; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.platform_fee_configuration
    ADD CONSTRAINT fk_platform_fee_configuration_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE RESTRICT;

--
-- Name: platform_fee_rule_versions fk_platform_fee_rule_versions_previous; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.platform_fee_rule_versions
    ADD CONSTRAINT fk_platform_fee_rule_versions_previous FOREIGN KEY (previous_version_id) REFERENCES billing.platform_fee_rule_versions(platform_fee_rule_version_id) ON DELETE RESTRICT;

--
-- Name: platform_fee_rule_versions fk_platform_fee_rule_versions_type; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.platform_fee_rule_versions
    ADD CONSTRAINT fk_platform_fee_rule_versions_type FOREIGN KEY (platform_fee_type_id) REFERENCES billing.platform_fee_types(platform_fee_type_id) ON DELETE RESTRICT;

--
-- Name: revenue_allocation_reversals fk_revenue_allocation_reversal_allocation; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.revenue_allocation_reversals
    ADD CONSTRAINT fk_revenue_allocation_reversal_allocation FOREIGN KEY (revenue_allocation_id) REFERENCES billing.revenue_allocations(revenue_allocation_id) ON DELETE RESTRICT;

--
-- Name: revenue_allocation_reversals fk_revenue_allocation_reversal_refund; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.revenue_allocation_reversals
    ADD CONSTRAINT fk_revenue_allocation_reversal_refund FOREIGN KEY (refund_payment_id) REFERENCES billing.payments(payment_id) ON DELETE RESTRICT;

--
-- Name: revenue_allocation_reversals fk_revenue_allocation_reversal_transaction; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.revenue_allocation_reversals
    ADD CONSTRAINT fk_revenue_allocation_reversal_transaction FOREIGN KEY (financial_transaction_id) REFERENCES billing.financial_transactions(financial_transaction_id) ON DELETE RESTRICT;

--
-- Name: voucher_redemptions fk_voucher_redemptions_customer; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.voucher_redemptions
    ADD CONSTRAINT fk_voucher_redemptions_customer FOREIGN KEY (customer_id) REFERENCES people.customers(customer_id) ON DELETE RESTRICT;

--
-- Name: voucher_redemptions fk_voucher_redemptions_invoice; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.voucher_redemptions
    ADD CONSTRAINT fk_voucher_redemptions_invoice FOREIGN KEY (invoice_id) REFERENCES billing.invoices(invoice_id) ON DELETE RESTRICT;

--
-- Name: voucher_redemptions fk_voucher_redemptions_subscription; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.voucher_redemptions
    ADD CONSTRAINT fk_voucher_redemptions_subscription FOREIGN KEY (subscription_id) REFERENCES access_control.subscriptions(subscription_id) ON DELETE RESTRICT;

--
-- Name: voucher_redemptions fk_voucher_redemptions_voucher; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.voucher_redemptions
    ADD CONSTRAINT fk_voucher_redemptions_voucher FOREIGN KEY (voucher_id) REFERENCES catalog.vouchers(voucher_id) ON DELETE RESTRICT;

--
-- Name: wallet_adjustments fk_wallet_adjustments_decided_by; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.wallet_adjustments
    ADD CONSTRAINT fk_wallet_adjustments_decided_by FOREIGN KEY (decided_by) REFERENCES iam.accounts(account_id) ON DELETE RESTRICT;

--
-- Name: wallet_adjustments fk_wallet_adjustments_requested_by; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.wallet_adjustments
    ADD CONSTRAINT fk_wallet_adjustments_requested_by FOREIGN KEY (requested_by) REFERENCES iam.accounts(account_id) ON DELETE RESTRICT;

--
-- Name: wallet_adjustments fk_wallet_adjustments_transaction; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.wallet_adjustments
    ADD CONSTRAINT fk_wallet_adjustments_transaction FOREIGN KEY (financial_transaction_id) REFERENCES billing.financial_transactions(financial_transaction_id) ON DELETE RESTRICT;

--
-- Name: wallet_adjustments fk_wallet_adjustments_wallet; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.wallet_adjustments
    ADD CONSTRAINT fk_wallet_adjustments_wallet FOREIGN KEY (wallet_id) REFERENCES billing.wallets(wallet_id) ON DELETE RESTRICT;

--
-- Name: wallet_topup_orders fk_wallet_topup_orders_wallet; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.wallet_topup_orders
    ADD CONSTRAINT fk_wallet_topup_orders_wallet FOREIGN KEY (wallet_id) REFERENCES billing.wallets(wallet_id) ON DELETE RESTRICT;

--
-- Name: wallets fk_wallets_created_by; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.wallets
    ADD CONSTRAINT fk_wallets_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: wallets fk_wallets_customer; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.wallets
    ADD CONSTRAINT fk_wallets_customer FOREIGN KEY (customer_id) REFERENCES people.customers(customer_id) ON DELETE RESTRICT;

--
-- Name: wallets fk_wallets_organization; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.wallets
    ADD CONSTRAINT fk_wallets_organization FOREIGN KEY (organization_id) REFERENCES iam.organizations(organization_id) ON DELETE RESTRICT;

--
-- Name: wallets fk_wallets_updated_by; Type: FK CONSTRAINT; Schema: billing; Owner: -
--

ALTER TABLE ONLY billing.wallets
    ADD CONSTRAINT fk_wallets_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: holiday_calendar fk_holiday_calendar_created_by; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.holiday_calendar
    ADD CONSTRAINT fk_holiday_calendar_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: holiday_calendar fk_holiday_calendar_updated_by; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.holiday_calendar
    ADD CONSTRAINT fk_holiday_calendar_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: parking_lot_ticket_type_exclusions fk_lot_ticket_exclusion_lot; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.parking_lot_ticket_type_exclusions
    ADD CONSTRAINT fk_lot_ticket_exclusion_lot FOREIGN KEY (organization_id, parking_lot_id) REFERENCES parking.parking_lots(organization_id, parking_lot_id) ON DELETE CASCADE;

--
-- Name: parking_lot_ticket_type_exclusions fk_lot_ticket_exclusion_type; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.parking_lot_ticket_type_exclusions
    ADD CONSTRAINT fk_lot_ticket_exclusion_type FOREIGN KEY (organization_id, ticket_type_id) REFERENCES catalog.ticket_types(organization_id, ticket_type_id) ON DELETE CASCADE;

--
-- Name: parking_lot_vehicle_type_exclusions fk_lot_vehicle_exclusion_lot; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.parking_lot_vehicle_type_exclusions
    ADD CONSTRAINT fk_lot_vehicle_exclusion_lot FOREIGN KEY (organization_id, parking_lot_id) REFERENCES parking.parking_lots(organization_id, parking_lot_id) ON DELETE CASCADE;

--
-- Name: parking_lot_vehicle_type_exclusions fk_lot_vehicle_exclusion_type; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.parking_lot_vehicle_type_exclusions
    ADD CONSTRAINT fk_lot_vehicle_exclusion_type FOREIGN KEY (organization_id, vehicle_type_id) REFERENCES catalog.vehicle_types(organization_id, vehicle_type_id) ON DELETE CASCADE;

--
-- Name: price_plans fk_price_plans_organization; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.price_plans
    ADD CONSTRAINT fk_price_plans_organization FOREIGN KEY (organization_id) REFERENCES iam.organizations(organization_id);

--
-- Name: price_rules fk_price_rules_org_parking_lot; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.price_rules
    ADD CONSTRAINT fk_price_rules_org_parking_lot FOREIGN KEY (organization_id, parking_lot_id) REFERENCES parking.parking_lots(organization_id, parking_lot_id);

--
-- Name: price_rules fk_price_rules_org_plan; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.price_rules
    ADD CONSTRAINT fk_price_rules_org_plan FOREIGN KEY (organization_id, price_plan_id) REFERENCES catalog.price_plans(organization_id, price_plan_id);

--
-- Name: price_rules fk_price_rules_org_ticket_type; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.price_rules
    ADD CONSTRAINT fk_price_rules_org_ticket_type FOREIGN KEY (organization_id, ticket_type_id) REFERENCES catalog.ticket_types(organization_id, ticket_type_id);

--
-- Name: price_rules fk_price_rules_org_vehicle_type; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.price_rules
    ADD CONSTRAINT fk_price_rules_org_vehicle_type FOREIGN KEY (organization_id, vehicle_type_id) REFERENCES catalog.vehicle_types(organization_id, vehicle_type_id);

--
-- Name: price_rules fk_price_rules_organization; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.price_rules
    ADD CONSTRAINT fk_price_rules_organization FOREIGN KEY (organization_id) REFERENCES iam.organizations(organization_id);

--
-- Name: price_rules fk_price_rules_price_plan; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.price_rules
    ADD CONSTRAINT fk_price_rules_price_plan FOREIGN KEY (price_plan_id) REFERENCES catalog.price_plans(price_plan_id) ON DELETE CASCADE;

--
-- Name: price_rules fk_price_rules_ticket_type; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.price_rules
    ADD CONSTRAINT fk_price_rules_ticket_type FOREIGN KEY (ticket_type_id) REFERENCES catalog.ticket_types(ticket_type_id) ON DELETE SET NULL;

--
-- Name: price_rules fk_price_rules_vehicle_type; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.price_rules
    ADD CONSTRAINT fk_price_rules_vehicle_type FOREIGN KEY (vehicle_type_id) REFERENCES catalog.vehicle_types(vehicle_type_id) ON DELETE RESTRICT;

--
-- Name: ticket_types fk_ticket_types_organization; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.ticket_types
    ADD CONSTRAINT fk_ticket_types_organization FOREIGN KEY (organization_id) REFERENCES iam.organizations(organization_id);

--
-- Name: vehicle_types fk_vehicle_types_canonical; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.vehicle_types
    ADD CONSTRAINT fk_vehicle_types_canonical FOREIGN KEY (canonical_vehicle_type_id) REFERENCES catalog.vehicle_types(vehicle_type_id);

--
-- Name: vehicle_types fk_vehicle_types_organization; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.vehicle_types
    ADD CONSTRAINT fk_vehicle_types_organization FOREIGN KEY (organization_id) REFERENCES iam.organizations(organization_id);

--
-- Name: vouchers fk_vouchers_organization; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.vouchers
    ADD CONSTRAINT fk_vouchers_organization FOREIGN KEY (organization_id) REFERENCES iam.organizations(organization_id) ON DELETE RESTRICT;

--
-- Name: vouchers fk_vouchers_parking_lot; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.vouchers
    ADD CONSTRAINT fk_vouchers_parking_lot FOREIGN KEY (parking_lot_id) REFERENCES parking.parking_lots(parking_lot_id) ON DELETE RESTRICT;

--
-- Name: parking_lot_ticket_type_enrollments parking_lot_ticket_type_enrol_organization_id_parking_lot__fkey; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.parking_lot_ticket_type_enrollments
    ADD CONSTRAINT parking_lot_ticket_type_enrol_organization_id_parking_lot__fkey FOREIGN KEY (organization_id, parking_lot_id) REFERENCES parking.parking_lots(organization_id, parking_lot_id) ON DELETE CASCADE;

--
-- Name: parking_lot_ticket_type_enrollments parking_lot_ticket_type_enrol_organization_id_ticket_type__fkey; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.parking_lot_ticket_type_enrollments
    ADD CONSTRAINT parking_lot_ticket_type_enrol_organization_id_ticket_type__fkey FOREIGN KEY (organization_id, ticket_type_id) REFERENCES catalog.ticket_types(organization_id, ticket_type_id) ON DELETE CASCADE;

--
-- Name: parking_lot_vehicle_type_enrollments parking_lot_vehicle_type_enro_organization_id_parking_lot__fkey; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.parking_lot_vehicle_type_enrollments
    ADD CONSTRAINT parking_lot_vehicle_type_enro_organization_id_parking_lot__fkey FOREIGN KEY (organization_id, parking_lot_id) REFERENCES parking.parking_lots(organization_id, parking_lot_id) ON DELETE CASCADE;

--
-- Name: parking_lot_vehicle_type_enrollments parking_lot_vehicle_type_enro_organization_id_vehicle_type_fkey; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.parking_lot_vehicle_type_enrollments
    ADD CONSTRAINT parking_lot_vehicle_type_enro_organization_id_vehicle_type_fkey FOREIGN KEY (organization_id, vehicle_type_id) REFERENCES catalog.vehicle_types(organization_id, vehicle_type_id) ON DELETE CASCADE;

--
-- Name: price_plans price_plans_source_catalog_id_fkey; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.price_plans
    ADD CONSTRAINT price_plans_source_catalog_id_fkey FOREIGN KEY (source_catalog_id) REFERENCES catalog.price_plans(price_plan_id);

--
-- Name: price_rules price_rules_source_catalog_id_fkey; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.price_rules
    ADD CONSTRAINT price_rules_source_catalog_id_fkey FOREIGN KEY (source_catalog_id) REFERENCES catalog.price_rules(price_rule_id);

--
-- Name: ticket_types ticket_types_source_catalog_id_fkey; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.ticket_types
    ADD CONSTRAINT ticket_types_source_catalog_id_fkey FOREIGN KEY (source_catalog_id) REFERENCES catalog.ticket_types(ticket_type_id);

--
-- Name: vehicle_types vehicle_types_source_catalog_id_fkey; Type: FK CONSTRAINT; Schema: catalog; Owner: -
--

ALTER TABLE ONLY catalog.vehicle_types
    ADD CONSTRAINT vehicle_types_source_catalog_id_fkey FOREIGN KEY (source_catalog_id) REFERENCES catalog.vehicle_types(vehicle_type_id);

--
-- Name: devices fk_devices_lane; Type: FK CONSTRAINT; Schema: hardware; Owner: -
--

ALTER TABLE ONLY hardware.devices
    ADD CONSTRAINT fk_devices_lane FOREIGN KEY (lane_id) REFERENCES parking.lanes(lane_id) ON DELETE SET NULL;

--
-- Name: devices fk_devices_parking_lot; Type: FK CONSTRAINT; Schema: hardware; Owner: -
--

ALTER TABLE ONLY hardware.devices
    ADD CONSTRAINT fk_devices_parking_lot FOREIGN KEY (parking_lot_id) REFERENCES parking.parking_lots(parking_lot_id) ON DELETE CASCADE;

--
-- Name: account_deletion_cleanup_items account_deletion_cleanup_items_organization_id_fkey; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.account_deletion_cleanup_items
    ADD CONSTRAINT account_deletion_cleanup_items_organization_id_fkey FOREIGN KEY (organization_id) REFERENCES iam.organizations(organization_id) ON DELETE RESTRICT;

--
-- Name: account_deletion_cleanup_items account_deletion_cleanup_items_request_id_fkey; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.account_deletion_cleanup_items
    ADD CONSTRAINT account_deletion_cleanup_items_request_id_fkey FOREIGN KEY (request_id) REFERENCES iam.account_deletion_requests(request_id) ON DELETE CASCADE;

--
-- Name: account_deletion_organization_scopes account_deletion_organization_scopes_organization_id_fkey; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.account_deletion_organization_scopes
    ADD CONSTRAINT account_deletion_organization_scopes_organization_id_fkey FOREIGN KEY (organization_id) REFERENCES iam.organizations(organization_id) ON DELETE RESTRICT;

--
-- Name: account_deletion_organization_scopes account_deletion_organization_scopes_request_id_fkey; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.account_deletion_organization_scopes
    ADD CONSTRAINT account_deletion_organization_scopes_request_id_fkey FOREIGN KEY (request_id) REFERENCES iam.account_deletion_requests(request_id) ON DELETE CASCADE;

--
-- Name: account_deletion_requests account_deletion_requests_account_id_fkey; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.account_deletion_requests
    ADD CONSTRAINT account_deletion_requests_account_id_fkey FOREIGN KEY (account_id) REFERENCES iam.accounts(account_id) ON DELETE RESTRICT;

--
-- Name: account_identities fk_account_identities_account; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.account_identities
    ADD CONSTRAINT fk_account_identities_account FOREIGN KEY (account_id) REFERENCES iam.accounts(account_id) ON DELETE CASCADE;

--
-- Name: account_status_history fk_account_status_history_account; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.account_status_history
    ADD CONSTRAINT fk_account_status_history_account FOREIGN KEY (account_id) REFERENCES iam.accounts(account_id) ON DELETE CASCADE;

--
-- Name: account_status_history fk_account_status_history_changed_by; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.account_status_history
    ADD CONSTRAINT fk_account_status_history_changed_by FOREIGN KEY (changed_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: accounts fk_accounts_created_by; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.accounts
    ADD CONSTRAINT fk_accounts_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: accounts fk_accounts_role; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.accounts
    ADD CONSTRAINT fk_accounts_role FOREIGN KEY (role_id) REFERENCES iam.roles(role_id) ON DELETE RESTRICT;

--
-- Name: accounts fk_accounts_updated_by; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.accounts
    ADD CONSTRAINT fk_accounts_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: accounts fk_accounts_user_profile; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.accounts
    ADD CONSTRAINT fk_accounts_user_profile FOREIGN KEY (user_profile_id) REFERENCES people.user_profiles(user_profile_id) ON DELETE RESTRICT;

--
-- Name: parking_lot_management_assignments fk_management_assignment_assigned_by; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.parking_lot_management_assignments
    ADD CONSTRAINT fk_management_assignment_assigned_by FOREIGN KEY (assigned_by) REFERENCES iam.accounts(account_id) ON DELETE RESTRICT;

--
-- Name: parking_lot_management_assignments fk_management_assignment_ended_by; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.parking_lot_management_assignments
    ADD CONSTRAINT fk_management_assignment_ended_by FOREIGN KEY (ended_by) REFERENCES iam.accounts(account_id) ON DELETE RESTRICT;

--
-- Name: parking_lot_management_assignments fk_management_assignment_lot_tenant; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.parking_lot_management_assignments
    ADD CONSTRAINT fk_management_assignment_lot_tenant FOREIGN KEY (organization_id, parking_lot_id) REFERENCES parking.parking_lots(organization_id, parking_lot_id) ON DELETE RESTRICT;

--
-- Name: parking_lot_management_assignments fk_management_assignment_manager; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.parking_lot_management_assignments
    ADD CONSTRAINT fk_management_assignment_manager FOREIGN KEY (manager_account_id) REFERENCES iam.accounts(account_id) ON DELETE RESTRICT;

--
-- Name: parking_lot_management_assignments fk_management_assignment_organization; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.parking_lot_management_assignments
    ADD CONSTRAINT fk_management_assignment_organization FOREIGN KEY (organization_id) REFERENCES iam.organizations(organization_id) ON DELETE RESTRICT;

--
-- Name: member_parking_lot_scopes fk_member_parking_lot_scopes_membership; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.member_parking_lot_scopes
    ADD CONSTRAINT fk_member_parking_lot_scopes_membership FOREIGN KEY (organization_membership_id) REFERENCES iam.organization_memberships(organization_membership_id) ON DELETE CASCADE;

--
-- Name: member_parking_lot_scopes fk_member_parking_lot_scopes_parking_lot; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.member_parking_lot_scopes
    ADD CONSTRAINT fk_member_parking_lot_scopes_parking_lot FOREIGN KEY (parking_lot_id) REFERENCES parking.parking_lots(parking_lot_id) ON DELETE CASCADE;

--
-- Name: organization_memberships fk_organization_memberships_account; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.organization_memberships
    ADD CONSTRAINT fk_organization_memberships_account FOREIGN KEY (account_id) REFERENCES iam.accounts(account_id) ON DELETE RESTRICT;

--
-- Name: organization_memberships fk_organization_memberships_organization; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.organization_memberships
    ADD CONSTRAINT fk_organization_memberships_organization FOREIGN KEY (organization_id) REFERENCES iam.organizations(organization_id) ON DELETE CASCADE;

--
-- Name: organizations fk_organizations_closed_by; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.organizations
    ADD CONSTRAINT fk_organizations_closed_by FOREIGN KEY (closed_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: organizations fk_organizations_closure_request; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.organizations
    ADD CONSTRAINT fk_organizations_closure_request FOREIGN KEY (closure_request_id) REFERENCES iam.account_deletion_requests(request_id) ON DELETE SET NULL;

--
-- Name: permissions fk_permissions_action; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.permissions
    ADD CONSTRAINT fk_permissions_action FOREIGN KEY (action_id) REFERENCES iam.permission_actions(action_id) ON DELETE RESTRICT;

--
-- Name: permissions fk_permissions_created_by; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.permissions
    ADD CONSTRAINT fk_permissions_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: permissions fk_permissions_module; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.permissions
    ADD CONSTRAINT fk_permissions_module FOREIGN KEY (module_id) REFERENCES iam.permission_modules(module_id) ON DELETE RESTRICT;

--
-- Name: permissions fk_permissions_scope; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.permissions
    ADD CONSTRAINT fk_permissions_scope FOREIGN KEY (scope_id) REFERENCES iam.permission_scopes(scope_id) ON DELETE RESTRICT;

--
-- Name: permissions fk_permissions_updated_by; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.permissions
    ADD CONSTRAINT fk_permissions_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: role_permissions fk_role_permissions_permission; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.role_permissions
    ADD CONSTRAINT fk_role_permissions_permission FOREIGN KEY (permission_id) REFERENCES iam.permissions(permission_id) ON DELETE CASCADE;

--
-- Name: role_permissions fk_role_permissions_role; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.role_permissions
    ADD CONSTRAINT fk_role_permissions_role FOREIGN KEY (role_id) REFERENCES iam.roles(role_id) ON DELETE CASCADE;

--
-- Name: roles fk_roles_created_by; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.roles
    ADD CONSTRAINT fk_roles_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: roles fk_roles_updated_by; Type: FK CONSTRAINT; Schema: iam; Owner: -
--

ALTER TABLE ONLY iam.roles
    ADD CONSTRAINT fk_roles_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: broadcast_announcements fk_broadcast_announcements_created_by; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.broadcast_announcements
    ADD CONSTRAINT fk_broadcast_announcements_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: broadcast_announcements fk_broadcast_announcements_updated_by; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.broadcast_announcements
    ADD CONSTRAINT fk_broadcast_announcements_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: notifications fk_notifications_account; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.notifications
    ADD CONSTRAINT fk_notifications_account FOREIGN KEY (account_id) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: notifications fk_notifications_broadcast_announcement; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.notifications
    ADD CONSTRAINT fk_notifications_broadcast_announcement FOREIGN KEY (broadcast_id) REFERENCES notification.broadcast_announcements(broadcast_id) ON DELETE SET NULL;

--
-- Name: notifications fk_notifications_created_by; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.notifications
    ADD CONSTRAINT fk_notifications_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: notifications fk_notifications_updated_by; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.notifications
    ADD CONSTRAINT fk_notifications_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: user_guide_audiences fk_user_guide_audiences_created_by; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_audiences
    ADD CONSTRAINT fk_user_guide_audiences_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: user_guide_audiences fk_user_guide_audiences_permission; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_audiences
    ADD CONSTRAINT fk_user_guide_audiences_permission FOREIGN KEY (permission_id) REFERENCES iam.permissions(permission_id) ON DELETE RESTRICT;

--
-- Name: user_guide_audiences fk_user_guide_audiences_role; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_audiences
    ADD CONSTRAINT fk_user_guide_audiences_role FOREIGN KEY (role_id) REFERENCES iam.roles(role_id) ON DELETE RESTRICT;

--
-- Name: user_guide_audiences fk_user_guide_audiences_version; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_audiences
    ADD CONSTRAINT fk_user_guide_audiences_version FOREIGN KEY (guide_version_id) REFERENCES notification.user_guide_versions(guide_version_id) ON DELETE CASCADE;

--
-- Name: user_guide_features fk_user_guide_features_created_by; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_features
    ADD CONSTRAINT fk_user_guide_features_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: user_guide_features fk_user_guide_features_updated_by; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_features
    ADD CONSTRAINT fk_user_guide_features_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: user_guide_journey_step_configs fk_user_guide_journey_step_config_linked_guide; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_journey_step_configs
    ADD CONSTRAINT fk_user_guide_journey_step_config_linked_guide FOREIGN KEY (linked_guide_id) REFERENCES notification.user_guides(guide_id) ON DELETE RESTRICT;

--
-- Name: user_guide_journey_step_configs fk_user_guide_journey_step_config_step; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_journey_step_configs
    ADD CONSTRAINT fk_user_guide_journey_step_config_step FOREIGN KEY (step_id) REFERENCES notification.user_guide_steps(step_id) ON DELETE CASCADE;

--
-- Name: user_guide_journey_step_configs fk_user_guide_journey_step_config_version; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_journey_step_configs
    ADD CONSTRAINT fk_user_guide_journey_step_config_version FOREIGN KEY (guide_version_id) REFERENCES notification.user_guide_versions(guide_version_id) ON DELETE CASCADE;

--
-- Name: user_guide_steps fk_user_guide_steps_version; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_steps
    ADD CONSTRAINT fk_user_guide_steps_version FOREIGN KEY (guide_version_id) REFERENCES notification.user_guide_versions(guide_version_id) ON DELETE CASCADE;

--
-- Name: user_guide_user_states fk_user_guide_user_states_account; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_user_states
    ADD CONSTRAINT fk_user_guide_user_states_account FOREIGN KEY (account_id) REFERENCES iam.accounts(account_id) ON DELETE RESTRICT;

--
-- Name: user_guide_user_states fk_user_guide_user_states_created_by; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_user_states
    ADD CONSTRAINT fk_user_guide_user_states_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: user_guide_user_states fk_user_guide_user_states_current_step; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_user_states
    ADD CONSTRAINT fk_user_guide_user_states_current_step FOREIGN KEY (current_step_id) REFERENCES notification.user_guide_steps(step_id) ON DELETE SET NULL;

--
-- Name: user_guide_user_states fk_user_guide_user_states_guide; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_user_states
    ADD CONSTRAINT fk_user_guide_user_states_guide FOREIGN KEY (guide_id) REFERENCES notification.user_guides(guide_id) ON DELETE RESTRICT;

--
-- Name: user_guide_user_states fk_user_guide_user_states_updated_by; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_user_states
    ADD CONSTRAINT fk_user_guide_user_states_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: user_guide_versions fk_user_guide_versions_created_by; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_versions
    ADD CONSTRAINT fk_user_guide_versions_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: user_guide_versions fk_user_guide_versions_guide; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_versions
    ADD CONSTRAINT fk_user_guide_versions_guide FOREIGN KEY (guide_id) REFERENCES notification.user_guides(guide_id) ON DELETE CASCADE;

--
-- Name: user_guide_versions fk_user_guide_versions_published_by; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_versions
    ADD CONSTRAINT fk_user_guide_versions_published_by FOREIGN KEY (published_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: user_guide_versions fk_user_guide_versions_updated_by; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guide_versions
    ADD CONSTRAINT fk_user_guide_versions_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: user_guides fk_user_guides_created_by; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guides
    ADD CONSTRAINT fk_user_guides_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: user_guides fk_user_guides_feature; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guides
    ADD CONSTRAINT fk_user_guides_feature FOREIGN KEY (feature_id) REFERENCES notification.user_guide_features(feature_id) ON DELETE RESTRICT;

--
-- Name: user_guides fk_user_guides_updated_by; Type: FK CONSTRAINT; Schema: notification; Owner: -
--

ALTER TABLE ONLY notification.user_guides
    ADD CONSTRAINT fk_user_guides_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: avatar_approval_policies avatar_approval_policies_created_by_fkey; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.avatar_approval_policies
    ADD CONSTRAINT avatar_approval_policies_created_by_fkey FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id);

--
-- Name: avatar_approval_policies avatar_approval_policies_updated_by_fkey; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.avatar_approval_policies
    ADD CONSTRAINT avatar_approval_policies_updated_by_fkey FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id);

--
-- Name: chat_messages chat_messages_context_ticket_id_fkey; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.chat_messages
    ADD CONSTRAINT chat_messages_context_ticket_id_fkey FOREIGN KEY (context_ticket_id) REFERENCES operations.support_tickets(support_ticket_id) ON DELETE SET NULL;

--
-- Name: approval_requests fk_approval_requests_approved_by; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.approval_requests
    ADD CONSTRAINT fk_approval_requests_approved_by FOREIGN KEY (approved_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: approval_requests fk_approval_requests_created_by; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.approval_requests
    ADD CONSTRAINT fk_approval_requests_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: approval_requests fk_approval_requests_requested_by; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.approval_requests
    ADD CONSTRAINT fk_approval_requests_requested_by FOREIGN KEY (requested_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: approval_requests fk_approval_requests_updated_by; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.approval_requests
    ADD CONSTRAINT fk_approval_requests_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: chat_message_attachments fk_chat_attachments_message; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.chat_message_attachments
    ADD CONSTRAINT fk_chat_attachments_message FOREIGN KEY (message_id) REFERENCES operations.chat_messages(message_id) ON DELETE CASCADE;

--
-- Name: chat_conversations fk_chat_conversations_assigned_to; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.chat_conversations
    ADD CONSTRAINT fk_chat_conversations_assigned_to FOREIGN KEY (assigned_to) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: chat_conversations fk_chat_conversations_customer; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.chat_conversations
    ADD CONSTRAINT fk_chat_conversations_customer FOREIGN KEY (customer_id) REFERENCES people.customers(customer_id) ON DELETE SET NULL;

--
-- Name: chat_conversations fk_chat_conversations_last_message; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.chat_conversations
    ADD CONSTRAINT fk_chat_conversations_last_message FOREIGN KEY (last_message_id) REFERENCES operations.chat_messages(message_id) ON DELETE SET NULL;

--
-- Name: chat_conversations fk_chat_conversations_organization; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.chat_conversations
    ADD CONSTRAINT fk_chat_conversations_organization FOREIGN KEY (organization_id) REFERENCES iam.organizations(organization_id) ON DELETE SET NULL;

--
-- Name: chat_conversations fk_chat_conversations_owner_account; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.chat_conversations
    ADD CONSTRAINT fk_chat_conversations_owner_account FOREIGN KEY (owner_account_id) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: chat_conversations fk_chat_conversations_support_ticket; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.chat_conversations
    ADD CONSTRAINT fk_chat_conversations_support_ticket FOREIGN KEY (support_ticket_id) REFERENCES operations.support_tickets(support_ticket_id) ON DELETE SET NULL;

--
-- Name: chat_conversation_members fk_chat_members_account; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.chat_conversation_members
    ADD CONSTRAINT fk_chat_members_account FOREIGN KEY (account_id) REFERENCES iam.accounts(account_id) ON DELETE CASCADE;

--
-- Name: chat_conversation_members fk_chat_members_conversation; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.chat_conversation_members
    ADD CONSTRAINT fk_chat_members_conversation FOREIGN KEY (conversation_id) REFERENCES operations.chat_conversations(conversation_id) ON DELETE CASCADE;

--
-- Name: chat_conversation_members fk_chat_members_last_read_message; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.chat_conversation_members
    ADD CONSTRAINT fk_chat_members_last_read_message FOREIGN KEY (last_read_message_id) REFERENCES operations.chat_messages(message_id) ON DELETE SET NULL;

--
-- Name: chat_messages fk_chat_messages_conversation; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.chat_messages
    ADD CONSTRAINT fk_chat_messages_conversation FOREIGN KEY (conversation_id) REFERENCES operations.chat_conversations(conversation_id) ON DELETE CASCADE;

--
-- Name: chat_messages fk_chat_messages_reply_to; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.chat_messages
    ADD CONSTRAINT fk_chat_messages_reply_to FOREIGN KEY (reply_to_message_id) REFERENCES operations.chat_messages(message_id) ON DELETE SET NULL;

--
-- Name: chat_messages fk_chat_messages_sender; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.chat_messages
    ADD CONSTRAINT fk_chat_messages_sender FOREIGN KEY (sender_account_id) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: chat_messages fk_chat_messages_support_ticket_event; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.chat_messages
    ADD CONSTRAINT fk_chat_messages_support_ticket_event FOREIGN KEY (support_ticket_event_id) REFERENCES operations.support_ticket_events(event_id) ON DELETE SET NULL;

--
-- Name: guest_support_requests fk_guest_support_category; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.guest_support_requests
    ADD CONSTRAINT fk_guest_support_category FOREIGN KEY (category_id) REFERENCES operations.support_ticket_categories(category_id) ON DELETE RESTRICT;

--
-- Name: employee_roster_rules fk_roster_rules_created_by; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.employee_roster_rules
    ADD CONSTRAINT fk_roster_rules_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: employee_roster_rules fk_roster_rules_employee; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.employee_roster_rules
    ADD CONSTRAINT fk_roster_rules_employee FOREIGN KEY (employee_id) REFERENCES people.employees(employee_id) ON DELETE RESTRICT;

--
-- Name: employee_roster_rules fk_roster_rules_gate; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.employee_roster_rules
    ADD CONSTRAINT fk_roster_rules_gate FOREIGN KEY (preferred_gate_id) REFERENCES parking.gates(gate_id) ON DELETE RESTRICT;

--
-- Name: employee_roster_rules fk_roster_rules_parking_lot; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.employee_roster_rules
    ADD CONSTRAINT fk_roster_rules_parking_lot FOREIGN KEY (parking_lot_id) REFERENCES parking.parking_lots(parking_lot_id) ON DELETE RESTRICT;

--
-- Name: employee_roster_rules fk_roster_rules_updated_by; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.employee_roster_rules
    ADD CONSTRAINT fk_roster_rules_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: shift_assignments fk_shift_assignment_employee_lot_assignment; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shift_assignments
    ADD CONSTRAINT fk_shift_assignment_employee_lot_assignment FOREIGN KEY (employee_parking_lot_assignment_id) REFERENCES people.employee_parking_lot_assignments(assignment_id) ON DELETE RESTRICT;

--
-- Name: shift_assignments fk_shift_assignments_created_by; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shift_assignments
    ADD CONSTRAINT fk_shift_assignments_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: shift_assignments fk_shift_assignments_employee; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shift_assignments
    ADD CONSTRAINT fk_shift_assignments_employee FOREIGN KEY (employee_id) REFERENCES people.employees(employee_id) ON DELETE RESTRICT;

--
-- Name: shift_assignments fk_shift_assignments_gate; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shift_assignments
    ADD CONSTRAINT fk_shift_assignments_gate FOREIGN KEY (gate_id) REFERENCES parking.gates(gate_id) ON DELETE RESTRICT;

--
-- Name: shift_assignments fk_shift_assignments_shift; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shift_assignments
    ADD CONSTRAINT fk_shift_assignments_shift FOREIGN KEY (shift_id) REFERENCES operations.shifts(shift_id) ON DELETE CASCADE;

--
-- Name: shift_assignments fk_shift_assignments_updated_by; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shift_assignments
    ADD CONSTRAINT fk_shift_assignments_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: shift_templates fk_shift_templates_created_by; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shift_templates
    ADD CONSTRAINT fk_shift_templates_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: shift_templates fk_shift_templates_parking_lot; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shift_templates
    ADD CONSTRAINT fk_shift_templates_parking_lot FOREIGN KEY (parking_lot_id) REFERENCES parking.parking_lots(parking_lot_id) ON DELETE RESTRICT;

--
-- Name: shift_templates fk_shift_templates_updated_by; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shift_templates
    ADD CONSTRAINT fk_shift_templates_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: shifts fk_shifts_approved_by; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shifts
    ADD CONSTRAINT fk_shifts_approved_by FOREIGN KEY (approved_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: shifts fk_shifts_cancelled_by; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shifts
    ADD CONSTRAINT fk_shifts_cancelled_by FOREIGN KEY (cancelled_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: shifts fk_shifts_closed_by; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shifts
    ADD CONSTRAINT fk_shifts_closed_by FOREIGN KEY (closed_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: shifts fk_shifts_created_by; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shifts
    ADD CONSTRAINT fk_shifts_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: shifts fk_shifts_opened_by; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shifts
    ADD CONSTRAINT fk_shifts_opened_by FOREIGN KEY (opened_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: shifts fk_shifts_parking_lot; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shifts
    ADD CONSTRAINT fk_shifts_parking_lot FOREIGN KEY (parking_lot_id) REFERENCES parking.parking_lots(parking_lot_id) ON DELETE RESTRICT;

--
-- Name: shifts fk_shifts_template; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shifts
    ADD CONSTRAINT fk_shifts_template FOREIGN KEY (shift_template_id) REFERENCES operations.shift_templates(shift_template_id) ON DELETE RESTRICT;

--
-- Name: shifts fk_shifts_updated_by; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.shifts
    ADD CONSTRAINT fk_shifts_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: support_ticket_events fk_support_ticket_events_actor; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_ticket_events
    ADD CONSTRAINT fk_support_ticket_events_actor FOREIGN KEY (actor_account_id) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: support_ticket_events fk_support_ticket_events_conversation; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_ticket_events
    ADD CONSTRAINT fk_support_ticket_events_conversation FOREIGN KEY (conversation_id) REFERENCES operations.chat_conversations(conversation_id) ON DELETE CASCADE;

--
-- Name: support_ticket_events fk_support_ticket_events_ticket; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_ticket_events
    ADD CONSTRAINT fk_support_ticket_events_ticket FOREIGN KEY (support_ticket_id) REFERENCES operations.support_tickets(support_ticket_id) ON DELETE CASCADE;

--
-- Name: support_tickets fk_support_tickets_assigned_to; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_tickets
    ADD CONSTRAINT fk_support_tickets_assigned_to FOREIGN KEY (assigned_to) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: support_tickets fk_support_tickets_category; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_tickets
    ADD CONSTRAINT fk_support_tickets_category FOREIGN KEY (category_id) REFERENCES operations.support_ticket_categories(category_id) ON DELETE RESTRICT;

--
-- Name: support_tickets fk_support_tickets_closed_by; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_tickets
    ADD CONSTRAINT fk_support_tickets_closed_by FOREIGN KEY (closed_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: support_tickets fk_support_tickets_organization; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_tickets
    ADD CONSTRAINT fk_support_tickets_organization FOREIGN KEY (organization_id) REFERENCES iam.organizations(organization_id) ON DELETE SET NULL;

--
-- Name: support_tickets fk_support_tickets_parking_lot; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_tickets
    ADD CONSTRAINT fk_support_tickets_parking_lot FOREIGN KEY (parking_lot_id) REFERENCES parking.parking_lots(parking_lot_id) ON DELETE SET NULL;

--
-- Name: support_tickets fk_support_tickets_requester_account; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_tickets
    ADD CONSTRAINT fk_support_tickets_requester_account FOREIGN KEY (requester_account_id) REFERENCES iam.accounts(account_id) ON DELETE RESTRICT;

--
-- Name: support_tickets fk_support_tickets_source_conversation; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_tickets
    ADD CONSTRAINT fk_support_tickets_source_conversation FOREIGN KEY (source_conversation_id) REFERENCES operations.chat_conversations(conversation_id) ON DELETE SET NULL;

--
-- Name: support_tickets fk_support_tickets_source_message; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_tickets
    ADD CONSTRAINT fk_support_tickets_source_message FOREIGN KEY (source_message_id) REFERENCES operations.chat_messages(message_id) ON DELETE SET NULL;

--
-- Name: parking_lot_work_queue fk_work_queue_assignee; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.parking_lot_work_queue
    ADD CONSTRAINT fk_work_queue_assignee FOREIGN KEY (current_assignee) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: parking_lot_work_queue fk_work_queue_handled_by; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.parking_lot_work_queue
    ADD CONSTRAINT fk_work_queue_handled_by FOREIGN KEY (handled_by) REFERENCES iam.accounts(account_id) ON DELETE RESTRICT;

--
-- Name: parking_lot_work_queue fk_work_queue_lot_tenant; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.parking_lot_work_queue
    ADD CONSTRAINT fk_work_queue_lot_tenant FOREIGN KEY (organization_id, parking_lot_id) REFERENCES parking.parking_lots(organization_id, parking_lot_id) ON DELETE RESTRICT;

--
-- Name: parking_lot_work_queue fk_work_queue_organization; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.parking_lot_work_queue
    ADD CONSTRAINT fk_work_queue_organization FOREIGN KEY (organization_id) REFERENCES iam.organizations(organization_id) ON DELETE RESTRICT;

--
-- Name: onboarding_approval_policies onboarding_approval_policies_created_by_fkey; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.onboarding_approval_policies
    ADD CONSTRAINT onboarding_approval_policies_created_by_fkey FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id);

--
-- Name: onboarding_approval_policies onboarding_approval_policies_updated_by_fkey; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.onboarding_approval_policies
    ADD CONSTRAINT onboarding_approval_policies_updated_by_fkey FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id);

--
-- Name: support_ticket_category_permissions support_ticket_category_permissions_category_id_fkey; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_ticket_category_permissions
    ADD CONSTRAINT support_ticket_category_permissions_category_id_fkey FOREIGN KEY (category_id) REFERENCES operations.support_ticket_categories(category_id) ON DELETE CASCADE;

--
-- Name: support_ticket_category_permissions support_ticket_category_permissions_created_by_fkey; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_ticket_category_permissions
    ADD CONSTRAINT support_ticket_category_permissions_created_by_fkey FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: support_ticket_category_permissions support_ticket_category_permissions_permission_id_fkey; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_ticket_category_permissions
    ADD CONSTRAINT support_ticket_category_permissions_permission_id_fkey FOREIGN KEY (permission_id) REFERENCES iam.permissions(permission_id) ON DELETE CASCADE;

--
-- Name: support_ticket_conversation_links support_ticket_conversation_links_conversation_id_fkey; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_ticket_conversation_links
    ADD CONSTRAINT support_ticket_conversation_links_conversation_id_fkey FOREIGN KEY (conversation_id) REFERENCES operations.chat_conversations(conversation_id) ON DELETE CASCADE;

--
-- Name: support_ticket_conversation_links support_ticket_conversation_links_linked_by_account_id_fkey; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_ticket_conversation_links
    ADD CONSTRAINT support_ticket_conversation_links_linked_by_account_id_fkey FOREIGN KEY (linked_by_account_id) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: support_ticket_conversation_links support_ticket_conversation_links_support_ticket_id_fkey; Type: FK CONSTRAINT; Schema: operations; Owner: -
--

ALTER TABLE ONLY operations.support_ticket_conversation_links
    ADD CONSTRAINT support_ticket_conversation_links_support_ticket_id_fkey FOREIGN KEY (support_ticket_id) REFERENCES operations.support_tickets(support_ticket_id) ON DELETE CASCADE;

--
-- Name: check_in_space_holds check_in_space_holds_card_id_fkey; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.check_in_space_holds
    ADD CONSTRAINT check_in_space_holds_card_id_fkey FOREIGN KEY (card_id) REFERENCES access_control.cards(card_id) ON DELETE RESTRICT;

--
-- Name: check_in_space_holds check_in_space_holds_consumed_session_id_fkey; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.check_in_space_holds
    ADD CONSTRAINT check_in_space_holds_consumed_session_id_fkey FOREIGN KEY (consumed_session_id) REFERENCES parking.parking_sessions(parking_session_id) ON DELETE RESTRICT;

--
-- Name: check_in_space_holds check_in_space_holds_customer_reservation_id_fkey; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.check_in_space_holds
    ADD CONSTRAINT check_in_space_holds_customer_reservation_id_fkey FOREIGN KEY (customer_reservation_id) REFERENCES parking.customer_reservations(reservation_id) ON DELETE RESTRICT;

--
-- Name: check_in_space_holds check_in_space_holds_lane_id_fkey; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.check_in_space_holds
    ADD CONSTRAINT check_in_space_holds_lane_id_fkey FOREIGN KEY (lane_id) REFERENCES parking.lanes(lane_id) ON DELETE RESTRICT;

--
-- Name: check_in_space_holds check_in_space_holds_operator_account_id_fkey; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.check_in_space_holds
    ADD CONSTRAINT check_in_space_holds_operator_account_id_fkey FOREIGN KEY (operator_account_id) REFERENCES iam.accounts(account_id) ON DELETE RESTRICT;

--
-- Name: check_in_space_holds check_in_space_holds_parking_lot_id_fkey; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.check_in_space_holds
    ADD CONSTRAINT check_in_space_holds_parking_lot_id_fkey FOREIGN KEY (parking_lot_id) REFERENCES parking.parking_lots(parking_lot_id) ON DELETE RESTRICT;

--
-- Name: check_in_space_holds check_in_space_holds_parking_space_id_fkey; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.check_in_space_holds
    ADD CONSTRAINT check_in_space_holds_parking_space_id_fkey FOREIGN KEY (parking_space_id) REFERENCES parking.parking_spaces(parking_space_id) ON DELETE RESTRICT;

--
-- Name: check_in_space_holds check_in_space_holds_subscription_id_fkey; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.check_in_space_holds
    ADD CONSTRAINT check_in_space_holds_subscription_id_fkey FOREIGN KEY (subscription_id) REFERENCES access_control.subscriptions(subscription_id) ON DELETE RESTRICT;

--
-- Name: check_in_space_holds check_in_space_holds_vehicle_type_id_fkey; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.check_in_space_holds
    ADD CONSTRAINT check_in_space_holds_vehicle_type_id_fkey FOREIGN KEY (vehicle_type_id) REFERENCES catalog.vehicle_types(vehicle_type_id) ON DELETE RESTRICT;

--
-- Name: check_in_space_holds check_in_space_holds_zone_id_fkey; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.check_in_space_holds
    ADD CONSTRAINT check_in_space_holds_zone_id_fkey FOREIGN KEY (zone_id) REFERENCES parking.zones(zone_id) ON DELETE RESTRICT;

--
-- Name: customer_reservations customer_reservations_customer_id_fkey; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.customer_reservations
    ADD CONSTRAINT customer_reservations_customer_id_fkey FOREIGN KEY (customer_id) REFERENCES people.customers(customer_id);

--
-- Name: customer_reservations customer_reservations_invoice_id_fkey; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.customer_reservations
    ADD CONSTRAINT customer_reservations_invoice_id_fkey FOREIGN KEY (invoice_id) REFERENCES billing.invoices(invoice_id);

--
-- Name: customer_reservations customer_reservations_parking_lot_id_fkey; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.customer_reservations
    ADD CONSTRAINT customer_reservations_parking_lot_id_fkey FOREIGN KEY (parking_lot_id) REFERENCES parking.parking_lots(parking_lot_id);

--
-- Name: customer_reservations customer_reservations_parking_session_id_fkey; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.customer_reservations
    ADD CONSTRAINT customer_reservations_parking_session_id_fkey FOREIGN KEY (parking_session_id) REFERENCES parking.parking_sessions(parking_session_id);

--
-- Name: customer_reservations customer_reservations_parking_space_id_fkey; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.customer_reservations
    ADD CONSTRAINT customer_reservations_parking_space_id_fkey FOREIGN KEY (parking_space_id) REFERENCES parking.parking_spaces(parking_space_id);

--
-- Name: customer_reservations customer_reservations_vehicle_type_id_fkey; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.customer_reservations
    ADD CONSTRAINT customer_reservations_vehicle_type_id_fkey FOREIGN KEY (vehicle_type_id) REFERENCES catalog.vehicle_types(vehicle_type_id);

--
-- Name: customer_reservations customer_reservations_zone_id_fkey; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.customer_reservations
    ADD CONSTRAINT customer_reservations_zone_id_fkey FOREIGN KEY (zone_id) REFERENCES parking.zones(zone_id);

--
-- Name: gates fk_gates_zone; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.gates
    ADD CONSTRAINT fk_gates_zone FOREIGN KEY (zone_id) REFERENCES parking.zones(zone_id) ON DELETE CASCADE;

--
-- Name: lanes fk_lanes_gate; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.lanes
    ADD CONSTRAINT fk_lanes_gate FOREIGN KEY (gate_id) REFERENCES parking.gates(gate_id) ON DELETE RESTRICT;

--
-- Name: parking_space_layout_items fk_layout_items_vehicle_type; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_space_layout_items
    ADD CONSTRAINT fk_layout_items_vehicle_type FOREIGN KEY (vehicle_type_id) REFERENCES catalog.vehicle_types(vehicle_type_id) ON DELETE SET NULL;

--
-- Name: parking_events fk_parking_events_actor; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_events
    ADD CONSTRAINT fk_parking_events_actor FOREIGN KEY (actor_account_id) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: parking_events fk_parking_events_created_by; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_events
    ADD CONSTRAINT fk_parking_events_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: parking_events fk_parking_events_lane; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_events
    ADD CONSTRAINT fk_parking_events_lane FOREIGN KEY (lane_id) REFERENCES parking.lanes(lane_id) ON DELETE RESTRICT;

--
-- Name: parking_events fk_parking_events_session; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_events
    ADD CONSTRAINT fk_parking_events_session FOREIGN KEY (parking_session_id) REFERENCES parking.parking_sessions(parking_session_id) ON DELETE CASCADE;

--
-- Name: parking_events fk_parking_events_updated_by; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_events
    ADD CONSTRAINT fk_parking_events_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: parking_layout_elements fk_parking_layout_elements_version; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_layout_elements
    ADD CONSTRAINT fk_parking_layout_elements_version FOREIGN KEY (layout_version_id) REFERENCES parking.parking_layout_versions(layout_version_id) ON DELETE CASCADE;

--
-- Name: parking_layout_versions fk_parking_layout_versions_zone; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_layout_versions
    ADD CONSTRAINT fk_parking_layout_versions_zone FOREIGN KEY (zone_id) REFERENCES parking.zones(zone_id) ON DELETE CASCADE;

--
-- Name: parking_levels fk_parking_levels_parking_lot; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_levels
    ADD CONSTRAINT fk_parking_levels_parking_lot FOREIGN KEY (parking_lot_id) REFERENCES parking.parking_lots(parking_lot_id) ON DELETE CASCADE;

--
-- Name: parking_lot_reviews fk_parking_lot_reviews_customer; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_lot_reviews
    ADD CONSTRAINT fk_parking_lot_reviews_customer FOREIGN KEY (customer_id) REFERENCES people.customers(customer_id) ON DELETE RESTRICT;

--
-- Name: parking_lot_reviews fk_parking_lot_reviews_lot_tenant; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_lot_reviews
    ADD CONSTRAINT fk_parking_lot_reviews_lot_tenant FOREIGN KEY (organization_id, parking_lot_id) REFERENCES parking.parking_lots(organization_id, parking_lot_id) ON DELETE RESTRICT;

--
-- Name: parking_lot_reviews fk_parking_lot_reviews_payment; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_lot_reviews
    ADD CONSTRAINT fk_parking_lot_reviews_payment FOREIGN KEY (source_payment_id) REFERENCES billing.payments(payment_id) ON DELETE RESTRICT;

--
-- Name: parking_lot_reviews fk_parking_lot_reviews_session; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_lot_reviews
    ADD CONSTRAINT fk_parking_lot_reviews_session FOREIGN KEY (source_parking_session_id) REFERENCES parking.parking_sessions(parking_session_id) ON DELETE RESTRICT;

--
-- Name: parking_lots fk_parking_lots_current_ward; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_lots
    ADD CONSTRAINT fk_parking_lots_current_ward FOREIGN KEY (current_ward_code) REFERENCES reference.wards(code);

--
-- Name: parking_lots fk_parking_lots_legacy_ward; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_lots
    ADD CONSTRAINT fk_parking_lots_legacy_ward FOREIGN KEY (legacy_ward_code) REFERENCES reference.legacy_wards(code);

--
-- Name: parking_lots fk_parking_lots_organization; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_lots
    ADD CONSTRAINT fk_parking_lots_organization FOREIGN KEY (organization_id) REFERENCES iam.organizations(organization_id) ON DELETE RESTRICT;

--
-- Name: parking_sessions fk_parking_sessions_card; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_sessions
    ADD CONSTRAINT fk_parking_sessions_card FOREIGN KEY (card_id) REFERENCES access_control.cards(card_id) ON DELETE RESTRICT;

--
-- Name: parking_sessions fk_parking_sessions_customer; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_sessions
    ADD CONSTRAINT fk_parking_sessions_customer FOREIGN KEY (customer_id) REFERENCES people.customers(customer_id) ON DELETE SET NULL;

--
-- Name: parking_sessions fk_parking_sessions_parking_lot; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_sessions
    ADD CONSTRAINT fk_parking_sessions_parking_lot FOREIGN KEY (parking_lot_id) REFERENCES parking.parking_lots(parking_lot_id) ON DELETE RESTRICT;

--
-- Name: parking_sessions fk_parking_sessions_space; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_sessions
    ADD CONSTRAINT fk_parking_sessions_space FOREIGN KEY (parking_space_id) REFERENCES parking.parking_spaces(parking_space_id) ON DELETE SET NULL;

--
-- Name: parking_sessions fk_parking_sessions_subscription; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_sessions
    ADD CONSTRAINT fk_parking_sessions_subscription FOREIGN KEY (subscription_id) REFERENCES access_control.subscriptions(subscription_id) ON DELETE SET NULL;

--
-- Name: parking_sessions fk_parking_sessions_vehicle; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_sessions
    ADD CONSTRAINT fk_parking_sessions_vehicle FOREIGN KEY (customer_vehicle_id) REFERENCES people.customer_vehicles(customer_vehicle_id) ON DELETE SET NULL;

--
-- Name: parking_sessions fk_parking_sessions_vehicle_type; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_sessions
    ADD CONSTRAINT fk_parking_sessions_vehicle_type FOREIGN KEY (vehicle_type_id) REFERENCES catalog.vehicle_types(vehicle_type_id) ON DELETE RESTRICT;

--
-- Name: parking_sessions fk_parking_sessions_zone; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_sessions
    ADD CONSTRAINT fk_parking_sessions_zone FOREIGN KEY (zone_id) REFERENCES parking.zones(zone_id) ON DELETE SET NULL;

--
-- Name: parking_space_allocations fk_parking_space_allocations_space; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_space_allocations
    ADD CONSTRAINT fk_parking_space_allocations_space FOREIGN KEY (parking_space_id) REFERENCES parking.parking_spaces(parking_space_id) ON DELETE RESTRICT;

--
-- Name: parking_space_allocations fk_parking_space_allocations_subscription; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_space_allocations
    ADD CONSTRAINT fk_parking_space_allocations_subscription FOREIGN KEY (subscription_id) REFERENCES access_control.subscriptions(subscription_id) ON DELETE RESTRICT;

--
-- Name: parking_space_layout_items fk_parking_space_layout_items_space; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_space_layout_items
    ADD CONSTRAINT fk_parking_space_layout_items_space FOREIGN KEY (parking_space_id) REFERENCES parking.parking_spaces(parking_space_id) ON DELETE RESTRICT;

--
-- Name: parking_space_layout_items fk_parking_space_layout_items_version; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_space_layout_items
    ADD CONSTRAINT fk_parking_space_layout_items_version FOREIGN KEY (layout_version_id) REFERENCES parking.parking_layout_versions(layout_version_id) ON DELETE CASCADE;

--
-- Name: parking_spaces fk_parking_spaces_vehicle_type; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_spaces
    ADD CONSTRAINT fk_parking_spaces_vehicle_type FOREIGN KEY (vehicle_type_id) REFERENCES catalog.vehicle_types(vehicle_type_id) ON DELETE SET NULL;

--
-- Name: parking_spaces fk_parking_spaces_zone; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_spaces
    ADD CONSTRAINT fk_parking_spaces_zone FOREIGN KEY (zone_id) REFERENCES parking.zones(zone_id) ON DELETE CASCADE;

--
-- Name: subscription_capacity_allocations fk_subscription_capacity_allocations_subscription; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.subscription_capacity_allocations
    ADD CONSTRAINT fk_subscription_capacity_allocations_subscription FOREIGN KEY (subscription_id) REFERENCES access_control.subscriptions(subscription_id) ON DELETE RESTRICT;

--
-- Name: subscription_capacity_allocations fk_subscription_capacity_allocations_vehicle_type; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.subscription_capacity_allocations
    ADD CONSTRAINT fk_subscription_capacity_allocations_vehicle_type FOREIGN KEY (vehicle_type_id) REFERENCES catalog.vehicle_types(vehicle_type_id) ON DELETE RESTRICT;

--
-- Name: subscription_capacity_allocations fk_subscription_capacity_allocations_zone; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.subscription_capacity_allocations
    ADD CONSTRAINT fk_subscription_capacity_allocations_zone FOREIGN KEY (zone_id) REFERENCES parking.zones(zone_id) ON DELETE RESTRICT;

--
-- Name: zone_vehicle_types fk_zone_vehicle_types_vehicle_type; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.zone_vehicle_types
    ADD CONSTRAINT fk_zone_vehicle_types_vehicle_type FOREIGN KEY (vehicle_type_id) REFERENCES catalog.vehicle_types(vehicle_type_id) ON DELETE RESTRICT;

--
-- Name: zone_vehicle_types fk_zone_vehicle_types_zone; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.zone_vehicle_types
    ADD CONSTRAINT fk_zone_vehicle_types_zone FOREIGN KEY (zone_id) REFERENCES parking.zones(zone_id) ON DELETE CASCADE;

--
-- Name: zones fk_zones_parking_level; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.zones
    ADD CONSTRAINT fk_zones_parking_level FOREIGN KEY (parking_level_id) REFERENCES parking.parking_levels(parking_level_id) ON DELETE SET NULL;

--
-- Name: zones fk_zones_parking_lot; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.zones
    ADD CONSTRAINT fk_zones_parking_lot FOREIGN KEY (parking_lot_id) REFERENCES parking.parking_lots(parking_lot_id) ON DELETE CASCADE;

--
-- Name: zones fk_zones_vehicle_type; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.zones
    ADD CONSTRAINT fk_zones_vehicle_type FOREIGN KEY (vehicle_type_id) REFERENCES catalog.vehicle_types(vehicle_type_id) ON DELETE SET NULL;

--
-- Name: parking_session_prepayments parking_session_prepayments_invoice_id_fkey; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_session_prepayments
    ADD CONSTRAINT parking_session_prepayments_invoice_id_fkey FOREIGN KEY (invoice_id) REFERENCES billing.invoices(invoice_id);

--
-- Name: parking_session_prepayments parking_session_prepayments_parking_session_id_fkey; Type: FK CONSTRAINT; Schema: parking; Owner: -
--

ALTER TABLE ONLY parking.parking_session_prepayments
    ADD CONSTRAINT parking_session_prepayments_parking_session_id_fkey FOREIGN KEY (parking_session_id) REFERENCES parking.parking_sessions(parking_session_id);

--
-- Name: customer_favorite_parking_lots fk_customer_favorite_parking_lots_customer; Type: FK CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.customer_favorite_parking_lots
    ADD CONSTRAINT fk_customer_favorite_parking_lots_customer FOREIGN KEY (customer_id) REFERENCES people.customers(customer_id) ON DELETE CASCADE;

--
-- Name: customer_favorite_parking_lots fk_customer_favorite_parking_lots_parking_lot; Type: FK CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.customer_favorite_parking_lots
    ADD CONSTRAINT fk_customer_favorite_parking_lots_parking_lot FOREIGN KEY (parking_lot_id) REFERENCES parking.parking_lots(parking_lot_id) ON DELETE CASCADE;

--
-- Name: customer_vehicles fk_customer_vehicles_customer; Type: FK CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.customer_vehicles
    ADD CONSTRAINT fk_customer_vehicles_customer FOREIGN KEY (customer_id) REFERENCES people.customers(customer_id) ON DELETE CASCADE;

--
-- Name: customer_vehicles fk_customer_vehicles_vehicle_type; Type: FK CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.customer_vehicles
    ADD CONSTRAINT fk_customer_vehicles_vehicle_type FOREIGN KEY (vehicle_type_id) REFERENCES catalog.vehicle_types(vehicle_type_id) ON DELETE RESTRICT;

--
-- Name: customers fk_customers_approved_by; Type: FK CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.customers
    ADD CONSTRAINT fk_customers_approved_by FOREIGN KEY (approved_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: customers fk_customers_user_profile; Type: FK CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.customers
    ADD CONSTRAINT fk_customers_user_profile FOREIGN KEY (user_profile_id) REFERENCES people.user_profiles(user_profile_id) ON DELETE RESTRICT;

--
-- Name: employee_parking_lot_assignments fk_employee_lot_assignment_assigned_by; Type: FK CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.employee_parking_lot_assignments
    ADD CONSTRAINT fk_employee_lot_assignment_assigned_by FOREIGN KEY (assigned_by_account_id) REFERENCES iam.accounts(account_id) ON DELETE RESTRICT;

--
-- Name: employee_parking_lot_assignments fk_employee_lot_assignment_employee; Type: FK CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.employee_parking_lot_assignments
    ADD CONSTRAINT fk_employee_lot_assignment_employee FOREIGN KEY (employee_id) REFERENCES people.employees(employee_id) ON DELETE RESTRICT;

--
-- Name: employee_parking_lot_assignments fk_employee_lot_assignment_ended_by; Type: FK CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.employee_parking_lot_assignments
    ADD CONSTRAINT fk_employee_lot_assignment_ended_by FOREIGN KEY (ended_by_account_id) REFERENCES iam.accounts(account_id) ON DELETE RESTRICT;

--
-- Name: employee_parking_lot_assignments fk_employee_lot_assignment_lot_tenant; Type: FK CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.employee_parking_lot_assignments
    ADD CONSTRAINT fk_employee_lot_assignment_lot_tenant FOREIGN KEY (organization_id, parking_lot_id) REFERENCES parking.parking_lots(organization_id, parking_lot_id) ON DELETE RESTRICT;

--
-- Name: employee_parking_lot_assignments fk_employee_lot_assignment_organization; Type: FK CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.employee_parking_lot_assignments
    ADD CONSTRAINT fk_employee_lot_assignment_organization FOREIGN KEY (organization_id) REFERENCES iam.organizations(organization_id) ON DELETE RESTRICT;

--
-- Name: employees fk_employees_user_profile; Type: FK CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.employees
    ADD CONSTRAINT fk_employees_user_profile FOREIGN KEY (user_profile_id) REFERENCES people.user_profiles(user_profile_id) ON DELETE RESTRICT;

--
-- Name: user_profiles fk_user_profiles_created_by; Type: FK CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.user_profiles
    ADD CONSTRAINT fk_user_profiles_created_by FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: user_profiles fk_user_profiles_updated_by; Type: FK CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.user_profiles
    ADD CONSTRAINT fk_user_profiles_updated_by FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: user_profile_avatars user_profile_avatars_created_by_fkey; Type: FK CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.user_profile_avatars
    ADD CONSTRAINT user_profile_avatars_created_by_fkey FOREIGN KEY (created_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: user_profile_avatars user_profile_avatars_updated_by_fkey; Type: FK CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.user_profile_avatars
    ADD CONSTRAINT user_profile_avatars_updated_by_fkey FOREIGN KEY (updated_by) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: user_profile_avatars user_profile_avatars_uploaded_by_account_id_fkey; Type: FK CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.user_profile_avatars
    ADD CONSTRAINT user_profile_avatars_uploaded_by_account_id_fkey FOREIGN KEY (uploaded_by_account_id) REFERENCES iam.accounts(account_id) ON DELETE SET NULL;

--
-- Name: user_profile_avatars user_profile_avatars_user_profile_id_fkey; Type: FK CONSTRAINT; Schema: people; Owner: -
--

ALTER TABLE ONLY people.user_profile_avatars
    ADD CONSTRAINT user_profile_avatars_user_profile_id_fkey FOREIGN KEY (user_profile_id) REFERENCES people.user_profiles(user_profile_id) ON DELETE RESTRICT;

--
-- Name: gis_wards fk_gis_wards_ward; Type: FK CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.gis_wards
    ADD CONSTRAINT fk_gis_wards_ward FOREIGN KEY (ward_code) REFERENCES reference.wards(code);

--
-- Name: legacy_districts fk_legacy_districts_province; Type: FK CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.legacy_districts
    ADD CONSTRAINT fk_legacy_districts_province FOREIGN KEY (province_code) REFERENCES reference.legacy_provinces(code);

--
-- Name: legacy_ward_mappings fk_legacy_ward_mappings_current_ward; Type: FK CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.legacy_ward_mappings
    ADD CONSTRAINT fk_legacy_ward_mappings_current_ward FOREIGN KEY (current_ward_code) REFERENCES reference.wards(code);

--
-- Name: legacy_ward_mappings fk_legacy_ward_mappings_legacy_ward; Type: FK CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.legacy_ward_mappings
    ADD CONSTRAINT fk_legacy_ward_mappings_legacy_ward FOREIGN KEY (legacy_ward_code) REFERENCES reference.legacy_wards(code);

--
-- Name: legacy_ward_mappings fk_legacy_ward_mappings_verified_by; Type: FK CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.legacy_ward_mappings
    ADD CONSTRAINT fk_legacy_ward_mappings_verified_by FOREIGN KEY (verified_by) REFERENCES iam.accounts(account_id);

--
-- Name: legacy_wards fk_legacy_wards_district; Type: FK CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.legacy_wards
    ADD CONSTRAINT fk_legacy_wards_district FOREIGN KEY (district_code) REFERENCES reference.legacy_districts(code);

--
-- Name: provinces fk_provinces_administrative_unit; Type: FK CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.provinces
    ADD CONSTRAINT fk_provinces_administrative_unit FOREIGN KEY (administrative_unit_id) REFERENCES reference.administrative_units(administrative_unit_id);

--
-- Name: wards fk_wards_administrative_unit; Type: FK CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.wards
    ADD CONSTRAINT fk_wards_administrative_unit FOREIGN KEY (administrative_unit_id) REFERENCES reference.administrative_units(administrative_unit_id);

--
-- Name: wards fk_wards_province; Type: FK CONSTRAINT; Schema: reference; Owner: -
--

ALTER TABLE ONLY reference.wards
    ADD CONSTRAINT fk_wards_province FOREIGN KEY (province_code) REFERENCES reference.provinces(code);


--

--

