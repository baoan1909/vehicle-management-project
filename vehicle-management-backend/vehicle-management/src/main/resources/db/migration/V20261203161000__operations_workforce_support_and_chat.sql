-- Consolidated migration 10/28: operations_workforce_support_and_chat
-- Reproduces the final schema/reference data of the 169 migrations through 20261128120000.
-- Fresh local installation only; never apply over the old Flyway history.

--
-- Name: approval_requests; Type: TABLE; Schema: operations; Owner: -
--

CREATE TABLE operations.approval_requests (
    approval_request_id uuid DEFAULT gen_random_uuid() NOT NULL,
    request_type character varying(50) NOT NULL,
    target_schema character varying(50) NOT NULL,
    target_table character varying(80) NOT NULL,
    target_id uuid NOT NULL,
    status character varying(20) DEFAULT 'PENDING'::character varying NOT NULL,
    requested_by uuid,
    approved_by uuid,
    approved_at timestamp with time zone,
    note text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    idempotency_key character varying(100),
    request_data jsonb DEFAULT '{}'::jsonb NOT NULL,
    decision_data jsonb,
    CONSTRAINT ck_approval_requests_decision_data_object CHECK (((decision_data IS NULL) OR (jsonb_typeof(decision_data) = 'object'::text))),
    CONSTRAINT ck_approval_requests_request_data_object CHECK ((jsonb_typeof(request_data) = 'object'::text)),
    CONSTRAINT ck_approval_requests_status CHECK (((status)::text = ANY (ARRAY[('PENDING'::character varying)::text, ('APPROVED'::character varying)::text, ('REJECTED'::character varying)::text, ('CANCELLED'::character varying)::text])))
);

--
-- Name: avatar_approval_policies; Type: TABLE; Schema: operations; Owner: -
--

CREATE TABLE operations.avatar_approval_policies (
    policy_id uuid NOT NULL,
    auto_approve_enabled boolean DEFAULT false NOT NULL,
    effective_from timestamp with time zone,
    version bigint DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_avatar_approval_policy_effective_from CHECK (((auto_approve_enabled = false) OR (effective_from IS NOT NULL)))
);

--
-- Name: chat_conversation_members; Type: TABLE; Schema: operations; Owner: -
--

CREATE TABLE operations.chat_conversation_members (
    conversation_member_id uuid DEFAULT gen_random_uuid() NOT NULL,
    conversation_id uuid NOT NULL,
    account_id uuid NOT NULL,
    member_role character varying(30) DEFAULT 'MEMBER'::character varying NOT NULL,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    last_read_message_id uuid,
    muted_until timestamp with time zone,
    joined_at timestamp with time zone DEFAULT now() NOT NULL,
    left_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_chat_members_role CHECK (((member_role)::text = ANY (ARRAY[('OWNER'::character varying)::text, ('MEMBER'::character varying)::text, ('ASSIGNEE'::character varying)::text, ('OBSERVER'::character varying)::text, ('CUSTOMER'::character varying)::text]))),
    CONSTRAINT ck_chat_members_status CHECK (((status)::text = ANY (ARRAY[('ACTIVE'::character varying)::text, ('LEFT'::character varying)::text, ('REMOVED'::character varying)::text, ('BLOCKED'::character varying)::text])))
);

--
-- Name: chat_conversations; Type: TABLE; Schema: operations; Owner: -
--

