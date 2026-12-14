-- Consolidated migration 07/28: parking_operations_and_reservations
-- Reproduces the final schema/reference data of the 169 migrations through 20261128120000.
-- Fresh local installation only; never apply over the old Flyway history.

--
-- Name: check_in_space_holds; Type: TABLE; Schema: parking; Owner: -
--

CREATE TABLE parking.check_in_space_holds (
    hold_id uuid DEFAULT gen_random_uuid() NOT NULL,
    request_id uuid NOT NULL,
    parking_space_id uuid NOT NULL,
    parking_lot_id uuid NOT NULL,
    zone_id uuid NOT NULL,
    lane_id uuid NOT NULL,
    card_id uuid,
    subscription_id uuid,
    customer_reservation_id uuid,
    vehicle_type_id uuid NOT NULL,
    license_plate_normalized character varying(20) NOT NULL,
    credential_hash character varying(64) NOT NULL,
    customer_type character varying(20) NOT NULL,
    operator_account_id uuid NOT NULL,
    status character varying(20) NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    consumed_session_id uuid,
    cancel_reason character varying(100),
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_check_in_space_holds_consumed_session CHECK ((((status)::text <> 'CONSUMED'::text) OR (consumed_session_id IS NOT NULL))),
    CONSTRAINT ck_check_in_space_holds_customer_type CHECK (((customer_type)::text = ANY ((ARRAY['VISITOR'::character varying, 'SUBSCRIPTION'::character varying])::text[]))),
    CONSTRAINT ck_check_in_space_holds_status CHECK (((status)::text = ANY ((ARRAY['HELD'::character varying, 'CONSUMED'::character varying, 'EXPIRED'::character varying, 'CANCELLED'::character varying])::text[])))
);

--
-- Name: customer_reservations; Type: TABLE; Schema: parking; Owner: -
--

CREATE TABLE parking.customer_reservations (
    reservation_id uuid DEFAULT gen_random_uuid() NOT NULL,
    customer_id uuid,
    parking_lot_id uuid NOT NULL,
    zone_id uuid NOT NULL,
    parking_space_id uuid,
    vehicle_type_id uuid NOT NULL,
    license_plate character varying(20) NOT NULL,
    qr_token character varying(43) NOT NULL,
    invoice_id uuid NOT NULL,
    parking_session_id uuid,
    status character varying(24) NOT NULL,
    payment_hold_expires_at timestamp with time zone NOT NULL,
    paid_at timestamp with time zone,
    check_in_deadline timestamp with time zone,
    checked_in_at timestamp with time zone,
    closed_at timestamp with time zone,
    prepaid_amount numeric(12,2) NOT NULL,
    day_price numeric(12,2) NOT NULL,
    night_price numeric(12,2) NOT NULL,
    day_start time without time zone NOT NULL,
    day_end time without time zone NOT NULL,
    policy_version character varying(20) DEFAULT '1'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone,
    CONSTRAINT ck_customer_reservations_prepaid CHECK ((prepaid_amount > (0)::numeric)),
    CONSTRAINT ck_customer_reservations_status CHECK (((status)::text = ANY ((ARRAY['PENDING_PAYMENT'::character varying, 'HELD'::character varying, 'CHECKED_IN'::character varying, 'CANCELLED'::character varying, 'EXPIRED'::character varying, 'PAYMENT_REVIEW'::character varying])::text[])))
);

--
-- Name: parking_events; Type: TABLE; Schema: parking; Owner: -
--

