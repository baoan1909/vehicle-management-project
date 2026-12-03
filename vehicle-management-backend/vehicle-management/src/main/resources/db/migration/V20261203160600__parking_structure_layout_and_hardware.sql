-- Consolidated migration 06/28: parking_structure_layout_and_hardware
-- Reproduces the final schema/reference data of the 169 migrations through 20261128120000.
-- Fresh local installation only; never apply over the old Flyway history.

--
-- Name: devices; Type: TABLE; Schema: hardware; Owner: -
--

CREATE TABLE hardware.devices (
    device_id uuid DEFAULT gen_random_uuid() NOT NULL,
    parking_lot_id uuid NOT NULL,
    lane_id uuid,
    device_code character varying(50) NOT NULL,
    device_type character varying(30) NOT NULL,
    name character varying(150) NOT NULL,
    ip_address character varying(50),
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    config jsonb,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_devices_status CHECK (((status)::text = ANY (ARRAY[('ACTIVE'::character varying)::text, ('OFFLINE'::character varying)::text, ('MAINTENANCE'::character varying)::text, ('RETIRED'::character varying)::text]))),
    CONSTRAINT ck_devices_type CHECK (((device_type)::text = ANY (ARRAY[('CAMERA'::character varying)::text, ('KIOSK'::character varying)::text, ('CARD_READER'::character varying)::text, ('BARRIER'::character varying)::text])))
);

--
-- Name: parking_lots; Type: TABLE; Schema: parking; Owner: -
--

CREATE TABLE parking.parking_lots (
    parking_lot_id uuid DEFAULT gen_random_uuid() NOT NULL,
    code character varying(50) NOT NULL,
    name character varying(150) NOT NULL,
    total_capacity integer DEFAULT 0 NOT NULL,
    status character varying(20) DEFAULT 'SETUP'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    organization_id uuid NOT NULL,
    latitude numeric(9,6),
    longitude numeric(9,6),
    activation_requested_at timestamp with time zone,
    activation_requested_by uuid,
    location public.geography(Point,4326),
    address_input_scheme character varying(20),
    address_display character varying(500),
    current_ward_code character varying(20),
    legacy_ward_code character varying(20),
    geocoding_status character varying(30) DEFAULT 'NOT_REQUESTED'::character varying NOT NULL,
    geocoded_at timestamp with time zone,
    management_state character varying(30) DEFAULT 'PARTNER_SUPERVISED'::character varying NOT NULL,
    management_revision bigint DEFAULT 0 NOT NULL,
    catalog_explicit_services boolean DEFAULT true NOT NULL,
    CONSTRAINT ck_parking_lot_management_state CHECK (((management_state)::text = ANY ((ARRAY['MANAGED'::character varying, 'HANDOVER'::character varying, 'PARTNER_SUPERVISED'::character varying, 'OPERATION_SUSPENDED'::character varying])::text[]))),
    CONSTRAINT ck_parking_lots_active_address_ready CHECK ((((status)::text <> 'ACTIVE'::text) OR ((NULLIF(btrim((address_display)::text), ''::text) IS NOT NULL) AND (latitude IS NOT NULL) AND (longitude IS NOT NULL) AND (location IS NOT NULL) AND (current_ward_code IS NOT NULL) AND ((geocoding_status)::text = ANY ((ARRAY['RESOLVED'::character varying, 'MANUAL_CONFIRMED'::character varying])::text[]))))),
    CONSTRAINT ck_parking_lots_address_codes CHECK ((((address_input_scheme IS NULL) AND (current_ward_code IS NULL) AND (legacy_ward_code IS NULL)) OR (((address_input_scheme)::text = 'CURRENT'::text) AND (legacy_ward_code IS NULL)) OR (((address_input_scheme)::text = 'LEGACY'::text) AND (legacy_ward_code IS NOT NULL)))),
    CONSTRAINT ck_parking_lots_address_input_scheme CHECK (((address_input_scheme IS NULL) OR ((address_input_scheme)::text = ANY ((ARRAY['CURRENT'::character varying, 'LEGACY'::character varying])::text[])))),
    CONSTRAINT ck_parking_lots_coordinates_pair CHECK (((latitude IS NULL) = (longitude IS NULL))),
    CONSTRAINT ck_parking_lots_geocoding_status CHECK (((geocoding_status)::text = ANY ((ARRAY['NOT_REQUESTED'::character varying, 'RESOLVED'::character varying, 'MANUAL_CONFIRMED'::character varying, 'FAILED'::character varying, 'NEEDS_REVIEW'::character varying])::text[]))),
    CONSTRAINT ck_parking_lots_latitude_range CHECK (((latitude IS NULL) OR ((latitude >= ('-90'::integer)::numeric) AND (latitude <= (90)::numeric)))),
    CONSTRAINT ck_parking_lots_location_presence CHECK (((location IS NULL) = (latitude IS NULL))),
    CONSTRAINT ck_parking_lots_location_srid CHECK (((location IS NULL) OR (public.st_srid(location) = 4326))),
    CONSTRAINT ck_parking_lots_longitude_range CHECK (((longitude IS NULL) OR ((longitude >= ('-180'::integer)::numeric) AND (longitude <= (180)::numeric)))),
    CONSTRAINT ck_parking_lots_status CHECK (((status)::text = ANY ((ARRAY['SETUP'::character varying, 'ACTIVE'::character varying, 'MAINTENANCE'::character varying, 'CLOSED'::character varying])::text[]))),
    CONSTRAINT ck_parking_lots_total_capacity_non_negative CHECK ((total_capacity >= 0))
);

