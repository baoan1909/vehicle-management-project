-- Consolidated migration 11/28: notifications_and_user_guides
-- Reproduces the final schema/reference data of the 169 migrations through 20261128120000.
-- Fresh local installation only; never apply over the old Flyway history.

--
-- Name: broadcast_announcements; Type: TABLE; Schema: notification; Owner: -
--

CREATE TABLE notification.broadcast_announcements (
    broadcast_id uuid DEFAULT gen_random_uuid() NOT NULL,
    notification_type character varying(80) NOT NULL,
    title character varying(200) NOT NULL,
    message text NOT NULL,
    audience_type character varying(30) NOT NULL,
    role_codes jsonb,
    start_at timestamp with time zone NOT NULL,
    end_at timestamp with time zone,
    enabled boolean DEFAULT true NOT NULL,
    redirect_url character varying(1000),
    status character varying(30) NOT NULL,
    published_at timestamp with time zone,
    cancelled_at timestamp with time zone,
    related_schema character varying(50),
    related_table character varying(80),
    related_id uuid,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    display_order integer DEFAULT 100 NOT NULL,
    CONSTRAINT ck_broadcast_announcements_audience_type CHECK (((audience_type)::text = ANY (ARRAY[('ALL_ACTIVE_ACCOUNTS'::character varying)::text, ('ROLE_CODES'::character varying)::text]))),
    CONSTRAINT ck_broadcast_announcements_display_order CHECK ((display_order >= 1)),
    CONSTRAINT ck_broadcast_announcements_period CHECK (((end_at IS NULL) OR (end_at >= start_at))),
    CONSTRAINT ck_broadcast_announcements_role_audience CHECK ((((audience_type)::text <> 'ROLE_CODES'::text) OR
CASE
    WHEN (jsonb_typeof(role_codes) = 'array'::text) THEN (jsonb_array_length(role_codes) > 0)
    ELSE false
END)),
    CONSTRAINT ck_broadcast_announcements_role_codes_json CHECK (((role_codes IS NULL) OR (jsonb_typeof(role_codes) = 'array'::text))),
    CONSTRAINT ck_broadcast_announcements_status CHECK (((status)::text = ANY (ARRAY[('DRAFT'::character varying)::text, ('PUBLISHED'::character varying)::text, ('CANCELLED'::character varying)::text]))),
    CONSTRAINT ck_broadcast_announcements_type CHECK (((notification_type)::text = ANY ((ARRAY['SYSTEM_NOTICE'::character varying, 'SUBSCRIPTION_REQUESTED'::character varying, 'SUBSCRIPTION_APPROVED'::character varying, 'SUBSCRIPTION_REJECTED'::character varying, 'SUBSCRIPTION_EXPIRING_SOON'::character varying, 'SUBSCRIPTION_EXPIRED'::character varying, 'SUBSCRIPTION_CANCELLED'::character varying, 'SUBSCRIPTION_PAYMENT_COMPLETED'::character varying, 'INVOICE_CREATED'::character varying, 'PAYMENT_SUCCEEDED'::character varying, 'PAYMENT_FAILED'::character varying, 'SUPPORT_TICKET_CREATED'::character varying, 'SUPPORT_TICKET_ASSIGNED'::character varying, 'SUPPORT_TICKET_IN_PROGRESS'::character varying, 'SUPPORT_TICKET_RESPONDED'::character varying, 'SUPPORT_TICKET_REOPENED'::character varying, 'SUPPORT_TICKET_CLOSED'::character varying, 'SHIFT_ASSIGNED'::character varying, 'SHIFT_CHANGED'::character varying, 'SHIFT_CANCELLED'::character varying, 'DEVICE_OFFLINE'::character varying, 'DEVICE_MAINTENANCE'::character varying, 'LANE_ACTIVATED'::character varying, 'LANE_MAINTENANCE'::character varying, 'LANE_CLOSED'::character varying, 'PARKING_LOT_MAINTENANCE'::character varying, 'PRICE_PLAN_CHANGED'::character varying, 'PRICE_RULE_CHANGED'::character varying, 'TICKET_TYPE_CHANGED'::character varying, 'ACCOUNT_REGISTERED'::character varying, 'ACCOUNT_PROVISIONED'::character varying, 'ACCOUNT_ACCESS_CHANGED'::character varying, 'ACCOUNT_STATUS_CHANGED'::character varying, 'ACCOUNT_PROFILE_SUBMITTED'::character varying, 'AVATAR_APPROVAL_SUBMITTED'::character varying, 'AVATAR_APPROVED'::character varying, 'AVATAR_REJECTED'::character varying, 'CUSTOMER_ONBOARDING_APPROVED'::character varying, 'CUSTOMER_ONBOARDING_REJECTED'::character varying, 'CUSTOMER_ONBOARDING_RESUBMITTED'::character varying, 'INTERNAL_EMPLOYEE_APPROVED'::character varying, 'INTERNAL_EMPLOYEE_REJECTED'::character varying, 'INTERNAL_EMPLOYEE_RESUBMITTED'::character varying, 'SYSTEM_ADMIN_APPROVED'::character varying, 'SYSTEM_ADMIN_REJECTED'::character varying, 'SYSTEM_ADMIN_RESUBMITTED'::character varying])::text[])))
);

