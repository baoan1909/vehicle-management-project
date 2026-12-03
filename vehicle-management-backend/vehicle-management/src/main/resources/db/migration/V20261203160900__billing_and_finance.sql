-- Consolidated migration 09/28: billing_and_finance
-- Reproduces the final schema/reference data of the 169 migrations through 20261128120000.
-- Fresh local installation only; never apply over the old Flyway history.

--
-- Name: financial_transactions; Type: TABLE; Schema: billing; Owner: -
--

CREATE TABLE billing.financial_transactions (
    financial_transaction_id uuid NOT NULL,
    transaction_code character varying(64) NOT NULL,
    transaction_type character varying(40) NOT NULL,
    status character varying(20) DEFAULT 'PENDING'::character varying NOT NULL,
    idempotency_key character varying(100) NOT NULL,
    reference_type character varying(40),
    reference_id uuid,
    currency character varying(10) DEFAULT 'VND'::character varying NOT NULL,
    occurred_at timestamp with time zone DEFAULT now() NOT NULL,
    reversed_transaction_id uuid,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    CONSTRAINT ck_financial_transactions_currency CHECK (((currency)::text = 'VND'::text)),
    CONSTRAINT ck_financial_transactions_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'POSTED'::character varying, 'REVERSED'::character varying, 'FAILED'::character varying])::text[])))
);

--
-- Name: invoices; Type: TABLE; Schema: billing; Owner: -
--

CREATE TABLE billing.invoices (
    invoice_id uuid DEFAULT gen_random_uuid() NOT NULL,
    invoice_no character varying(50) NOT NULL,
    customer_id uuid,
    parking_session_id uuid,
    subscription_id uuid,
    lost_card_report_id uuid,
    amount numeric(12,2) NOT NULL,
    discount_amount numeric(12,2) DEFAULT 0 NOT NULL,
    final_amount numeric(12,2) NOT NULL,
    status character varying(20) DEFAULT 'UNPAID'::character varying NOT NULL,
    issued_at timestamp with time zone DEFAULT now() NOT NULL,
    paid_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    parking_lot_id uuid,
    license_plate_normalized_snapshot character varying(20),
    license_plate_display_snapshot character varying(30),
    license_plate_format_snapshot character varying(40),
    license_plate_format_version character varying(20),
    purpose character varying(40) DEFAULT 'MANUAL'::character varying NOT NULL,
    CONSTRAINT ck_invoices_purpose CHECK (((purpose)::text = ANY ((ARRAY['PARKING_SESSION'::character varying, 'SUBSCRIPTION_PURCHASE'::character varying, 'SUBSCRIPTION_RENEWAL'::character varying, 'SUBSCRIPTION_CARD_DEPOSIT'::character varying, 'LOST_CARD'::character varying, 'MANUAL'::character varying, 'RESERVATION_PREPAYMENT'::character varying, 'PARKING_SESSION_PREPAYMENT'::character varying])::text[]))),
    CONSTRAINT ck_invoices_status CHECK (((status)::text = ANY (ARRAY[('UNPAID'::character varying)::text, ('PAID'::character varying)::text, ('CANCELLED'::character varying)::text, ('REFUNDED'::character varying)::text])))
);

--
-- Name: ledger_accounts; Type: TABLE; Schema: billing; Owner: -
--

CREATE TABLE billing.ledger_accounts (
    ledger_account_id uuid NOT NULL,
    account_code character varying(64) NOT NULL,
    account_type character varying(40) NOT NULL,
    wallet_id uuid,
    organization_id uuid,
    currency character varying(10) DEFAULT 'VND'::character varying NOT NULL,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT ck_ledger_accounts_currency CHECK (((currency)::text = 'VND'::text)),
    CONSTRAINT ck_ledger_accounts_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'CLOSED'::character varying])::text[])))
);

--
-- Name: ledger_entries; Type: TABLE; Schema: billing; Owner: -
--

CREATE TABLE billing.ledger_entries (
    ledger_entry_id uuid NOT NULL,
    financial_transaction_id uuid NOT NULL,
    ledger_account_id uuid NOT NULL,
    entry_side character varying(10) NOT NULL,
    amount numeric(19,2) NOT NULL,
    balance_after numeric(19,2),
    description character varying(255),
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT ck_ledger_entries_amount_positive CHECK ((amount > (0)::numeric)),
    CONSTRAINT ck_ledger_entries_side CHECK (((entry_side)::text = ANY ((ARRAY['DEBIT'::character varying, 'CREDIT'::character varying])::text[]))),
    CONSTRAINT ck_ledger_entries_vnd_whole_amount CHECK ((amount = trunc(amount)))
);