--
-- Name: gates; Type: TABLE; Schema: parking; Owner: -
--

CREATE TABLE parking.gates (
    gate_id uuid DEFAULT gen_random_uuid() NOT NULL,
    code character varying(50) NOT NULL,
    name character varying(150) NOT NULL,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    zone_id uuid NOT NULL,
    CONSTRAINT ck_gates_status CHECK (((status)::text = ANY (ARRAY[('ACTIVE'::character varying)::text, ('MAINTENANCE'::character varying)::text, ('CLOSED'::character varying)::text])))
);

--
-- Name: lanes; Type: TABLE; Schema: parking; Owner: -
--

CREATE TABLE parking.lanes (
    lane_id uuid DEFAULT gen_random_uuid() NOT NULL,
    code character varying(50) NOT NULL,
    name character varying(150) NOT NULL,
    direction character varying(10) NOT NULL,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    gate_id uuid NOT NULL,
    CONSTRAINT ck_lanes_direction CHECK (((direction)::text = ANY (ARRAY[('IN'::character varying)::text, ('OUT'::character varying)::text]))),
    CONSTRAINT ck_lanes_status CHECK (((status)::text = ANY (ARRAY[('ACTIVE'::character varying)::text, ('MAINTENANCE'::character varying)::text, ('CLOSED'::character varying)::text])))
);

--
-- Name: parking_layout_elements; Type: TABLE; Schema: parking; Owner: -
--

CREATE TABLE parking.parking_layout_elements (
    layout_element_id uuid DEFAULT gen_random_uuid() NOT NULL,
    layout_version_id uuid NOT NULL,
    element_type character varying(50) NOT NULL,
    geometry jsonb NOT NULL,
    style jsonb,
    label text,
    display_order integer DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid
);

--
-- Name: parking_layout_versions; Type: TABLE; Schema: parking; Owner: -
--

CREATE TABLE parking.parking_layout_versions (
    layout_version_id uuid DEFAULT gen_random_uuid() NOT NULL,
    zone_id uuid NOT NULL,
    version bigint NOT NULL,
    status character varying(20) DEFAULT 'DRAFT'::character varying NOT NULL,
    published_at timestamp with time zone,
    published_by uuid,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    revision bigint DEFAULT 0 NOT NULL,
    last_saved_at timestamp with time zone,
    CONSTRAINT ck_parking_layout_versions_status CHECK (((status)::text = ANY ((ARRAY['DRAFT'::character varying, 'PUBLISHED'::character varying, 'ARCHIVED'::character varying])::text[])))
);

--
-- Name: parking_levels; Type: TABLE; Schema: parking; Owner: -
--

CREATE TABLE parking.parking_levels (
    parking_level_id uuid DEFAULT gen_random_uuid() NOT NULL,
    parking_lot_id uuid NOT NULL,
    code character varying(50) NOT NULL,
    name character varying(150) NOT NULL,
    display_order integer DEFAULT 0 NOT NULL,
    elevation numeric(8,2),
    floor_height numeric(8,2),
    canvas_width numeric(10,2) DEFAULT 10000 NOT NULL,
    canvas_height numeric(10,2) DEFAULT 10000 NOT NULL,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_parking_levels_canvas_positive CHECK (((canvas_width > (0)::numeric) AND (canvas_height > (0)::numeric))),
    CONSTRAINT ck_parking_levels_floor_height_positive CHECK (((floor_height IS NULL) OR (floor_height > (0)::numeric))),
    CONSTRAINT ck_parking_levels_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'MAINTENANCE'::character varying, 'CLOSED'::character varying])::text[])))
);