--
-- Name: notifications; Type: TABLE; Schema: notification; Owner: -
--

CREATE TABLE notification.notifications (
    notification_id uuid DEFAULT gen_random_uuid() NOT NULL,
    account_id uuid,
    channel character varying(20) NOT NULL,
    title character varying(200) NOT NULL,
    message text NOT NULL,
    status character varying(20) DEFAULT 'PENDING'::character varying NOT NULL,
    sent_at timestamp with time zone,
    read_at timestamp with time zone,
    related_schema character varying(50),
    related_table character varying(80),
    related_id uuid,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    realtime_delivered_at timestamp with time zone,
    notification_type character varying(80) DEFAULT 'SYSTEM_NOTICE'::character varying NOT NULL,
    broadcast_id uuid,
    redirect_url character varying(1000),
    CONSTRAINT ck_notifications_channel CHECK (((channel)::text = ANY (ARRAY[('WEB'::character varying)::text, ('EMAIL'::character varying)::text, ('PUSH'::character varying)::text, ('SMS'::character varying)::text]))),
    CONSTRAINT ck_notifications_status CHECK (((status)::text = ANY (ARRAY[('PENDING'::character varying)::text, ('SENT'::character varying)::text, ('READ'::character varying)::text, ('FAILED'::character varying)::text]))),
    CONSTRAINT ck_notifications_type CHECK (((notification_type)::text = ANY ((ARRAY['SYSTEM_NOTICE'::character varying, 'SUBSCRIPTION_REQUESTED'::character varying, 'SUBSCRIPTION_APPROVED'::character varying, 'SUBSCRIPTION_REJECTED'::character varying, 'SUBSCRIPTION_EXPIRING_SOON'::character varying, 'SUBSCRIPTION_EXPIRED'::character varying, 'SUBSCRIPTION_CANCELLED'::character varying, 'SUBSCRIPTION_PAYMENT_COMPLETED'::character varying, 'INVOICE_CREATED'::character varying, 'PAYMENT_SUCCEEDED'::character varying, 'PAYMENT_FAILED'::character varying, 'SUPPORT_TICKET_CREATED'::character varying, 'SUPPORT_TICKET_ASSIGNED'::character varying, 'SUPPORT_TICKET_IN_PROGRESS'::character varying, 'SUPPORT_TICKET_RESPONDED'::character varying, 'SUPPORT_TICKET_REOPENED'::character varying, 'SUPPORT_TICKET_CLOSED'::character varying, 'SHIFT_ASSIGNED'::character varying, 'SHIFT_CHANGED'::character varying, 'SHIFT_CANCELLED'::character varying, 'DEVICE_OFFLINE'::character varying, 'DEVICE_MAINTENANCE'::character varying, 'LANE_ACTIVATED'::character varying, 'LANE_MAINTENANCE'::character varying, 'LANE_CLOSED'::character varying, 'PARKING_LOT_MAINTENANCE'::character varying, 'PRICE_PLAN_CHANGED'::character varying, 'PRICE_RULE_CHANGED'::character varying, 'TICKET_TYPE_CHANGED'::character varying, 'ACCOUNT_REGISTERED'::character varying, 'ACCOUNT_PROVISIONED'::character varying, 'ACCOUNT_ACCESS_CHANGED'::character varying, 'ACCOUNT_STATUS_CHANGED'::character varying, 'ACCOUNT_PROFILE_SUBMITTED'::character varying, 'AVATAR_APPROVAL_SUBMITTED'::character varying, 'AVATAR_APPROVED'::character varying, 'AVATAR_REJECTED'::character varying, 'CUSTOMER_ONBOARDING_APPROVED'::character varying, 'CUSTOMER_ONBOARDING_REJECTED'::character varying, 'CUSTOMER_ONBOARDING_RESUBMITTED'::character varying, 'INTERNAL_EMPLOYEE_APPROVED'::character varying, 'INTERNAL_EMPLOYEE_REJECTED'::character varying, 'INTERNAL_EMPLOYEE_RESUBMITTED'::character varying, 'SYSTEM_ADMIN_APPROVED'::character varying, 'SYSTEM_ADMIN_REJECTED'::character varying, 'SYSTEM_ADMIN_RESUBMITTED'::character varying])::text[])))
);