--
-- Name: outbox_events; Type: TABLE; Schema: billing; Owner: -
--

CREATE TABLE billing.outbox_events (
    event_id uuid NOT NULL,
    aggregate_type character varying(80) NOT NULL,
    aggregate_id uuid NOT NULL,
    event_type character varying(100) NOT NULL,
    payload text NOT NULL,
    status character varying(30) NOT NULL,
    retry_count integer DEFAULT 0 NOT NULL,
    next_retry_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    processed_at timestamp with time zone,
    last_error character varying(2000),
    correlation_id character varying(100),
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT ck_billing_outbox_retry_count CHECK ((retry_count >= 0)),
    CONSTRAINT ck_billing_outbox_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'PROCESSING'::character varying, 'RETRY'::character varying, 'PROCESSED'::character varying, 'DEAD_LETTER'::character varying])::text[])))
);

--
-- Name: partner_bank_accounts; Type: TABLE; Schema: billing; Owner: -
--

CREATE TABLE billing.partner_bank_accounts (
    bank_account_id uuid NOT NULL,
    organization_id uuid NOT NULL,
    bank_code character varying(20) NOT NULL,
    account_number character varying(50) NOT NULL,
    account_name character varying(150) NOT NULL,
    verified boolean DEFAULT false NOT NULL,
    verified_at timestamp with time zone,
    verified_by uuid,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_partner_bank_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'INACTIVE'::character varying])::text[])))
);

--
-- Name: payments; Type: TABLE; Schema: billing; Owner: -
--

CREATE TABLE billing.payments (
    payment_id uuid DEFAULT gen_random_uuid() NOT NULL,
    invoice_id uuid NOT NULL,
    payment_method character varying(30) NOT NULL,
    amount numeric(12,2) NOT NULL,
    transaction_ref character varying(100),
    status character varying(20) DEFAULT 'PENDING'::character varying NOT NULL,
    paid_at timestamp with time zone,
    received_by uuid,
    note text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone,
    expires_at timestamp with time zone,
    provider_transaction_no character varying(100),
    provider_response_code character varying(20),
    provider_transaction_status character varying(20),
    bank_code character varying(20),
    card_type character varying(30),
    failure_reason character varying(255),
    idempotency_key character varying(100),
    wallet_id uuid,
    reversed_payment_id uuid,
    refunded_amount numeric(19,2) DEFAULT 0 NOT NULL,
    fund_custody character varying(20) NOT NULL,
    CONSTRAINT ck_payments_fund_custody CHECK (((fund_custody)::text = ANY ((ARRAY['PLATFORM'::character varying, 'PARTNER'::character varying])::text[]))),
    CONSTRAINT ck_payments_method CHECK (((payment_method)::text = ANY ((ARRAY['CASH'::character varying, 'QR'::character varying, 'BANK_TRANSFER'::character varying, 'MOMO'::character varying, 'VNPAY'::character varying, 'SEPAY'::character varying, 'WALLET'::character varying])::text[]))),
    CONSTRAINT ck_payments_status CHECK (((status)::text = ANY (ARRAY[('PENDING'::character varying)::text, ('SUCCESS'::character varying)::text, ('FAILED'::character varying)::text, ('REFUNDED'::character varying)::text])))
);

--
-- Name: payout_requests; Type: TABLE; Schema: billing; Owner: -
--

CREATE TABLE billing.payout_requests (
    payout_request_id uuid NOT NULL,
    wallet_id uuid NOT NULL,
    organization_id uuid NOT NULL,
    bank_account_id uuid NOT NULL,
    amount numeric(19,2) NOT NULL,
    currency character varying(10) DEFAULT 'VND'::character varying NOT NULL,
    status character varying(20) DEFAULT 'PENDING'::character varying NOT NULL,
    idempotency_key character varying(100) NOT NULL,
    requested_by uuid NOT NULL,
    requested_at timestamp with time zone DEFAULT now() NOT NULL,
    decided_by uuid,
    decided_at timestamp with time zone,
    failure_reason character varying(500),
    financial_transaction_id uuid,
    CONSTRAINT ck_payout_requests_amount CHECK ((amount > (0)::numeric)),
    CONSTRAINT ck_payout_requests_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'APPROVED'::character varying, 'REJECTED'::character varying, 'COMPLETED'::character varying, 'FAILED'::character varying])::text[])))
);

