-- Consolidated migration 08/28: cards_subscriptions_and_renewals
-- Reproduces the final schema/reference data of the 169 migrations through 20261128120000.
-- Fresh local installation only; never apply over the old Flyway history.

--
-- Name: cards; Type: TABLE; Schema: access_control; Owner: -
--

CREATE TABLE access_control.cards (
    card_id uuid DEFAULT gen_random_uuid() NOT NULL,
    card_number character varying(50) NOT NULL,
    uid character varying(100) NOT NULL,
    card_type_id uuid NOT NULL,
    status character varying(20) DEFAULT 'AVAILABLE'::character varying NOT NULL,
    issued_at timestamp with time zone,
    blocked_at timestamp with time zone,
    blocked_reason text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    status_before_blocked character varying(20),
    blocked_by uuid,
    retired_at timestamp with time zone,
    retired_by uuid,
    retired_reason character varying(500),
    recovered_at timestamp with time zone,
    recovered_by uuid,
    recovery_note character varying(500),
    parking_lot_id uuid,
    CONSTRAINT ck_cards_status CHECK (((status)::text = ANY (ARRAY[('AVAILABLE'::character varying)::text, ('RESERVED'::character varying)::text, ('ASSIGNED'::character varying)::text, ('IN_USE'::character varying)::text, ('LOST'::character varying)::text, ('BLOCKED'::character varying)::text, ('RETIRED'::character varying)::text])))
);

--
-- Name: lost_card_reports; Type: TABLE; Schema: access_control; Owner: -
--

CREATE TABLE access_control.lost_card_reports (
    lost_card_report_id uuid DEFAULT gen_random_uuid() NOT NULL,
    card_id uuid NOT NULL,
    customer_id uuid,
    parking_session_id uuid,
    notification_time timestamp with time zone NOT NULL,
    time_of_lost timestamp with time zone NOT NULL,
    ticket_price numeric(12,2) DEFAULT 0 NOT NULL,
    lost_card_fee numeric(12,2) DEFAULT 0 NOT NULL,
    reporter_name character varying(150),
    reporter_phone character varying(20),
    identify_card character varying(20),
    registration_license character varying(50),
    note text,
    status character varying(20) DEFAULT 'OPEN'::character varying NOT NULL,
    resolved_by uuid,
    resolved_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    subscription_id uuid,
    context character varying(50) NOT NULL,
    cancelled_at timestamp with time zone,
    cancelled_by uuid,
    cancel_reason character varying(500),
    parking_lot_id uuid,
    CONSTRAINT ck_lost_card_reports_context CHECK (((context)::text = ANY (ARRAY[('VISITOR_IN_PARKING'::character varying)::text, ('REGISTERED_IN_PARKING'::character varying)::text, ('REGISTERED_OUTSIDE'::character varying)::text]))),
    CONSTRAINT ck_lost_card_reports_status CHECK (((status)::text = ANY (ARRAY[('OPEN'::character varying)::text, ('RESOLVED'::character varying)::text, ('CANCELLED'::character varying)::text])))
);

--
-- Name: registered_card_number_seq; Type: SEQUENCE; Schema: access_control; Owner: -
--

CREATE SEQUENCE access_control.registered_card_number_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

--
-- Name: subscription_renewals; Type: TABLE; Schema: access_control; Owner: -
--