--
-- Name: user_guide_audiences; Type: TABLE; Schema: notification; Owner: -
--

CREATE TABLE notification.user_guide_audiences (
    audience_id uuid DEFAULT gen_random_uuid() NOT NULL,
    guide_version_id uuid NOT NULL,
    target_type character varying(20) NOT NULL,
    role_id uuid,
    permission_id uuid,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    CONSTRAINT ck_user_guide_audiences_target CHECK (((((target_type)::text = 'ROLE'::text) AND (role_id IS NOT NULL) AND (permission_id IS NULL)) OR (((target_type)::text = 'PERMISSION'::text) AND (permission_id IS NOT NULL) AND (role_id IS NULL)))),
    CONSTRAINT ck_user_guide_audiences_target_type CHECK (((target_type)::text = ANY ((ARRAY['ROLE'::character varying, 'PERMISSION'::character varying])::text[])))
);

--
-- Name: user_guide_features; Type: TABLE; Schema: notification; Owner: -
--

CREATE TABLE notification.user_guide_features (
    feature_id uuid DEFAULT gen_random_uuid() NOT NULL,
    code character varying(80) NOT NULL,
    name character varying(150) NOT NULL,
    description text,
    enabled boolean DEFAULT true NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_user_guide_features_code_upper CHECK (((code)::text = upper((code)::text)))
);

--
-- Name: user_guide_journey_step_configs; Type: TABLE; Schema: notification; Owner: -
--

CREATE TABLE notification.user_guide_journey_step_configs (
    step_id uuid NOT NULL,
    guide_version_id uuid NOT NULL,
    step_key character varying(120) NOT NULL,
    readiness_key character varying(120) NOT NULL,
    route_template character varying(1000),
    action_label character varying(100),
    linked_guide_id uuid,
    state_content jsonb DEFAULT '{}'::jsonb NOT NULL,
    CONSTRAINT ck_user_guide_journey_readiness_key_upper CHECK (((readiness_key)::text ~ '^[A-Z0-9_-]+$'::text)),
    CONSTRAINT ck_user_guide_journey_step_key_upper CHECK (((step_key)::text ~ '^[A-Z0-9_-]+$'::text))
);

--
-- Name: user_guide_steps; Type: TABLE; Schema: notification; Owner: -
--

CREATE TABLE notification.user_guide_steps (
    step_id uuid DEFAULT gen_random_uuid() NOT NULL,
    guide_version_id uuid NOT NULL,
    display_order integer NOT NULL,
    title character varying(255) NOT NULL,
    body text NOT NULL,
    media_object_key character varying(500),
    anchor_key character varying(120),
    placement character varying(30),
    collapse_ms integer DEFAULT 0 NOT NULL,
    CONSTRAINT ck_user_guide_steps_anchor_key_upper CHECK (((anchor_key IS NULL) OR ((anchor_key)::text = upper((anchor_key)::text)))),
    CONSTRAINT ck_user_guide_steps_collapse_ms CHECK (((collapse_ms >= 0) AND (collapse_ms <= 600000))),
    CONSTRAINT ck_user_guide_steps_display_order CHECK ((display_order >= 0)),
    CONSTRAINT ck_user_guide_steps_placement CHECK (((placement IS NULL) OR ((placement)::text = ANY ((ARRAY['TOP'::character varying, 'RIGHT'::character varying, 'BOTTOM'::character varying, 'LEFT'::character varying, 'CENTER'::character varying])::text[]))))
);

--
-- Name: user_guide_user_states; Type: TABLE; Schema: notification; Owner: -
--

