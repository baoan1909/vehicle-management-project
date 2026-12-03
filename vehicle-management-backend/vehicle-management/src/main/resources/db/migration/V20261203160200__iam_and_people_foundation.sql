-- Consolidated migration 02/28: iam_and_people_foundation
-- Reproduces the final schema/reference data of the 169 migrations through 20261128120000.
-- Fresh local installation only; never apply over the old Flyway history.

--
-- Name: account_identities; Type: TABLE; Schema: iam; Owner: -
--

CREATE TABLE iam.account_identities (
    account_identity_id uuid DEFAULT gen_random_uuid() NOT NULL,
    account_id uuid NOT NULL,
    provider character varying(50) NOT NULL,
    provider_subject character varying(255) NOT NULL,
    provider_username character varying(255),
    provider_email public.citext,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_account_identities_provider CHECK (((provider)::text = ANY ((ARRAY['GOOGLE'::character varying, 'FACEBOOK'::character varying])::text[])))
);

--
-- Name: account_status_history; Type: TABLE; Schema: iam; Owner: -
--

CREATE TABLE iam.account_status_history (
    account_status_history_id uuid DEFAULT gen_random_uuid() NOT NULL,
    account_id uuid NOT NULL,
    old_status character varying(20),
    new_status character varying(20) NOT NULL,
    reason text,
    changed_at timestamp with time zone DEFAULT now() NOT NULL,
    changed_by uuid,
    CONSTRAINT ck_account_status_history_new_status CHECK (((new_status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'LOCKED'::character varying, 'DISABLED'::character varying, 'PENDING'::character varying, 'PENDING_DELETION'::character varying, 'DELETED'::character varying])::text[])))
);

--
-- Name: accounts; Type: TABLE; Schema: iam; Owner: -
--

CREATE TABLE iam.accounts (
    account_id uuid DEFAULT gen_random_uuid() NOT NULL,
    user_profile_id uuid,
    username character varying(100) NOT NULL,
    email public.citext NOT NULL,
    role_id uuid NOT NULL,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    last_login_at timestamp with time zone,
    failed_login_count integer DEFAULT 0 NOT NULL,
    locked_until timestamp with time zone,
    password_changed_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    keycloak_user_id character varying(255),
    CONSTRAINT ck_accounts_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'LOCKED'::character varying, 'DISABLED'::character varying, 'PENDING'::character varying, 'PENDING_DELETION'::character varying, 'DELETED'::character varying])::text[])))
);

--
-- Name: employee_parking_lot_assignments; Type: TABLE; Schema: people; Owner: -
--

CREATE TABLE people.employee_parking_lot_assignments (
    assignment_id uuid DEFAULT gen_random_uuid() NOT NULL,
    organization_id uuid NOT NULL,
    parking_lot_id uuid NOT NULL,
    employee_id uuid NOT NULL,
    assignment_type character varying(20) NOT NULL,
    status character varying(20) NOT NULL,
    effective_from timestamp with time zone NOT NULL,
    effective_to timestamp with time zone,
    assigned_by_account_id uuid NOT NULL,
    assignment_source character varying(20) NOT NULL,
    ended_by_account_id uuid,
    end_reason character varying(500),
    version bigint DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_employee_lot_assignment_ended CHECK ((((status)::text <> 'ENDED'::text) OR (effective_to IS NOT NULL))),
    CONSTRAINT ck_employee_lot_assignment_period CHECK (((effective_to IS NULL) OR (effective_to > effective_from))),
    CONSTRAINT ck_employee_lot_assignment_source CHECK (((assignment_source)::text = ANY ((ARRAY['PARTNER'::character varying, 'MANAGER'::character varying, 'MIGRATION'::character varying])::text[]))),
    CONSTRAINT ck_employee_lot_assignment_status CHECK (((status)::text = ANY ((ARRAY['SCHEDULED'::character varying, 'ACTIVE'::character varying, 'SUSPENDED'::character varying, 'ENDED'::character varying, 'CANCELLED'::character varying, 'PENDING_REVIEW'::character varying])::text[]))),
    CONSTRAINT ck_employee_lot_assignment_type CHECK (((assignment_type)::text = ANY ((ARRAY['PRIMARY'::character varying, 'SUPPORT'::character varying, 'TEMPORARY'::character varying])::text[])))
);