--
-- Name: platform_fee_assessment_lines; Type: TABLE; Schema: billing; Owner: -
--

CREATE TABLE billing.platform_fee_assessment_lines (
    platform_fee_assessment_line_id uuid DEFAULT gen_random_uuid() NOT NULL,
    platform_fee_assessment_id uuid NOT NULL,
    fee_type_id uuid NOT NULL,
    fee_rule_version_id uuid NOT NULL,
    fee_code character varying(100) NOT NULL,
    fee_name character varying(200) NOT NULL,
    scope_type character varying(30) NOT NULL,
    transaction_type character varying(50),
    calculation_type character varying(30) NOT NULL,
    fee_basis character varying(30) NOT NULL,
    charged_to character varying(30) NOT NULL,
    fee_rate numeric(9,6) NOT NULL,
    basis_amount numeric(19,2) NOT NULL,
    calculated_fee_amount numeric(19,2) NOT NULL,
    final_fee_amount numeric(19,2) NOT NULL,
    is_stackable boolean NOT NULL,
    rule_version integer NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT ck_platform_fee_assessment_lines_amounts CHECK (((basis_amount >= (0)::numeric) AND (calculated_fee_amount >= (0)::numeric) AND (final_fee_amount >= (0)::numeric))),
    CONSTRAINT ck_platform_fee_assessment_lines_scope CHECK (((scope_type)::text = ANY ((ARRAY['GLOBAL'::character varying, 'TRANSACTION_TYPE'::character varying])::text[]))),
    CONSTRAINT ck_platform_fee_assessment_lines_target CHECK (((((scope_type)::text = 'GLOBAL'::text) AND (transaction_type IS NULL)) OR (((scope_type)::text = 'TRANSACTION_TYPE'::text) AND (transaction_type IS NOT NULL))))
);

--
-- Name: platform_fee_assessments; Type: TABLE; Schema: billing; Owner: -
--

CREATE TABLE billing.platform_fee_assessments (
    platform_fee_assessment_id uuid DEFAULT gen_random_uuid() NOT NULL,
    invoice_id uuid NOT NULL,
    payment_id uuid NOT NULL,
    organization_id uuid,
    requested_transaction_type character varying(50) NOT NULL,
    resolved_scope character varying(30) NOT NULL,
    fallback_applied boolean DEFAULT false NOT NULL,
    basis_amount numeric(19,2) NOT NULL,
    total_fee_amount numeric(19,2) NOT NULL,
    currency character varying(10) DEFAULT 'VND'::character varying NOT NULL,
    fund_custody character varying(20) NOT NULL,
    collector character varying(20) NOT NULL,
    amount_fingerprint character varying(64) NOT NULL,
    status character varying(30) NOT NULL,
    quoted_at timestamp with time zone,
    expires_at timestamp with time zone,
    applied_at timestamp with time zone,
    reversed_at timestamp with time zone,
    row_version bigint DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone,
    CONSTRAINT ck_platform_fee_assessments_amounts CHECK (((basis_amount >= (0)::numeric) AND (total_fee_amount >= (0)::numeric))),
    CONSTRAINT ck_platform_fee_assessments_collector CHECK (((collector)::text = ANY ((ARRAY['PLATFORM'::character varying, 'PARTNER'::character varying])::text[]))),
    CONSTRAINT ck_platform_fee_assessments_currency CHECK (((currency)::text = 'VND'::text)),
    CONSTRAINT ck_platform_fee_assessments_custody CHECK (((fund_custody)::text = ANY ((ARRAY['PLATFORM'::character varying, 'PARTNER'::character varying])::text[]))),
    CONSTRAINT ck_platform_fee_assessments_status CHECK (((status)::text = ANY ((ARRAY['QUOTED'::character varying, 'APPLIED'::character varying, 'EXPIRED'::character varying, 'CANCELLED'::character varying, 'REVERSED'::character varying, 'PARTIALLY_REVERSED'::character varying, 'RECONCILIATION_REQUIRED'::character varying])::text[])))
);

--
-- Name: platform_fee_configuration; Type: TABLE; Schema: billing; Owner: -
--