CREATE TABLE notification.user_guide_user_states (
    user_guide_state_id uuid DEFAULT gen_random_uuid() NOT NULL,
    account_id uuid NOT NULL,
    guide_id uuid NOT NULL,
    completed_version integer,
    completed_at timestamp with time zone,
    dismissed_version integer,
    dismissed_at timestamp with time zone,
    last_opened_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    started_at timestamp with time zone,
    current_step_id uuid,
    CONSTRAINT ck_user_guide_user_states_completed_pair CHECK ((((completed_version IS NULL) AND (completed_at IS NULL)) OR ((completed_version IS NOT NULL) AND (completed_at IS NOT NULL)))),
    CONSTRAINT ck_user_guide_user_states_completed_version CHECK (((completed_version IS NULL) OR (completed_version >= 1))),
    CONSTRAINT ck_user_guide_user_states_dismissed_pair CHECK ((((dismissed_version IS NULL) AND (dismissed_at IS NULL)) OR ((dismissed_version IS NOT NULL) AND (dismissed_at IS NOT NULL)))),
    CONSTRAINT ck_user_guide_user_states_dismissed_version CHECK (((dismissed_version IS NULL) OR (dismissed_version >= 1)))
);

--
-- Name: user_guide_versions; Type: TABLE; Schema: notification; Owner: -
--

CREATE TABLE notification.user_guide_versions (
    guide_version_id uuid DEFAULT gen_random_uuid() NOT NULL,
    guide_id uuid NOT NULL,
    version_number integer NOT NULL,
    title character varying(255) NOT NULL,
    summary text,
    deep_link character varying(1000),
    audience_mode character varying(30) NOT NULL,
    published_at timestamp with time zone,
    published_by uuid,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_user_guide_versions_audience_mode CHECK (((audience_mode)::text = ANY ((ARRAY['PUBLIC'::character varying, 'ALL_AUTHENTICATED'::character varying, 'ROLE'::character varying, 'PERMISSION_ANY'::character varying, 'PERMISSION_ALL'::character varying])::text[]))),
    CONSTRAINT ck_user_guide_versions_number CHECK ((version_number >= 1))
);

--
-- Name: user_guides; Type: TABLE; Schema: notification; Owner: -
--

CREATE TABLE notification.user_guides (
    guide_id uuid DEFAULT gen_random_uuid() NOT NULL,
    feature_id uuid NOT NULL,
    code character varying(120) NOT NULL,
    status character varying(30) NOT NULL,
    display_type character varying(40) NOT NULL,
    replay_policy character varying(40) NOT NULL,
    context_key character varying(120) NOT NULL,
    priority integer DEFAULT 100 NOT NULL,
    display_order integer DEFAULT 100 NOT NULL,
    start_at timestamp with time zone NOT NULL,
    end_at timestamp with time zone,
    current_version integer DEFAULT 0 NOT NULL,
    lock_version bigint DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_user_guides_code_upper CHECK (((code)::text = upper((code)::text))),
    CONSTRAINT ck_user_guides_context_key_upper CHECK (((context_key)::text = upper((context_key)::text))),
    CONSTRAINT ck_user_guides_current_version CHECK ((current_version >= 0)),
    CONSTRAINT ck_user_guides_display_order CHECK ((display_order >= 0)),
    CONSTRAINT ck_user_guides_display_type CHECK (((display_type)::text = ANY ((ARRAY['MODAL'::character varying, 'BOTTOM_SHEET'::character varying, 'COACH_MARK'::character varying, 'TOOLTIP'::character varying, 'POPOVER'::character varying, 'BANNER'::character varying, 'INLINE_CARD'::character varying, 'CALLOUT'::character varying, 'JOURNEY'::character varying])::text[]))),
    CONSTRAINT ck_user_guides_priority CHECK ((priority >= 0)),
    CONSTRAINT ck_user_guides_replay_policy CHECK (((replay_policy)::text = ANY ((ARRAY['ONCE_PER_VERSION'::character varying, 'UNTIL_DISMISSED'::character varying, 'EVERY_SESSION'::character varying, 'MANUAL_ONLY'::character varying])::text[]))),
    CONSTRAINT ck_user_guides_schedule CHECK (((end_at IS NULL) OR (end_at >= start_at))),
    CONSTRAINT ck_user_guides_status CHECK (((status)::text = ANY ((ARRAY['DRAFT'::character varying, 'PUBLISHED'::character varying, 'INACTIVE'::character varying, 'ARCHIVED'::character varying])::text[])))
);