CREATE TABLE operations.chat_conversations (
    conversation_id uuid DEFAULT gen_random_uuid() NOT NULL,
    conversation_type character varying(30) NOT NULL,
    title character varying(200),
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    customer_id uuid,
    support_ticket_id uuid,
    owner_account_id uuid,
    assigned_to uuid,
    related_schema character varying(50),
    related_table character varying(80),
    related_id uuid,
    last_message_id uuid,
    last_message_at timestamp with time zone,
    metadata jsonb,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    organization_id uuid,
    CONSTRAINT ck_chat_conversations_status CHECK (((status)::text = ANY (ARRAY[('ACTIVE'::character varying)::text, ('ARCHIVED'::character varying)::text, ('CLOSED'::character varying)::text]))),
    CONSTRAINT ck_chat_conversations_type CHECK (((conversation_type)::text = ANY ((ARRAY['INTERNAL_DIRECT'::character varying, 'INTERNAL_GROUP'::character varying, 'CUSTOMER_DIRECT'::character varying, 'ASSISTANT_SUPPORT'::character varying, 'SUPPORT_REQUESTER_DIRECT'::character varying, 'SUPPORT_TICKET'::character varying, 'PARKING_SESSION'::character varying, 'BILLING'::character varying, 'LOST_CARD'::character varying, 'SYSTEM_DIRECT'::character varying])::text[]))),
    CONSTRAINT ck_customer_direct_pair_fields CHECK ((((conversation_type)::text <> 'CUSTOMER_DIRECT'::text) OR ((customer_id IS NOT NULL) AND (assigned_to IS NOT NULL))))
);

--
-- Name: chat_message_attachments; Type: TABLE; Schema: operations; Owner: -
--

CREATE TABLE operations.chat_message_attachments (
    attachment_id uuid DEFAULT gen_random_uuid() NOT NULL,
    message_id uuid NOT NULL,
    bucket character varying(20) NOT NULL,
    object_key character varying(255) NOT NULL,
    original_filename character varying(255),
    content_type character varying(100),
    size_bytes bigint,
    checksum_sha256 character varying(64),
    attachment_type character varying(30) DEFAULT 'IMAGE'::character varying NOT NULL,
    width integer,
    height integer,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_chat_attachments_bucket CHECK (((bucket)::text = ANY (ARRAY[('PUBLIC'::character varying)::text, ('PRIVATE'::character varying)::text]))),
    CONSTRAINT ck_chat_attachments_size_non_negative CHECK (((size_bytes IS NULL) OR (size_bytes >= 0))),
    CONSTRAINT ck_chat_attachments_type CHECK (((attachment_type)::text = ANY (ARRAY[('IMAGE'::character varying)::text, ('DOCUMENT'::character varying)::text, ('AUDIO'::character varying)::text, ('PARKING_EVIDENCE'::character varying)::text, ('PAYMENT_PROOF'::character varying)::text])))
);

--
-- Name: chat_messages; Type: TABLE; Schema: operations; Owner: -
--

CREATE TABLE operations.chat_messages (
    message_id uuid DEFAULT gen_random_uuid() NOT NULL,
    conversation_id uuid NOT NULL,
    sender_account_id uuid,
    message_type character varying(30) NOT NULL,
    content text,
    reply_to_message_id uuid,
    related_schema character varying(50),
    related_table character varying(80),
    related_id uuid,
    metadata jsonb,
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp with time zone,
    edited_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    context_ticket_id uuid,
    support_ticket_event_id uuid,
    CONSTRAINT ck_chat_messages_type CHECK (((message_type)::text = ANY ((ARRAY['TEXT'::character varying, 'IMAGE'::character varying, 'FILE'::character varying, 'SYSTEM'::character varying, 'CONTEXT_CARD'::character varying, 'ACTION_CARD'::character varying, 'SUPPORT_REQUEST'::character varying, 'ASSISTANT_TEXT'::character varying, 'TOOL_RESULT'::character varying])::text[])))
);

--
-- Name: shift_assignments; Type: TABLE; Schema: operations; Owner: -
--

CREATE TABLE operations.shift_assignments (
    shift_assignment_id uuid DEFAULT gen_random_uuid() NOT NULL,
    shift_id uuid NOT NULL,
    employee_id uuid NOT NULL,
    gate_id uuid,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    employee_parking_lot_assignment_id uuid,
    CONSTRAINT ck_shift_assignments_status CHECK (((status)::text = ANY (ARRAY[('DRAFT'::character varying)::text, ('SCHEDULED'::character varying)::text, ('ACTIVE'::character varying)::text, ('REMOVED'::character varying)::text])))
);