CREATE TABLE billing.platform_fee_configuration (
    configuration_key character varying(30) NOT NULL,
    max_partner_total_rate numeric(9,6) NOT NULL,
    row_version bigint DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_platform_fee_configuration_max_rate CHECK (((max_partner_total_rate >= (0)::numeric) AND (max_partner_total_rate <= (1)::numeric))),
    CONSTRAINT ck_platform_fee_configuration_row_version CHECK ((row_version >= 0)),
    CONSTRAINT ck_platform_fee_configuration_singleton CHECK (((configuration_key)::text = 'GLOBAL'::text))
);

--
-- Name: platform_fee_rule_versions; Type: TABLE; Schema: billing; Owner: -
--

CREATE TABLE billing.platform_fee_rule_versions (
    platform_fee_rule_version_id uuid DEFAULT gen_random_uuid() NOT NULL,
    platform_fee_type_id uuid NOT NULL,
    version integer NOT NULL,
    previous_version_id uuid,
    fee_rate numeric(9,6) NOT NULL,
    effective_from timestamp with time zone,
    effective_to timestamp with time zone,
    status character varying(20) NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    activated_at timestamp with time zone,
    activated_by uuid,
    deactivated_at timestamp with time zone,
    deactivated_by uuid,
    archived_at timestamp with time zone,
    archived_by uuid,
    CONSTRAINT ck_platform_fee_rule_versions_effective_period CHECK (((effective_to IS NULL) OR (effective_from IS NULL) OR (effective_to > effective_from))),
    CONSTRAINT ck_platform_fee_rule_versions_fee_rate CHECK (((fee_rate >= (0)::numeric) AND (fee_rate <= (1)::numeric))),
    CONSTRAINT ck_platform_fee_rule_versions_status CHECK (((status)::text = ANY ((ARRAY['DRAFT'::character varying, 'ACTIVE'::character varying, 'INACTIVE'::character varying, 'ARCHIVED'::character varying])::text[]))),
    CONSTRAINT ck_platform_fee_rule_versions_version CHECK ((version > 0))
);

--
-- Name: platform_fee_types; Type: TABLE; Schema: billing; Owner: -
--

CREATE TABLE billing.platform_fee_types (
    platform_fee_type_id uuid DEFAULT gen_random_uuid() NOT NULL,
    fee_code character varying(100) NOT NULL,
    name character varying(200) NOT NULL,
    description character varying(1000),
    transaction_type character varying(50),
    calculation_type character varying(30) NOT NULL,
    fee_basis character varying(30) NOT NULL,
    charged_to character varying(30) NOT NULL,
    is_stackable boolean DEFAULT true NOT NULL,
    status character varying(20) NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    archived_at timestamp with time zone,
    archived_by uuid,
    scope_type character varying(30) NOT NULL,
    CONSTRAINT ck_platform_fee_types_calculation_type CHECK (((calculation_type)::text = 'PERCENTAGE'::text)),
    CONSTRAINT ck_platform_fee_types_charged_to CHECK (((charged_to)::text = ANY ((ARRAY['PARTNER'::character varying, 'CUSTOMER'::character varying, 'PLATFORM'::character varying])::text[]))),
    CONSTRAINT ck_platform_fee_types_fee_basis CHECK (((fee_basis)::text = ANY ((ARRAY['GROSS_AMOUNT'::character varying, 'AFTER_DISCOUNT'::character varying])::text[]))),
    CONSTRAINT ck_platform_fee_types_scope_target CHECK (((((scope_type)::text = 'GLOBAL'::text) AND (transaction_type IS NULL)) OR (((scope_type)::text = 'TRANSACTION_TYPE'::text) AND (transaction_type IS NOT NULL)))),
    CONSTRAINT ck_platform_fee_types_scope_type CHECK (((scope_type)::text = ANY ((ARRAY['GLOBAL'::character varying, 'TRANSACTION_TYPE'::character varying])::text[]))),
    CONSTRAINT ck_platform_fee_types_status CHECK (((status)::text = ANY ((ARRAY['DRAFT'::character varying, 'ACTIVE'::character varying, 'INACTIVE'::character varying, 'ARCHIVED'::character varying])::text[]))),
    CONSTRAINT ck_platform_fee_types_transaction_type CHECK (((transaction_type IS NULL) OR ((transaction_type)::text = ANY ((ARRAY['PARKING_SESSION'::character varying, 'SUBSCRIPTION_PURCHASE'::character varying, 'SUBSCRIPTION_RENEWAL'::character varying, 'SUBSCRIPTION_CARD_DEPOSIT'::character varying, 'LOST_CARD'::character varying, 'MANUAL'::character varying, 'RESERVATION_PREPAYMENT'::character varying])::text[]))))
);

