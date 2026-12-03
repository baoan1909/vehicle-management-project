-- Consolidated migration 03/28: organizations_and_account_lifecycle
-- Reproduces the final schema/reference data of the 169 migrations through 20261128120000.
-- Fresh local installation only; never apply over the old Flyway history.

--
-- Name: account_deletion_cleanup_items; Type: TABLE; Schema: iam; Owner: -
--

CREATE TABLE iam.account_deletion_cleanup_items (
    cleanup_item_id uuid DEFAULT gen_random_uuid() NOT NULL,
    request_id uuid NOT NULL,
    organization_id uuid,
    resource_type character varying(50) NOT NULL,
    external_identifier character varying(1000) NOT NULL,
    scheduled_at timestamp with time zone NOT NULL,
    status character varying(30) DEFAULT 'SCHEDULED'::character varying NOT NULL,
    attempt_count integer DEFAULT 0 NOT NULL,
    next_retry_at timestamp with time zone,
    processing_lease_until timestamp with time zone,
    claim_token character varying(100),
    last_error character varying(1000),
    completed_at timestamp with time zone,
    version bigint DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_account_deletion_cleanup_attempt CHECK ((attempt_count >= 0)),
    CONSTRAINT ck_account_deletion_cleanup_status CHECK (((status)::text = ANY ((ARRAY['SCHEDULED'::character varying, 'PROCESSING'::character varying, 'RETRY'::character varying, 'COMPLETED'::character varying, 'REVIEW_REQUIRED'::character varying])::text[])))
);

--
-- Name: account_deletion_organization_scopes; Type: TABLE; Schema: iam; Owner: -
--

CREATE TABLE iam.account_deletion_organization_scopes (
    scope_id uuid DEFAULT gen_random_uuid() NOT NULL,
    request_id uuid NOT NULL,
    organization_id uuid NOT NULL,
    previous_organization_status character varying(30) NOT NULL,
    closure_status character varying(30) DEFAULT 'GRACE_PERIOD'::character varying NOT NULL,
    captured_at timestamp with time zone DEFAULT now() NOT NULL,
    completed_at timestamp with time zone,
    version bigint DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_account_deletion_scope_previous_status CHECK (((previous_organization_status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'SUSPENDED'::character varying])::text[]))),
    CONSTRAINT ck_account_deletion_scope_status CHECK (((closure_status)::text = ANY ((ARRAY['GRACE_PERIOD'::character varying, 'PROCESSING'::character varying, 'CANCELLED'::character varying, 'BLOCKED'::character varying, 'COMPLETED'::character varying])::text[])))
);

--
-- Name: account_deletion_requests; Type: TABLE; Schema: iam; Owner: -
--

CREATE TABLE iam.account_deletion_requests (
    request_id uuid DEFAULT gen_random_uuid() NOT NULL,
    account_id uuid NOT NULL,
    status character varying(30) NOT NULL,
    requested_at timestamp with time zone NOT NULL,
    scheduled_deletion_at timestamp with time zone NOT NULL,
    cancelled_at timestamp with time zone,
    cancellation_reason character varying(500),
    processing_started_at timestamp with time zone,
    processing_lease_until timestamp with time zone,
    completed_at timestamp with time zone,
    attempt_count integer DEFAULT 0 NOT NULL,
    next_retry_at timestamp with time zone,
    claim_token character varying(100),
    last_error_code character varying(100),
    last_error_message character varying(1000),
    version bigint DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    previous_account_status character varying(30) NOT NULL,
    identity_provider_subject_snapshot character varying(255),
    active_subscription_no_refund_confirmed boolean DEFAULT false NOT NULL,
    CONSTRAINT ck_account_deletion_previous_status CHECK (((previous_account_status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'LOCKED'::character varying, 'DISABLED'::character varying, 'PENDING'::character varying])::text[]))),
    CONSTRAINT ck_account_deletion_request_attempt CHECK ((attempt_count >= 0)),
    CONSTRAINT ck_account_deletion_request_schedule CHECK ((scheduled_deletion_at > requested_at)),
    CONSTRAINT ck_account_deletion_request_status CHECK (((status)::text = ANY ((ARRAY['GRACE_PERIOD'::character varying, 'CANCELLED'::character varying, 'PROCESSING'::character varying, 'RETRY'::character varying, 'BLOCKED'::character varying, 'REVIEW_REQUIRED'::character varying, 'COMPLETED'::character varying])::text[])))
);