--
-- Name: shifts; Type: TABLE; Schema: operations; Owner: -
--

CREATE TABLE operations.shifts (
    shift_id uuid DEFAULT gen_random_uuid() NOT NULL,
    shift_code character varying(50) NOT NULL,
    parking_lot_id uuid NOT NULL,
    start_time timestamp with time zone NOT NULL,
    end_time timestamp with time zone NOT NULL,
    status character varying(20) DEFAULT 'OPEN'::character varying NOT NULL,
    opening_cash numeric(12,2),
    closing_cash numeric(12,2),
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    shift_template_id uuid,
    shift_date date NOT NULL,
    shift_type character varying(20) NOT NULL,
    approved_at timestamp with time zone,
    approved_by uuid,
    opened_at timestamp with time zone,
    opened_by uuid,
    closed_at timestamp with time zone,
    closed_by uuid,
    cancelled_at timestamp with time zone,
    cancelled_by uuid,
    cancellation_reason text,
    note text,
    CONSTRAINT ck_shifts_closing_cash CHECK (((closing_cash IS NULL) OR (closing_cash >= (0)::numeric))),
    CONSTRAINT ck_shifts_opening_cash CHECK (((opening_cash IS NULL) OR (opening_cash >= (0)::numeric))),
    CONSTRAINT ck_shifts_shift_type CHECK (((shift_type)::text = ANY (ARRAY[('MORNING'::character varying)::text, ('AFTERNOON'::character varying)::text, ('NIGHT'::character varying)::text]))),
    CONSTRAINT ck_shifts_status CHECK (((status)::text = ANY (ARRAY[('DRAFT'::character varying)::text, ('SCHEDULED'::character varying)::text, ('OPEN'::character varying)::text, ('CLOSED'::character varying)::text, ('CANCELLED'::character varying)::text]))),
    CONSTRAINT ck_shifts_time_order CHECK ((end_time > start_time))
);

--
-- Name: employee_roster_rules; Type: TABLE; Schema: operations; Owner: -
--

CREATE TABLE operations.employee_roster_rules (
    roster_rule_id uuid DEFAULT gen_random_uuid() NOT NULL,
    parking_lot_id uuid NOT NULL,
    employee_id uuid NOT NULL,
    preferred_shift_type character varying(20),
    preferred_gate_id uuid,
    weekly_day_off character varying(10) NOT NULL,
    assignment_mode character varying(20) NOT NULL,
    effective_from date NOT NULL,
    effective_to date,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_roster_rules_assignment_mode CHECK (((assignment_mode)::text = ANY (ARRAY[('FIXED'::character varying)::text, ('RELIEF'::character varying)::text]))),
    CONSTRAINT ck_roster_rules_effective_period CHECK (((effective_to IS NULL) OR (effective_to >= effective_from))),
    CONSTRAINT ck_roster_rules_mode_fields CHECK (((((assignment_mode)::text = 'FIXED'::text) AND (preferred_shift_type IS NOT NULL) AND (preferred_gate_id IS NOT NULL)) OR (((assignment_mode)::text = 'RELIEF'::text) AND (preferred_shift_type IS NULL) AND (preferred_gate_id IS NULL)))),
    CONSTRAINT ck_roster_rules_shift_type CHECK (((preferred_shift_type IS NULL) OR ((preferred_shift_type)::text = ANY (ARRAY[('MORNING'::character varying)::text, ('AFTERNOON'::character varying)::text, ('NIGHT'::character varying)::text])))),
    CONSTRAINT ck_roster_rules_status CHECK (((status)::text = ANY (ARRAY[('ACTIVE'::character varying)::text, ('INACTIVE'::character varying)::text]))),
    CONSTRAINT ck_roster_rules_weekly_day_off CHECK (((weekly_day_off)::text = ANY (ARRAY[('MONDAY'::character varying)::text, ('TUESDAY'::character varying)::text, ('WEDNESDAY'::character varying)::text, ('THURSDAY'::character varying)::text, ('FRIDAY'::character varying)::text, ('SATURDAY'::character varying)::text, ('SUNDAY'::character varying)::text])))
);