--
-- Name: revenue_allocation_reversals; Type: TABLE; Schema: billing; Owner: -
--

CREATE TABLE billing.revenue_allocation_reversals (
    revenue_allocation_reversal_id uuid NOT NULL,
    revenue_allocation_id uuid NOT NULL,
    refund_payment_id uuid NOT NULL,
    refund_amount numeric(19,2) NOT NULL,
    reversal_ratio numeric(19,10) NOT NULL,
    platform_fee_amount numeric(19,2) NOT NULL,
    voucher_commission_amount numeric(19,2) NOT NULL,
    partner_payable_amount numeric(19,2) NOT NULL,
    gateway_fee_amount numeric(19,2) NOT NULL,
    discount_amount numeric(19,2) NOT NULL,
    financial_transaction_id uuid,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT ck_revenue_allocation_reversal_amounts CHECK (((refund_amount > (0)::numeric) AND (reversal_ratio > (0)::numeric) AND (reversal_ratio <= (1)::numeric) AND (platform_fee_amount >= (0)::numeric) AND (voucher_commission_amount >= (0)::numeric) AND (partner_payable_amount >= (0)::numeric) AND (gateway_fee_amount >= (0)::numeric) AND (discount_amount >= (0)::numeric)))
);

--
-- Name: revenue_allocations; Type: TABLE; Schema: billing; Owner: -
--

CREATE TABLE billing.revenue_allocations (
    revenue_allocation_id uuid NOT NULL,
    payment_id uuid NOT NULL,
    invoice_id uuid NOT NULL,
    parking_lot_id uuid,
    organization_id uuid,
    voucher_id uuid,
    gross_amount numeric(19,2) NOT NULL,
    discount_amount numeric(19,2) DEFAULT 0 NOT NULL,
    customer_paid_amount numeric(19,2) NOT NULL,
    sponsored_discount_amount numeric(19,2) DEFAULT 0 NOT NULL,
    platform_fee_amount numeric(19,2) DEFAULT 0 NOT NULL,
    voucher_commission_amount numeric(19,2) DEFAULT 0 NOT NULL,
    partner_payable_amount numeric(19,2) NOT NULL,
    gateway_fee_amount numeric(19,2) DEFAULT 0 NOT NULL,
    funding_source_snapshot character varying(20),
    commission_rate_snapshot numeric(9,6),
    commission_basis_snapshot character varying(20),
    status character varying(20) DEFAULT 'POSTED'::character varying NOT NULL,
    available_at timestamp with time zone,
    settled_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    fund_custody character varying(20) DEFAULT 'PLATFORM'::character varying NOT NULL,
    CONSTRAINT ck_revenue_allocations_fund_custody CHECK (((fund_custody)::text = ANY ((ARRAY['PLATFORM'::character varying, 'PARTNER'::character varying])::text[]))),
    CONSTRAINT ck_revenue_allocations_status CHECK (((status)::text = ANY ((ARRAY['POSTED'::character varying, 'REVERSED'::character varying])::text[])))
);

--
-- Name: voucher_redemptions; Type: TABLE; Schema: billing; Owner: -
--

CREATE TABLE billing.voucher_redemptions (
    voucher_redemption_id uuid DEFAULT gen_random_uuid() NOT NULL,
    voucher_id uuid NOT NULL,
    invoice_id uuid NOT NULL,
    subscription_id uuid NOT NULL,
    customer_id uuid NOT NULL,
    voucher_code_snapshot character varying(50) NOT NULL,
    discount_type_snapshot character varying(20) NOT NULL,
    discount_value_snapshot numeric(12,2) NOT NULL,
    discount_amount numeric(12,2) NOT NULL,
    status character varying(20) DEFAULT 'RESERVED'::character varying NOT NULL,
    reserved_at timestamp with time zone NOT NULL,
    redeemed_at timestamp with time zone,
    released_at timestamp with time zone,
    release_reason character varying(500),
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_voucher_redemptions_discount_non_negative CHECK ((discount_amount >= (0)::numeric)),
    CONSTRAINT ck_voucher_redemptions_status CHECK (((status)::text = ANY (ARRAY[('RESERVED'::character varying)::text, ('REDEEMED'::character varying)::text, ('RELEASED'::character varying)::text])))
);

--
-- Name: wallet_adjustments; Type: TABLE; Schema: billing; Owner: -
--