--
-- Name: parking_lot_reviews; Type: TABLE; Schema: parking; Owner: -
--

CREATE TABLE parking.parking_lot_reviews (
    review_id uuid DEFAULT gen_random_uuid() NOT NULL,
    organization_id uuid NOT NULL,
    parking_lot_id uuid NOT NULL,
    customer_id uuid NOT NULL,
    rating smallint NOT NULL,
    comment character varying(2000),
    source_parking_session_id uuid,
    source_payment_id uuid,
    version bigint DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_parking_lot_reviews_rating CHECK (((rating >= 1) AND (rating <= 5))),
    CONSTRAINT ck_parking_lot_reviews_single_source CHECK ((num_nonnulls(source_parking_session_id, source_payment_id) = 1))
);

--
-- Name: parking_space_allocations; Type: TABLE; Schema: parking; Owner: -
--

CREATE TABLE parking.parking_space_allocations (
    allocation_id uuid DEFAULT gen_random_uuid() NOT NULL,
    parking_space_id uuid NOT NULL,
    subscription_id uuid NOT NULL,
    effective_from date NOT NULL,
    effective_to date NOT NULL,
    hold_expires_at timestamp with time zone,
    allocation_status character varying(20) DEFAULT 'HELD'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_parking_space_allocations_dates CHECK ((effective_to >= effective_from)),
    CONSTRAINT ck_parking_space_allocations_hold_expiry CHECK ((((allocation_status)::text <> 'HELD'::text) OR (hold_expires_at IS NOT NULL))),
    CONSTRAINT ck_parking_space_allocations_status CHECK (((allocation_status)::text = ANY ((ARRAY['HELD'::character varying, 'ACTIVE'::character varying, 'RELEASED'::character varying, 'CANCELLED'::character varying])::text[])))
);

--
-- Name: parking_space_layout_items; Type: TABLE; Schema: parking; Owner: -
--

CREATE TABLE parking.parking_space_layout_items (
    layout_item_id uuid DEFAULT gen_random_uuid() NOT NULL,
    layout_version_id uuid NOT NULL,
    parking_space_id uuid,
    x numeric(10,2) NOT NULL,
    y numeric(10,2) NOT NULL,
    width numeric(10,2) NOT NULL,
    height numeric(10,2) NOT NULL,
    rotation numeric(6,2) DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    code character varying(50) NOT NULL,
    vehicle_type_id uuid,
    CONSTRAINT ck_parking_space_layout_items_geometry_positive CHECK (((width > (0)::numeric) AND (height > (0)::numeric))),
    CONSTRAINT ck_parking_space_layout_items_position_non_negative CHECK (((x >= (0)::numeric) AND (y >= (0)::numeric))),
    CONSTRAINT ck_parking_space_layout_items_rotation_range CHECK (((rotation >= (0)::numeric) AND (rotation < (360)::numeric)))
);

--
-- Name: parking_spaces; Type: TABLE; Schema: parking; Owner: -
--