--
-- Name: guest_support_requests; Type: TABLE; Schema: operations; Owner: -
--

CREATE TABLE operations.guest_support_requests (
    guest_support_request_id uuid NOT NULL,
    public_reference_code character varying(32) NOT NULL,
    category_id uuid NOT NULL,
    title character varying(150) NOT NULL,
    content character varying(4000) NOT NULL,
    email character varying(254),
    phone character varying(20),
    contact_hash character varying(64) NOT NULL,
    ip_hash character varying(64) NOT NULL,
    session_hash character varying(64),
    idempotency_hash character varying(64) NOT NULL,
    capability_token_hash character varying(64) NOT NULL,
    capability_expires_at timestamp with time zone NOT NULL,
    retention_expires_at timestamp with time zone NOT NULL,
    status character varying(30) DEFAULT 'OPEN'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_guest_support_contact CHECK (((email IS NOT NULL) OR (phone IS NOT NULL))),
    CONSTRAINT ck_guest_support_status CHECK (((status)::text = ANY ((ARRAY['OPEN'::character varying, 'IN_PROGRESS'::character varying, 'RESOLVED'::character varying, 'CLOSED'::character varying])::text[])))
);

--
-- Name: onboarding_approval_policies; Type: TABLE; Schema: operations; Owner: -
--

CREATE TABLE operations.onboarding_approval_policies (
    policy_id uuid NOT NULL,
    policy_type character varying(50) NOT NULL,
    auto_approve_enabled boolean DEFAULT false NOT NULL,
    effective_from timestamp with time zone,
    version bigint DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_onboarding_approval_policy_effective_from CHECK (((auto_approve_enabled = false) OR (effective_from IS NOT NULL))),
    CONSTRAINT ck_onboarding_approval_policy_type CHECK (((policy_type)::text = ANY ((ARRAY['CUSTOMER_ONBOARDING'::character varying, 'PARTNER_REGISTRATION'::character varying])::text[])))
);

--
-- Name: parking_lot_work_queue; Type: TABLE; Schema: operations; Owner: -
--

CREATE TABLE operations.parking_lot_work_queue (
    work_item_id uuid DEFAULT gen_random_uuid() NOT NULL,
    organization_id uuid NOT NULL,
    parking_lot_id uuid NOT NULL,
    queue_type character varying(50) NOT NULL,
    current_assignee uuid,
    status character varying(20) DEFAULT 'OPEN'::character varying NOT NULL,
    payload jsonb DEFAULT '{}'::jsonb NOT NULL,
    handled_by uuid,
    handled_at timestamp with time zone,
    reassigned_at timestamp with time zone,
    version bigint DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_parking_lot_work_queue_status CHECK (((status)::text = ANY ((ARRAY['OPEN'::character varying, 'IN_PROGRESS'::character varying, 'RESOLVED'::character varying, 'CANCELLED'::character varying])::text[])))
);

--
-- Name: shift_templates; Type: TABLE; Schema: operations; Owner: -
--

CREATE TABLE operations.shift_templates (
    shift_template_id uuid DEFAULT gen_random_uuid() NOT NULL,
    parking_lot_id uuid NOT NULL,
    shift_type character varying(20) NOT NULL,
    name character varying(100) NOT NULL,
    start_local_time time without time zone NOT NULL,
    end_local_time time without time zone NOT NULL,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_shift_templates_duration CHECK ((
CASE
    WHEN (end_local_time > start_local_time) THEN (end_local_time - start_local_time)
    ELSE ((end_local_time - start_local_time) + '24:00:00'::interval)
END = '08:00:00'::interval)),
    CONSTRAINT ck_shift_templates_name_not_blank CHECK ((btrim((name)::text) <> ''::text)),
    CONSTRAINT ck_shift_templates_shift_type CHECK (((shift_type)::text = ANY (ARRAY[('MORNING'::character varying)::text, ('AFTERNOON'::character varying)::text, ('NIGHT'::character varying)::text]))),
    CONSTRAINT ck_shift_templates_status CHECK (((status)::text = ANY (ARRAY[('ACTIVE'::character varying)::text, ('INACTIVE'::character varying)::text]))),
    CONSTRAINT ck_shift_templates_time_not_equal CHECK ((start_local_time <> end_local_time))
);