--
-- Name: permission_actions; Type: TABLE; Schema: iam; Owner: -
--

CREATE TABLE iam.permission_actions (
    action_id uuid DEFAULT gen_random_uuid() NOT NULL,
    code character varying(50) NOT NULL,
    name character varying(150) NOT NULL,
    description text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_permission_actions_code_upper CHECK (((code)::text = upper((code)::text)))
);

--
-- Name: permission_modules; Type: TABLE; Schema: iam; Owner: -
--

CREATE TABLE iam.permission_modules (
    module_id uuid DEFAULT gen_random_uuid() NOT NULL,
    code character varying(50) NOT NULL,
    name character varying(150) NOT NULL,
    description text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_permission_modules_code_upper CHECK (((code)::text = upper((code)::text)))
);

--
-- Name: permission_scopes; Type: TABLE; Schema: iam; Owner: -
--

CREATE TABLE iam.permission_scopes (
    scope_id uuid DEFAULT gen_random_uuid() NOT NULL,
    code character varying(50) NOT NULL,
    name character varying(150) NOT NULL,
    description text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_permission_scopes_code_upper CHECK (((code)::text = upper((code)::text)))
);

--
-- Name: permissions; Type: TABLE; Schema: iam; Owner: -
--

CREATE TABLE iam.permissions (
    permission_id uuid DEFAULT gen_random_uuid() NOT NULL,
    permission_code character varying(100) NOT NULL,
    name character varying(150) NOT NULL,
    description text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    module_id uuid NOT NULL,
    action_id uuid NOT NULL,
    scope_id uuid NOT NULL,
    CONSTRAINT ck_permissions_code_upper CHECK (((permission_code)::text = upper((permission_code)::text)))
);

--
-- Name: role_permissions; Type: TABLE; Schema: iam; Owner: -
--

CREATE TABLE iam.role_permissions (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    role_id uuid NOT NULL,
    permission_id uuid NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    is_active boolean DEFAULT true NOT NULL,
    is_system boolean DEFAULT false NOT NULL
);

--
-- Name: roles; Type: TABLE; Schema: iam; Owner: -
--

CREATE TABLE iam.roles (
    role_id uuid DEFAULT gen_random_uuid() NOT NULL,
    code character varying(50) NOT NULL,
    name character varying(100) NOT NULL,
    description text,
    is_system boolean DEFAULT false NOT NULL,
    is_active boolean DEFAULT true NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_roles_code_upper CHECK (((code)::text = upper((code)::text)))
);

--
-- Name: customer_favorite_parking_lots; Type: TABLE; Schema: people; Owner: -
--

CREATE TABLE people.customer_favorite_parking_lots (
    customer_id uuid NOT NULL,
    parking_lot_id uuid NOT NULL,
    is_favorite boolean DEFAULT true NOT NULL,
    favorited_at timestamp with time zone DEFAULT now() NOT NULL,
    unfavorited_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid
);

--
-- Name: customer_vehicles; Type: TABLE; Schema: people; Owner: -
--

CREATE TABLE people.customer_vehicles (
    customer_vehicle_id uuid DEFAULT gen_random_uuid() NOT NULL,
    customer_id uuid NOT NULL,
    vehicle_type_id uuid NOT NULL,
    license_plate character varying(20),
    brand character varying(80),
    color character varying(50),
    is_default boolean DEFAULT false NOT NULL,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    license_plate_normalized character varying(20) GENERATED ALWAYS AS (NULLIF(regexp_replace(upper((license_plate)::text), '[ .-]'::text, ''::text, 'g'::text), ''::text)) STORED,
    CONSTRAINT ck_customer_vehicle_plate_normalized_ascii CHECK (((license_plate_normalized IS NULL) OR ((license_plate_normalized)::text ~ '^[A-Z0-9]+$'::text))),
    CONSTRAINT ck_customer_vehicles_status CHECK (((status)::text = ANY (ARRAY[('ACTIVE'::character varying)::text, ('INACTIVE'::character varying)::text, ('BLOCKED'::character varying)::text])))
);