CREATE TABLE billing.wallet_adjustments (
    wallet_adjustment_id uuid NOT NULL,
    wallet_id uuid NOT NULL,
    amount numeric(19,2) NOT NULL,
    direction character varying(10) NOT NULL,
    reason character varying(500) NOT NULL,
    status character varying(20) DEFAULT 'PENDING'::character varying NOT NULL,
    requested_by uuid NOT NULL,
    requested_at timestamp with time zone DEFAULT now() NOT NULL,
    decided_by uuid,
    decided_at timestamp with time zone,
    financial_transaction_id uuid,
    CONSTRAINT ck_wallet_adjustments_amount_positive CHECK ((amount > (0)::numeric)),
    CONSTRAINT ck_wallet_adjustments_direction CHECK (((direction)::text = ANY ((ARRAY['CREDIT'::character varying, 'DEBIT'::character varying])::text[]))),
    CONSTRAINT ck_wallet_adjustments_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'APPROVED'::character varying, 'REJECTED'::character varying])::text[]))),
    CONSTRAINT ck_wallet_adjustments_vnd_whole_amount CHECK ((amount = trunc(amount)))
);

--
-- Name: wallet_topup_orders; Type: TABLE; Schema: billing; Owner: -
--

CREATE TABLE billing.wallet_topup_orders (
    topup_order_id uuid NOT NULL,
    wallet_id uuid NOT NULL,
    amount numeric(19,2) NOT NULL,
    currency character varying(10) DEFAULT 'VND'::character varying NOT NULL,
    status character varying(20) DEFAULT 'PENDING'::character varying NOT NULL,
    transaction_ref character varying(64) NOT NULL,
    provider_transaction_no character varying(100),
    provider_response_code character varying(20),
    provider_transaction_status character varying(20),
    payment_url text,
    expires_at timestamp with time zone NOT NULL,
    completed_at timestamp with time zone,
    failure_reason character varying(500),
    idempotency_key character varying(100) NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_wallet_topup_orders_amount_positive CHECK ((amount > (0)::numeric)),
    CONSTRAINT ck_wallet_topup_orders_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'COMPLETED'::character varying, 'FAILED'::character varying, 'CANCELLED'::character varying, 'EXPIRED'::character varying])::text[])))
);

--
-- Name: wallets; Type: TABLE; Schema: billing; Owner: -
--

CREATE TABLE billing.wallets (
    wallet_id uuid NOT NULL,
    owner_type character varying(20) NOT NULL,
    customer_id uuid,
    organization_id uuid,
    wallet_purpose character varying(40) DEFAULT 'PERSONAL'::character varying NOT NULL,
    currency character varying(10) DEFAULT 'VND'::character varying NOT NULL,
    available_balance numeric(19,2) DEFAULT 0 NOT NULL,
    pending_balance numeric(19,2) DEFAULT 0 NOT NULL,
    held_balance numeric(19,2) DEFAULT 0 NOT NULL,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    version bigint DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_wallets_available_non_negative CHECK ((available_balance >= (0)::numeric)),
    CONSTRAINT ck_wallets_currency CHECK (((currency)::text = 'VND'::text)),
    CONSTRAINT ck_wallets_customer_owner CHECK (((((owner_type)::text = 'CUSTOMER'::text) AND (customer_id IS NOT NULL) AND (organization_id IS NULL)) OR (((owner_type)::text = 'ORGANIZATION'::text) AND (organization_id IS NOT NULL) AND (customer_id IS NULL)) OR (((owner_type)::text = 'PLATFORM'::text) AND (customer_id IS NULL) AND (organization_id IS NULL)))),
    CONSTRAINT ck_wallets_held_non_negative CHECK ((held_balance >= (0)::numeric)),
    CONSTRAINT ck_wallets_owner_type CHECK (((owner_type)::text = ANY ((ARRAY['CUSTOMER'::character varying, 'ORGANIZATION'::character varying, 'PLATFORM'::character varying])::text[]))),
    CONSTRAINT ck_wallets_pending_non_negative CHECK ((pending_balance >= (0)::numeric)),
    CONSTRAINT ck_wallets_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'DEBIT_BLOCKED'::character varying, 'LOCKED'::character varying, 'CLOSED'::character varying])::text[]))),
    CONSTRAINT ck_wallets_vnd_whole_amounts CHECK (((available_balance = trunc(available_balance)) AND (pending_balance = trunc(pending_balance)) AND (held_balance = trunc(held_balance))))
);