--
-- Name: support_ticket_categories; Type: TABLE; Schema: operations; Owner: -
--

CREATE TABLE operations.support_ticket_categories (
    category_id uuid DEFAULT gen_random_uuid() NOT NULL,
    code character varying(50) NOT NULL,
    name character varying(150) NOT NULL,
    description text,
    priority character varying(20) DEFAULT 'NORMAL'::character varying NOT NULL,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    audience_type character varying(20) DEFAULT 'ALL'::character varying NOT NULL,
    feature_code character varying(100),
    permission_match_mode character varying(10) DEFAULT 'ANY'::character varying NOT NULL,
    display_order integer DEFAULT 0 NOT NULL,
    CONSTRAINT ck_support_ticket_categories_audience CHECK (((audience_type)::text = ANY ((ARRAY['CUSTOMER'::character varying, 'INTERNAL'::character varying])::text[]))),
    CONSTRAINT ck_support_ticket_categories_display_order CHECK ((display_order >= 0)),
    CONSTRAINT ck_support_ticket_categories_permission_match CHECK (((permission_match_mode)::text = ANY ((ARRAY['ANY'::character varying, 'ALL'::character varying])::text[]))),
    CONSTRAINT ck_support_ticket_categories_priority CHECK (((priority)::text = ANY (ARRAY[('LOW'::character varying)::text, ('NORMAL'::character varying)::text, ('HIGH'::character varying)::text, ('URGENT'::character varying)::text]))),
    CONSTRAINT ck_support_ticket_categories_status CHECK (((status)::text = ANY (ARRAY[('ACTIVE'::character varying)::text, ('INACTIVE'::character varying)::text])))
);

--
-- Name: support_ticket_category_permissions; Type: TABLE; Schema: operations; Owner: -
--

CREATE TABLE operations.support_ticket_category_permissions (
    category_permission_id uuid DEFAULT gen_random_uuid() NOT NULL,
    category_id uuid NOT NULL,
    permission_id uuid NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid
);

--
-- Name: support_ticket_conversation_links; Type: TABLE; Schema: operations; Owner: -
--

CREATE TABLE operations.support_ticket_conversation_links (
    support_ticket_conversation_link_id uuid DEFAULT gen_random_uuid() NOT NULL,
    support_ticket_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    link_reason character varying(20) NOT NULL,
    linked_at timestamp with time zone DEFAULT now() NOT NULL,
    unlinked_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    linked_by_account_id uuid,
    CONSTRAINT ck_support_ticket_conversation_links_reason CHECK (((link_reason)::text = ANY ((ARRAY['FIRST_REPLY'::character varying, 'REASSIGNED'::character varying, 'REOPENED'::character varying])::text[]))),
    CONSTRAINT ck_support_ticket_conversation_links_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'HISTORICAL'::character varying])::text[])))
);

--
-- Name: support_ticket_events; Type: TABLE; Schema: operations; Owner: -
--