--
-- Name: customers; Type: TABLE; Schema: people; Owner: -
--

CREATE TABLE people.customers (
    customer_id uuid DEFAULT gen_random_uuid() NOT NULL,
    user_profile_id uuid NOT NULL,
    customer_code character varying(50) NOT NULL,
    customer_type character varying(20) DEFAULT 'REGISTERED'::character varying NOT NULL,
    approval_status character varying(20) DEFAULT 'PENDING'::character varying NOT NULL,
    approved_by uuid,
    approved_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    CONSTRAINT ck_customers_approval_status CHECK (((approval_status)::text = ANY (ARRAY[('PENDING'::character varying)::text, ('APPROVED'::character varying)::text, ('REJECTED'::character varying)::text, ('SUSPENDED'::character varying)::text]))),
    CONSTRAINT ck_customers_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'INACTIVE'::character varying, 'DELETED'::character varying])::text[]))),
    CONSTRAINT ck_customers_type CHECK (((customer_type)::text = ANY (ARRAY[('REGISTERED'::character varying)::text, ('VIP'::character varying)::text])))
);

--
-- Name: employees; Type: TABLE; Schema: people; Owner: -
--

CREATE TABLE people.employees (
    employee_id uuid DEFAULT gen_random_uuid() NOT NULL,
    user_profile_id uuid NOT NULL,
    employee_code character varying(100) NOT NULL,
    job_title character varying(100),
    hired_at date,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_employees_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'INACTIVE'::character varying, 'SUSPENDED'::character varying, 'DELETED'::character varying])::text[])))
);

--
-- Name: user_profile_avatars; Type: TABLE; Schema: people; Owner: -
--

CREATE TABLE people.user_profile_avatars (
    avatar_id uuid DEFAULT gen_random_uuid() NOT NULL,
    user_profile_id uuid NOT NULL,
    object_key character varying(255) NOT NULL,
    original_filename character varying(255),
    content_type character varying(100),
    size_bytes bigint,
    checksum_sha256 character varying(64),
    bucket character varying(20) NOT NULL,
    status character varying(30) NOT NULL,
    is_current boolean DEFAULT false NOT NULL,
    uploaded_by_account_id uuid,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_user_profile_avatars_bucket CHECK (((bucket)::text = ANY (ARRAY[('PUBLIC'::character varying)::text, ('PRIVATE'::character varying)::text]))),
    CONSTRAINT ck_user_profile_avatars_current_active CHECK (((is_current = false) OR ((status)::text = 'ACTIVE'::text))),
    CONSTRAINT ck_user_profile_avatars_size_non_negative CHECK (((size_bytes IS NULL) OR (size_bytes >= 0))),
    CONSTRAINT ck_user_profile_avatars_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'ACTIVE'::character varying, 'REJECTED'::character varying, 'CANCELLED'::character varying, 'REPLACED'::character varying, 'DELETED'::character varying])::text[])))
);

--
-- Name: user_profiles; Type: TABLE; Schema: people; Owner: -
--

CREATE TABLE people.user_profiles (
    user_profile_id uuid DEFAULT gen_random_uuid() NOT NULL,
    full_name character varying(150) NOT NULL,
    date_of_birth date,
    gender character varying(20),
    phone_number character varying(100),
    identify_card character varying(100),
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
    CONSTRAINT ck_user_profiles_address_structured CHECK ((((address_display IS NULL) AND (address_detail IS NULL) AND (province_code IS NULL) AND (ward_code IS NULL) AND (district_code IS NULL)) OR ((address_display IS NOT NULL) AND (((address_detail IS NULL) AND (province_code IS NULL) AND (ward_code IS NULL) AND (district_code IS NULL)) OR ((address_detail IS NOT NULL) AND (province_code IS NOT NULL) AND (ward_code IS NOT NULL)))))),
    CONSTRAINT ck_user_profiles_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'INACTIVE'::character varying, 'SUSPENDED'::character varying, 'DELETED'::character varying])::text[])))
);

