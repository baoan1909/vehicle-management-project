-- Consolidated migration 04/28: catalog_and_voucher_schema
-- Reproduces the final schema/reference data of the 169 migrations through 20261128120000.
-- Fresh local installation only; never apply over the old Flyway history.

--
-- Name: card_types; Type: TABLE; Schema: catalog; Owner: -
--

CREATE TABLE catalog.card_types (
    card_type_id uuid DEFAULT gen_random_uuid() NOT NULL,
    code character varying(50) NOT NULL,
    name character varying(100) NOT NULL,
    description text,
    is_return_required boolean DEFAULT true NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    is_active boolean DEFAULT true NOT NULL
);

--
-- Name: holiday_calendar; Type: TABLE; Schema: catalog; Owner: -
--

CREATE TABLE catalog.holiday_calendar (
    holiday_id uuid DEFAULT gen_random_uuid() NOT NULL,
    holiday_date date NOT NULL,
    name character varying(150) NOT NULL,
    price_multiplier numeric(5,2) DEFAULT 1 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid
);

--
-- Name: parking_lot_ticket_type_enrollments; Type: TABLE; Schema: catalog; Owner: -
--

CREATE TABLE catalog.parking_lot_ticket_type_enrollments (
    organization_id uuid NOT NULL,
    parking_lot_id uuid NOT NULL,
    ticket_type_id uuid NOT NULL
);

--
-- Name: parking_lot_ticket_type_exclusions; Type: TABLE; Schema: catalog; Owner: -
--

CREATE TABLE catalog.parking_lot_ticket_type_exclusions (
    organization_id uuid NOT NULL,
    parking_lot_id uuid NOT NULL,
    ticket_type_id uuid NOT NULL
);

--
-- Name: parking_lot_vehicle_type_enrollments; Type: TABLE; Schema: catalog; Owner: -
--

CREATE TABLE catalog.parking_lot_vehicle_type_enrollments (
    organization_id uuid NOT NULL,
    parking_lot_id uuid NOT NULL,
    vehicle_type_id uuid NOT NULL
);

--
-- Name: parking_lot_vehicle_type_exclusions; Type: TABLE; Schema: catalog; Owner: -
--

CREATE TABLE catalog.parking_lot_vehicle_type_exclusions (
    organization_id uuid NOT NULL,
    parking_lot_id uuid NOT NULL,
    vehicle_type_id uuid NOT NULL
);

--
-- Name: price_plans; Type: TABLE; Schema: catalog; Owner: -
--

CREATE TABLE catalog.price_plans (
    price_plan_id uuid DEFAULT gen_random_uuid() NOT NULL,
    code character varying(50) NOT NULL,
    name character varying(150) NOT NULL,
    description text,
    applies_to character varying(20) NOT NULL,
    effective_from date NOT NULL,
    effective_to date,
    is_active boolean DEFAULT false NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    organization_id uuid NOT NULL,
    lifecycle_status character varying(20) NOT NULL,
    source_catalog_id uuid,
    CONSTRAINT ck_price_plans_applies_to CHECK (((applies_to)::text = ANY (ARRAY[('VISITOR'::character varying)::text, ('CUSTOMER'::character varying)::text, ('ALL'::character varying)::text]))),
    CONSTRAINT ck_price_plans_lifecycle CHECK ((((lifecycle_status)::text = ANY ((ARRAY['DRAFT'::character varying, 'ACTIVE'::character varying, 'INACTIVE'::character varying])::text[])) AND (is_active = ((lifecycle_status)::text = 'ACTIVE'::text))))
);

--
-- Name: price_rules; Type: TABLE; Schema: catalog; Owner: -
--

CREATE TABLE catalog.price_rules (
    price_rule_id uuid DEFAULT gen_random_uuid() NOT NULL,
    price_plan_id uuid NOT NULL,
    vehicle_type_id uuid NOT NULL,
    ticket_type_id uuid,
    rule_name character varying(150) NOT NULL,
    time_from time without time zone,
    time_to time without time zone,
    base_price numeric(12,2) NOT NULL,
    unit character varying(30) DEFAULT 'TURN'::character varying NOT NULL,
    lost_card_fee numeric(12,2) DEFAULT 0 NOT NULL,
    priority integer DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    is_active boolean DEFAULT false NOT NULL,
    organization_id uuid NOT NULL,
    parking_lot_id uuid,
    lifecycle_status character varying(20) NOT NULL,
    source_catalog_id uuid,
    CONSTRAINT ck_active_price_rules_require_parking_lot CHECK (((is_active = false) OR (parking_lot_id IS NOT NULL))),
    CONSTRAINT ck_price_rules_lifecycle CHECK ((((lifecycle_status)::text = ANY ((ARRAY['DRAFT'::character varying, 'ACTIVE'::character varying, 'INACTIVE'::character varying])::text[])) AND (is_active = ((lifecycle_status)::text = 'ACTIVE'::text)))),
    CONSTRAINT ck_price_rules_unit CHECK (((unit)::text = ANY (ARRAY[('TURN'::character varying)::text, ('DAY'::character varying)::text, ('MONTH'::character varying)::text])))
);

--
-- Name: ticket_types; Type: TABLE; Schema: catalog; Owner: -
--

CREATE TABLE catalog.ticket_types (
    ticket_type_id uuid DEFAULT gen_random_uuid() NOT NULL,
    code character varying(50) NOT NULL,
    name character varying(100) NOT NULL,
    description text,
    duration_days integer,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    status character varying(20) DEFAULT 'DRAFT'::character varying NOT NULL,
    organization_id uuid NOT NULL,
    source_catalog_id uuid,
    CONSTRAINT ck_ticket_types_status CHECK (((status)::text = ANY ((ARRAY['DRAFT'::character varying, 'ACTIVE'::character varying, 'INACTIVE'::character varying])::text[])))
);