CREATE TABLE access_control.subscription_renewals (
    renewal_id uuid DEFAULT gen_random_uuid() NOT NULL,
    subscription_id uuid NOT NULL,
    invoice_id uuid NOT NULL,
    ticket_type_id uuid NOT NULL,
    price_rule_id uuid NOT NULL,
    period_quantity integer NOT NULL,
    effective_from date NOT NULL,
    effective_to date NOT NULL,
    ticket_amount numeric(12,2) NOT NULL,
    physical_card_deposit numeric(12,2) DEFAULT 0 NOT NULL,
    discount_amount numeric(12,2) DEFAULT 0 NOT NULL,
    final_amount numeric(12,2) NOT NULL,
    voucher_code character varying(50),
    physical_card_requested boolean DEFAULT false NOT NULL,
    status character varying(20) DEFAULT 'PENDING_PAYMENT'::character varying NOT NULL,
    idempotency_key character varying(100),
    applied_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_subscription_renewals_amounts CHECK (((ticket_amount >= (0)::numeric) AND (physical_card_deposit >= (0)::numeric) AND (discount_amount >= (0)::numeric) AND (final_amount = ((ticket_amount + physical_card_deposit) - discount_amount)))),
    CONSTRAINT ck_subscription_renewals_period CHECK ((effective_to >= effective_from)),
    CONSTRAINT ck_subscription_renewals_period_quantity CHECK (((period_quantity >= 1) AND (period_quantity <= 12))),
    CONSTRAINT ck_subscription_renewals_status CHECK (((status)::text = ANY ((ARRAY['PENDING_PAYMENT'::character varying, 'SCHEDULED'::character varying, 'APPLIED'::character varying, 'CANCELLED'::character varying])::text[])))
);

--
-- Name: subscriptions; Type: TABLE; Schema: access_control; Owner: -
--

CREATE TABLE access_control.subscriptions (
    subscription_id uuid DEFAULT gen_random_uuid() NOT NULL,
    customer_id uuid NOT NULL,
    customer_vehicle_id uuid NOT NULL,
    card_id uuid,
    ticket_type_id uuid NOT NULL,
    price_rule_id uuid,
    effective_from date NOT NULL,
    effective_to date NOT NULL,
    price numeric(12,2) NOT NULL,
    status character varying(20) DEFAULT 'PENDING'::character varying NOT NULL,
    approved_by uuid,
    approved_at timestamp with time zone,
    card_receipt_date date,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    requested_effective_from date NOT NULL,
    rejection_reason character varying(500),
    rejected_by uuid,
    rejected_at timestamp with time zone,
    requested_voucher_code character varying(50),
    parking_lot_id uuid,
    idempotency_key character varying(100),
    period_quantity integer DEFAULT 1 NOT NULL,
    physical_card_requested boolean DEFAULT true NOT NULL,
    physical_card_deposit numeric(12,2) DEFAULT 0 NOT NULL,
    qr_access_token character varying(64),
    qr_issued_at timestamp with time zone,
    qr_revoked_at timestamp with time zone,
    access_blocked boolean DEFAULT false NOT NULL,
    access_blocked_at timestamp with time zone,
    access_blocked_by uuid,
    access_restored_at timestamp with time zone,
    access_restored_by uuid,
    space_selection_required boolean DEFAULT false NOT NULL,
    space_selection_confirmed_at timestamp with time zone,
    space_selection_expires_at timestamp with time zone,
    physical_card_status character varying(30) DEFAULT 'NOT_REQUESTED'::character varying NOT NULL,
    terminated_at timestamp with time zone,
    termination_reason character varying(100),
    account_deletion_request_id uuid,
    CONSTRAINT chk_subscriptions_period_quantity CHECK (((period_quantity >= 1) AND (period_quantity <= 12))),
    CONSTRAINT ck_subscriptions_card_deposit_requires_card CHECK ((physical_card_requested OR (physical_card_deposit = (0)::numeric))),
    CONSTRAINT ck_subscriptions_physical_card_deposit_non_negative CHECK ((physical_card_deposit >= (0)::numeric)),
    CONSTRAINT ck_subscriptions_physical_card_status CHECK (((physical_card_status)::text = ANY ((ARRAY['NOT_REQUESTED'::character varying, 'PAYMENT_PENDING'::character varying, 'RESERVED'::character varying, 'WAITING_INVENTORY'::character varying, 'ASSIGNED'::character varying])::text[]))),
    CONSTRAINT ck_subscriptions_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'PENDING_PAYMENT'::character varying, 'PENDING_CARD'::character varying, 'PENDING_SPACE'::character varying, 'ACTIVE'::character varying, 'EXPIRED'::character varying, 'CANCELLED'::character varying, 'REJECTED'::character varying, 'TERMINATED'::character varying])::text[])))
);

--
-- Name: visitor_card_number_seq; Type: SEQUENCE; Schema: access_control; Owner: -
--

CREATE SEQUENCE access_control.visitor_card_number_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