CREATE TABLE parking.parking_spaces (
    parking_space_id uuid DEFAULT gen_random_uuid() NOT NULL,
    zone_id uuid NOT NULL,
    code character varying(50) NOT NULL,
    status character varying(20) DEFAULT 'AVAILABLE'::character varying NOT NULL,
    vehicle_type_id uuid,
    lifecycle_status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    status_source character varying(20) DEFAULT 'MANUAL'::character varying NOT NULL,
    manual_occupancy_type character varying(20),
    status_reason text,
    version bigint DEFAULT 0 NOT NULL,
    x numeric(10,2),
    y numeric(10,2),
    width numeric(10,2),
    height numeric(10,2),
    rotation numeric(6,2) DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_parking_spaces_geometry_complete CHECK ((((x IS NULL) AND (y IS NULL) AND (width IS NULL) AND (height IS NULL)) OR ((x IS NOT NULL) AND (y IS NOT NULL) AND (width IS NOT NULL) AND (height IS NOT NULL)))),
    CONSTRAINT ck_parking_spaces_geometry_non_negative CHECK ((((x IS NULL) OR (x >= (0)::numeric)) AND ((y IS NULL) OR (y >= (0)::numeric)))),
    CONSTRAINT ck_parking_spaces_geometry_positive CHECK (((width IS NULL) OR (width > (0)::numeric))),
    CONSTRAINT ck_parking_spaces_geometry_positive_height CHECK (((height IS NULL) OR (height > (0)::numeric))),
    CONSTRAINT ck_parking_spaces_lifecycle_status CHECK (((lifecycle_status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'ARCHIVED'::character varying])::text[]))),
    CONSTRAINT ck_parking_spaces_manual_occupancy_type CHECK (((manual_occupancy_type IS NULL) OR ((manual_occupancy_type)::text = ANY ((ARRAY['VISITOR'::character varying, 'REGISTERED'::character varying])::text[])))),
    CONSTRAINT ck_parking_spaces_rotation_range CHECK (((rotation >= (0)::numeric) AND (rotation < (360)::numeric))),
    CONSTRAINT ck_parking_spaces_status CHECK (((status)::text = ANY ((ARRAY['AVAILABLE'::character varying, 'OCCUPIED'::character varying, 'RESERVED'::character varying, 'MAINTENANCE'::character varying])::text[]))),
    CONSTRAINT ck_parking_spaces_status_source CHECK (((status_source)::text = ANY ((ARRAY['MANUAL'::character varying, 'AUTOMATIC'::character varying])::text[])))
);

--
-- Name: subscription_capacity_allocations; Type: TABLE; Schema: parking; Owner: -
--

CREATE TABLE parking.subscription_capacity_allocations (
    allocation_id uuid DEFAULT gen_random_uuid() NOT NULL,
    subscription_id uuid NOT NULL,
    zone_id uuid NOT NULL,
    vehicle_type_id uuid NOT NULL,
    effective_from date NOT NULL,
    effective_to date NOT NULL,
    allocation_status character varying(20) DEFAULT 'HELD'::character varying NOT NULL,
    hold_expires_at timestamp with time zone,
    version bigint DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    CONSTRAINT ck_subscription_capacity_allocations_dates CHECK ((effective_to >= effective_from)),
    CONSTRAINT ck_subscription_capacity_allocations_hold_expiry CHECK ((((allocation_status)::text <> 'HELD'::text) OR (hold_expires_at IS NOT NULL))),
    CONSTRAINT ck_subscription_capacity_allocations_status CHECK (((allocation_status)::text = ANY ((ARRAY['HELD'::character varying, 'ACTIVE'::character varying, 'RELEASED'::character varying, 'CANCELLED'::character varying])::text[])))
);

--
-- Name: zone_vehicle_types; Type: TABLE; Schema: parking; Owner: -
--

CREATE TABLE parking.zone_vehicle_types (
    zone_id uuid NOT NULL,
    vehicle_type_id uuid NOT NULL
);

--
-- Name: zones; Type: TABLE; Schema: parking; Owner: -
--

CREATE TABLE parking.zones (
    zone_id uuid DEFAULT gen_random_uuid() NOT NULL,
    parking_lot_id uuid NOT NULL,
    code character varying(50) NOT NULL,
    name character varying(150) NOT NULL,
    vehicle_type_id uuid,
    capacity integer DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    parking_level_id uuid,
    tracking_mode character varying(20) DEFAULT 'CAPACITY'::character varying NOT NULL,
    layout_status character varying(20) DEFAULT 'NOT_CONFIGURED'::character varying NOT NULL,
    layout_version bigint DEFAULT 0 NOT NULL,
    unavailable_capacity integer DEFAULT 0 NOT NULL,
    CONSTRAINT ck_zones_capacity_non_negative CHECK ((capacity >= 0)),
    CONSTRAINT ck_zones_layout_status CHECK (((layout_status)::text = ANY ((ARRAY['NOT_CONFIGURED'::character varying, 'DRAFT'::character varying, 'PUBLISHED'::character varying])::text[]))),
    CONSTRAINT ck_zones_status CHECK (((status)::text = ANY (ARRAY[('ACTIVE'::character varying)::text, ('MAINTENANCE'::character varying)::text, ('CLOSED'::character varying)::text]))),
    CONSTRAINT ck_zones_tracking_mode CHECK (((tracking_mode)::text = ANY ((ARRAY['CAPACITY'::character varying, 'SPACE'::character varying])::text[]))),
    CONSTRAINT ck_zones_unavailable_capacity CHECK (((unavailable_capacity >= 0) AND (unavailable_capacity <= capacity)))
);