--
-- Name: member_parking_lot_scopes; Type: TABLE; Schema: iam; Owner: -
--

CREATE TABLE iam.member_parking_lot_scopes (
    member_parking_lot_scope_id uuid NOT NULL,
    organization_membership_id uuid NOT NULL,
    parking_lot_id uuid NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid
);

--
-- Name: organization_memberships; Type: TABLE; Schema: iam; Owner: -
--

CREATE TABLE iam.organization_memberships (
    organization_membership_id uuid NOT NULL,
    organization_id uuid NOT NULL,
    account_id uuid NOT NULL,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_organization_memberships_status CHECK (((status)::text = ANY (ARRAY[('ACTIVE'::character varying)::text, ('INACTIVE'::character varying)::text])))
);

--
-- Name: organizations; Type: TABLE; Schema: iam; Owner: -
--

CREATE TABLE iam.organizations (
    organization_id uuid NOT NULL,
    code character varying(50) NOT NULL,
    name character varying(150) NOT NULL,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    address_detail text,
    ward_code character varying(20),
    district_code character varying(20),
    address_display text,
    province_code character varying(20),
    closed_at timestamp with time zone,
    closed_by uuid,
    closure_reason character varying(500),
    closure_request_id uuid,
    catalog_seeded_at timestamp with time zone,
    CONSTRAINT ck_organizations_address_structured CHECK ((((address_display IS NULL) AND (address_detail IS NULL) AND (province_code IS NULL) AND (ward_code IS NULL) AND (district_code IS NULL)) OR ((address_display IS NOT NULL) AND (((address_detail IS NULL) AND (province_code IS NULL) AND (ward_code IS NULL) AND (district_code IS NULL)) OR ((address_detail IS NOT NULL) AND (province_code IS NOT NULL) AND (ward_code IS NOT NULL)))))),
    CONSTRAINT ck_organizations_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'CLOSING'::character varying, 'SUSPENDED'::character varying, 'CLOSED'::character varying])::text[])))
);

--
-- Name: parking_lot_management_assignments; Type: TABLE; Schema: iam; Owner: -
--

CREATE TABLE iam.parking_lot_management_assignments (
    assignment_id uuid DEFAULT gen_random_uuid() NOT NULL,
    organization_id uuid NOT NULL,
    parking_lot_id uuid NOT NULL,
    manager_account_id uuid NOT NULL,
    management_role character varying(20) NOT NULL,
    status character varying(30) NOT NULL,
    effective_from timestamp with time zone NOT NULL,
    effective_to timestamp with time zone,
    accepted_at timestamp with time zone,
    assigned_by uuid NOT NULL,
    ended_by uuid,
    end_reason character varying(500),
    handover_note character varying(1000),
    version bigint DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_management_assignment_ended CHECK ((((status)::text <> 'ENDED'::text) OR ((effective_to IS NOT NULL) AND (ended_by IS NOT NULL)))),
    CONSTRAINT ck_management_assignment_period CHECK (((effective_to IS NULL) OR (effective_to > effective_from))),
    CONSTRAINT ck_management_assignment_role CHECK (((management_role)::text = ANY ((ARRAY['PRIMARY'::character varying, 'SUPPORT'::character varying])::text[]))),
    CONSTRAINT ck_management_assignment_status CHECK (((status)::text = ANY ((ARRAY['PENDING_ACCEPTANCE'::character varying, 'ACTIVE'::character varying, 'ENDED'::character varying, 'CANCELLED'::character varying])::text[])))
);