CREATE TABLE parking.parking_events (
    parking_event_id uuid DEFAULT gen_random_uuid() NOT NULL,
    parking_session_id uuid NOT NULL,
    lane_id uuid NOT NULL,
    event_type character varying(20) NOT NULL,
    event_time timestamp with time zone NOT NULL,
    license_plate_detected character varying(20),
    actor_account_id uuid,
    note text,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    license_plate_image_path character varying(255),
    person_image_path character varying(255),
    license_plate_detected_normalized character varying(20) GENERATED ALWAYS AS (NULLIF(regexp_replace(upper((license_plate_detected)::text), '[ .-]'::text, ''::text, 'g'::text), ''::text)) STORED,
    vehicle_image_path character varying(255),
    -- Retained from vehicle_312: the local schema also records vehicle evidence matching.
    vehicle_match_status character varying(20),
    CONSTRAINT chk_parking_events_vehicle_match_status CHECK (
        vehicle_match_status IS NULL OR vehicle_match_status IN ('MATCHED', 'MISMATCHED', 'UNCERTAIN', 'OVERRIDDEN')
    ),
    CONSTRAINT ck_parking_event_plate_normalized_ascii CHECK (((license_plate_detected_normalized IS NULL) OR ((license_plate_detected_normalized)::text ~ '^[A-Z0-9]+$'::text))),
    CONSTRAINT ck_parking_events_type CHECK (((event_type)::text = ANY (ARRAY[('CHECK_IN'::character varying)::text, ('CHECK_OUT_PENDING'::character varying)::text, ('CHECK_OUT'::character varying)::text, ('MANUAL_REVIEW'::character varying)::text, ('BARRIER_OPEN'::character varying)::text])))
);

--
-- Name: parking_session_prepayments; Type: TABLE; Schema: parking; Owner: -
--

CREATE TABLE parking.parking_session_prepayments (
    prepayment_id uuid NOT NULL,
    parking_session_id uuid NOT NULL,
    invoice_id uuid NOT NULL,
    estimated_check_out_at timestamp with time zone NOT NULL,
    projected_gross_amount numeric(12,2) NOT NULL,
    paid_before_amount numeric(12,2) NOT NULL,
    amount numeric(12,2) NOT NULL,
    status character varying(24) NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    paid_at timestamp with time zone,
    policy_version character varying(20) DEFAULT '1'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone,
    CONSTRAINT ck_parking_session_prepayments_amounts CHECK (((projected_gross_amount >= (0)::numeric) AND (paid_before_amount >= (0)::numeric) AND (amount > (0)::numeric))),
    CONSTRAINT ck_parking_session_prepayments_paid_at CHECK (((((status)::text = 'PAID'::text) AND (paid_at IS NOT NULL)) OR (((status)::text <> 'PAID'::text) AND (paid_at IS NULL)))),
    CONSTRAINT ck_parking_session_prepayments_status CHECK (((status)::text = ANY ((ARRAY['PENDING_PAYMENT'::character varying, 'PAID'::character varying, 'EXPIRED'::character varying])::text[])))
);

--
-- Name: parking_sessions; Type: TABLE; Schema: parking; Owner: -
--

CREATE TABLE parking.parking_sessions (
    parking_session_id uuid DEFAULT gen_random_uuid() NOT NULL,
    card_id uuid,
    customer_id uuid,
    customer_vehicle_id uuid,
    vehicle_type_id uuid NOT NULL,
    license_plate_in character varying(20),
    license_plate_out character varying(20),
    check_in_time timestamp with time zone NOT NULL,
    check_out_time timestamp with time zone,
    status character varying(20) DEFAULT 'OPEN'::character varying NOT NULL,
    total_price numeric(12,2),
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    zone_id uuid,
    parking_lot_id uuid,
    license_plate_in_normalized character varying(20) GENERATED ALWAYS AS (NULLIF(regexp_replace(upper((license_plate_in)::text), '[ .-]'::text, ''::text, 'g'::text), ''::text)) STORED,
    license_plate_out_normalized character varying(20) GENERATED ALWAYS AS (NULLIF(regexp_replace(upper((license_plate_out)::text), '[ .-]'::text, ''::text, 'g'::text), ''::text)) STORED,
    parking_space_id uuid,
    subscription_id uuid,
    CONSTRAINT ck_parking_session_plate_in_normalized_ascii CHECK (((license_plate_in_normalized IS NULL) OR ((license_plate_in_normalized)::text ~ '^[A-Z0-9]+$'::text))),
    CONSTRAINT ck_parking_session_plate_out_normalized_ascii CHECK (((license_plate_out_normalized IS NULL) OR ((license_plate_out_normalized)::text ~ '^[A-Z0-9]+$'::text))),
    CONSTRAINT ck_parking_sessions_status CHECK (((status)::text = ANY (ARRAY[('OPEN'::character varying)::text, ('CLOSED'::character varying)::text, ('LOST_CARD'::character varying)::text, ('CANCELLED'::character varying)::text])))
);