CREATE TABLE operations.support_ticket_events (
    event_id uuid DEFAULT gen_random_uuid() NOT NULL,
    support_ticket_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    actor_account_id uuid,
    event_type character varying(30) NOT NULL,
    from_status character varying(20),
    to_status character varying(20),
    snapshot_status character varying(20) NOT NULL,
    snapshot_payload jsonb NOT NULL,
    idempotency_key character varying(100) NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_support_ticket_events_from_status CHECK (((from_status IS NULL) OR ((from_status)::text = ANY ((ARRAY['OPEN'::character varying, 'IN_PROGRESS'::character varying, 'RESOLVED'::character varying, 'CLOSED'::character varying])::text[])))),
    CONSTRAINT ck_support_ticket_events_snapshot_status CHECK (((snapshot_status)::text = ANY ((ARRAY['OPEN'::character varying, 'IN_PROGRESS'::character varying, 'RESOLVED'::character varying, 'CLOSED'::character varying])::text[]))),
    CONSTRAINT ck_support_ticket_events_to_status CHECK (((to_status IS NULL) OR ((to_status)::text = ANY ((ARRAY['OPEN'::character varying, 'IN_PROGRESS'::character varying, 'RESOLVED'::character varying, 'CLOSED'::character varying])::text[])))),
    CONSTRAINT ck_support_ticket_events_type CHECK (((event_type)::text = ANY ((ARRAY['SHARED'::character varying, 'STARTED_PROCESSING'::character varying, 'RESOLVED'::character varying, 'REOPENED'::character varying, 'CLOSED'::character varying, 'LEGACY_IMPORTED'::character varying])::text[])))
);

--
-- Name: support_tickets; Type: TABLE; Schema: operations; Owner: -
--

CREATE TABLE operations.support_tickets (
    support_ticket_id uuid DEFAULT gen_random_uuid() NOT NULL,
    title character varying(200) NOT NULL,
    content text NOT NULL,
    status character varying(20) DEFAULT 'OPEN'::character varying NOT NULL,
    assigned_to uuid,
    resolved_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    category_id uuid NOT NULL,
    resolution_note text,
    closed_at timestamp with time zone,
    closed_by uuid,
    reopen_count integer DEFAULT 0 NOT NULL,
    last_reopened_at timestamp with time zone,
    source character varying(30) DEFAULT 'SELF_SERVICE_PORTAL'::character varying NOT NULL,
    source_conversation_id uuid,
    source_message_id uuid,
    idempotency_key character varying(100),
    first_responded_at timestamp with time zone,
    requester_account_id uuid NOT NULL,
    requester_role_code character varying(50) NOT NULL,
    requester_name_snapshot character varying(150),
    requester_email_snapshot character varying(255),
    organization_id uuid,
    parking_lot_id uuid,
    feature_code character varying(100),
    context_key character varying(255),
    last_context_activity_at timestamp with time zone,
    auto_close_at timestamp with time zone,
    close_reason character varying(30),
    CONSTRAINT ck_support_tickets_auto_close_state CHECK (((((status)::text = 'RESOLVED'::text) AND (auto_close_at IS NOT NULL)) OR (((status)::text <> 'RESOLVED'::text) AND (auto_close_at IS NULL)))),
    CONSTRAINT ck_support_tickets_close_reason CHECK (((close_reason IS NULL) OR ((close_reason)::text = ANY ((ARRAY['MANUAL'::character varying, 'INACTIVITY'::character varying, 'SYSTEM_MAINTENANCE'::character varying])::text[])))),
    CONSTRAINT ck_support_tickets_closed_reason_state CHECK (((((status)::text = 'CLOSED'::text) AND (close_reason IS NOT NULL)) OR (((status)::text <> 'CLOSED'::text) AND (close_reason IS NULL)))),
    CONSTRAINT ck_support_tickets_reopen_count_non_negative CHECK ((reopen_count >= 0)),
    CONSTRAINT ck_support_tickets_source CHECK (((source)::text = ANY ((ARRAY['SELF_SERVICE_PORTAL'::character varying, 'ASSISTANT_CHAT'::character varying, 'SUPPORT_CONVERSATION'::character varying, 'SYSTEM_CREATED'::character varying])::text[]))),
    CONSTRAINT ck_support_tickets_status CHECK (((status)::text = ANY (ARRAY[('OPEN'::character varying)::text, ('IN_PROGRESS'::character varying)::text, ('RESOLVED'::character varying)::text, ('CLOSED'::character varying)::text])))
);