--
-- Name: vehicle_types; Type: TABLE; Schema: catalog; Owner: -
--

CREATE TABLE catalog.vehicle_types (
    vehicle_type_id uuid DEFAULT gen_random_uuid() NOT NULL,
    code character varying(50) NOT NULL,
    name character varying(100) NOT NULL,
    description text,
    is_active boolean DEFAULT false NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    organization_id uuid NOT NULL,
    canonical_vehicle_type_id uuid,
    lifecycle_status character varying(20) NOT NULL,
    source_catalog_id uuid,
    CONSTRAINT ck_vehicle_types_lifecycle CHECK ((((lifecycle_status)::text = ANY ((ARRAY['DRAFT'::character varying, 'ACTIVE'::character varying, 'INACTIVE'::character varying])::text[])) AND (is_active = ((lifecycle_status)::text = 'ACTIVE'::text))))
);

--
-- Name: voucher_financial_terms; Type: TABLE; Schema: catalog; Owner: -
--

CREATE TABLE catalog.voucher_financial_terms (
    voucher_financial_term_id uuid NOT NULL,
    voucher_id uuid NOT NULL,
    funding_source character varying(20) DEFAULT 'PLATFORM'::character varying NOT NULL,
    funding_organization_id uuid,
    commission_beneficiary_type character varying(40),
    commission_beneficiary_id uuid,
    commission_rate numeric(9,6) DEFAULT 0 NOT NULL,
    commission_basis character varying(20) DEFAULT 'PLATFORM_FEE'::character varying NOT NULL,
    max_commission_amount numeric(19,2),
    settlement_delay_days integer DEFAULT 7 NOT NULL,
    valid_from timestamp with time zone,
    valid_to timestamp with time zone,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_voucher_terms_basis CHECK (((commission_basis)::text = ANY ((ARRAY['GROSS'::character varying, 'FINAL_AMOUNT'::character varying, 'DISCOUNT_AMOUNT'::character varying, 'PLATFORM_FEE'::character varying])::text[]))),
    CONSTRAINT ck_voucher_terms_funding CHECK (((funding_source)::text = ANY ((ARRAY['PLATFORM'::character varying, 'PARTNER'::character varying, 'EXTERNAL_SPONSOR'::character varying])::text[]))),
    CONSTRAINT ck_voucher_terms_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'INACTIVE'::character varying])::text[])))
);

--
-- Name: vouchers; Type: TABLE; Schema: catalog; Owner: -
--

CREATE TABLE catalog.vouchers (
    voucher_id uuid DEFAULT gen_random_uuid() NOT NULL,
    code character varying(50) NOT NULL,
    name character varying(150) NOT NULL,
    description text,
    discount_type character varying(20) NOT NULL,
    discount_value numeric(12,2) NOT NULL,
    max_discount_amount numeric(12,2),
    minimum_subscription_amount numeric(12,2) DEFAULT 0 NOT NULL,
    max_redemptions integer,
    max_redemptions_per_customer integer DEFAULT 1 NOT NULL,
    valid_from timestamp with time zone NOT NULL,
    valid_to timestamp with time zone,
    status character varying(20) DEFAULT 'DRAFT'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    show_on_dashboard boolean DEFAULT false NOT NULL,
    show_on_subscription_page boolean DEFAULT false NOT NULL,
    banner_title character varying(150),
    banner_description character varying(500),
    banner_priority integer DEFAULT 0 NOT NULL,
    scope_type character varying(20) DEFAULT 'PLATFORM'::character varying NOT NULL,
    organization_id uuid,
    parking_lot_id uuid,
    CONSTRAINT ck_vouchers_banner_priority_non_negative CHECK ((banner_priority >= 0)),
    CONSTRAINT ck_vouchers_discount_type CHECK (((discount_type)::text = ANY (ARRAY[('PERCENTAGE'::character varying)::text, ('FIXED_AMOUNT'::character varying)::text]))),
    CONSTRAINT ck_vouchers_discount_value_positive CHECK ((discount_value > (0)::numeric)),
    CONSTRAINT ck_vouchers_max_discount_non_negative CHECK (((max_discount_amount IS NULL) OR (max_discount_amount >= (0)::numeric))),
    CONSTRAINT ck_vouchers_max_per_customer_positive CHECK ((max_redemptions_per_customer > 0)),
    CONSTRAINT ck_vouchers_max_redemptions_positive CHECK (((max_redemptions IS NULL) OR (max_redemptions > 0))),
    CONSTRAINT ck_vouchers_minimum_amount_non_negative CHECK ((minimum_subscription_amount >= (0)::numeric)),
    CONSTRAINT ck_vouchers_scope_owner CHECK (((((scope_type)::text = 'PLATFORM'::text) AND (organization_id IS NULL) AND (parking_lot_id IS NULL)) OR (((scope_type)::text = 'PARTNER'::text) AND (organization_id IS NOT NULL) AND (parking_lot_id IS NULL)) OR (((scope_type)::text = 'PARKING_LOT'::text) AND (organization_id IS NOT NULL) AND (parking_lot_id IS NOT NULL)))),
    CONSTRAINT ck_vouchers_status CHECK (((status)::text = ANY (ARRAY[('DRAFT'::character varying)::text, ('ACTIVE'::character varying)::text, ('PAUSED'::character varying)::text, ('EXPIRED'::character varying)::text]))),
    CONSTRAINT ck_vouchers_valid_period CHECK (((valid_to IS NULL) OR (valid_to > valid_from)))
);

