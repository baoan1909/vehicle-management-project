-- Consolidated migration 05/28: administrative_reference_schema
-- Reproduces the final schema/reference data of the 169 migrations through 20261128120000.
-- Fresh local installation only; never apply over the old Flyway history.

--
-- Name: administrative_dataset_metadata; Type: TABLE; Schema: reference; Owner: -
--

CREATE TABLE reference.administrative_dataset_metadata (
    dataset_key character varying(30) NOT NULL,
    dataset_version character varying(30) NOT NULL,
    source_repository character varying(500) NOT NULL,
    source_tag character varying(50) NOT NULL,
    source_file character varying(500) NOT NULL,
    source_sha256 character(64) NOT NULL,
    source_generated_at timestamp with time zone,
    imported_at timestamp with time zone DEFAULT now() NOT NULL,
    administrative_unit_count integer NOT NULL,
    province_count integer NOT NULL,
    ward_count integer NOT NULL,
    license_name character varying(50) NOT NULL,
    license_attribution text NOT NULL,
    CONSTRAINT ck_administrative_dataset_counts CHECK (((administrative_unit_count > 0) AND (province_count > 0) AND (ward_count > 0))),
    CONSTRAINT ck_administrative_dataset_key CHECK (((dataset_key)::text = 'CURRENT'::text)),
    CONSTRAINT ck_administrative_dataset_sha256 CHECK ((source_sha256 ~ '^[0-9a-f]{64}$'::text)),
    CONSTRAINT ck_administrative_dataset_version_not_blank CHECK ((btrim((dataset_version)::text) <> ''::text))
);

--
-- Name: administrative_units; Type: TABLE; Schema: reference; Owner: -
--

CREATE TABLE reference.administrative_units (
    administrative_unit_id smallint NOT NULL,
    full_name character varying(255) NOT NULL,
    full_name_en character varying(255),
    short_name character varying(100) NOT NULL,
    short_name_en character varying(100),
    code_name character varying(100) NOT NULL,
    code_name_en character varying(100),
    CONSTRAINT ck_administrative_units_name_not_blank CHECK ((btrim((full_name)::text) <> ''::text)),
    CONSTRAINT ck_administrative_units_short_name_not_blank CHECK ((btrim((short_name)::text) <> ''::text))
);

--
-- Name: gis_dataset_metadata; Type: TABLE; Schema: reference; Owner: -
--

CREATE TABLE reference.gis_dataset_metadata (
    dataset_key character varying(80) NOT NULL,
    dataset_version character varying(30) NOT NULL,
    source_url text NOT NULL,
    license character varying(30) NOT NULL,
    expected_ward_count integer NOT NULL,
    imported_ward_count integer NOT NULL,
    imported_at timestamp with time zone DEFAULT now() NOT NULL
);

--
-- Name: gis_wards; Type: TABLE; Schema: reference; Owner: -
--

CREATE TABLE reference.gis_wards (
    ward_code character varying(20) NOT NULL,
    gis_server_id character varying(50),
    area_km2 numeric(12,5),
    bbox public.geometry(Polygon,4326),
    geom public.geometry(MultiPolygon,4326) NOT NULL
);

--
-- Name: legacy_dataset_metadata; Type: TABLE; Schema: reference; Owner: -
--

CREATE TABLE reference.legacy_dataset_metadata (
    dataset_key character varying(30) NOT NULL,
    dataset_version character varying(30) NOT NULL,
    source_repository character varying(500) NOT NULL,
    source_tag character varying(50) NOT NULL,
    source_file character varying(500) NOT NULL,
    source_sha256 character(64) NOT NULL,
    source_generated_at timestamp with time zone,
    imported_at timestamp with time zone DEFAULT now() NOT NULL,
    province_count integer NOT NULL,
    district_count integer NOT NULL,
    ward_count integer NOT NULL,
    license_name character varying(50) NOT NULL,
    license_attribution text NOT NULL,
    CONSTRAINT ck_legacy_dataset_counts CHECK (((province_count > 0) AND (district_count > 0) AND (ward_count > 0))),
    CONSTRAINT ck_legacy_dataset_key CHECK (((dataset_key)::text = 'LEGACY'::text)),
    CONSTRAINT ck_legacy_dataset_sha256 CHECK ((source_sha256 ~ '^[0-9a-f]{64}$'::text)),
    CONSTRAINT ck_legacy_dataset_version_not_blank CHECK ((btrim((dataset_version)::text) <> ''::text))
);

--
-- Name: legacy_districts; Type: TABLE; Schema: reference; Owner: -
--

CREATE TABLE reference.legacy_districts (
    code character varying(3) NOT NULL,
    province_code character varying(2) NOT NULL,
    name character varying(255) NOT NULL,
    name_en character varying(255),
    full_name character varying(255) NOT NULL,
    full_name_en character varying(255),
    code_name character varying(255) NOT NULL,
    administrative_unit_id smallint NOT NULL,
    administrative_unit_name character varying(255) NOT NULL,
    CONSTRAINT ck_legacy_districts_code_format CHECK (((code)::text ~ '^[0-9]{3}$'::text)),
    CONSTRAINT ck_legacy_districts_full_name_not_blank CHECK ((btrim((full_name)::text) <> ''::text)),
    CONSTRAINT ck_legacy_districts_name_not_blank CHECK ((btrim((name)::text) <> ''::text))
);

--
-- Name: legacy_provinces; Type: TABLE; Schema: reference; Owner: -
--

CREATE TABLE reference.legacy_provinces (
    code character varying(2) NOT NULL,
    name character varying(255) NOT NULL,
    name_en character varying(255),
    full_name character varying(255) NOT NULL,
    full_name_en character varying(255),
    code_name character varying(255) NOT NULL,
    administrative_unit_id smallint NOT NULL,
    administrative_unit_name character varying(255) NOT NULL,
    CONSTRAINT ck_legacy_provinces_code_format CHECK (((code)::text ~ '^[0-9]{2}$'::text)),
    CONSTRAINT ck_legacy_provinces_full_name_not_blank CHECK ((btrim((full_name)::text) <> ''::text)),
    CONSTRAINT ck_legacy_provinces_name_not_blank CHECK ((btrim((name)::text) <> ''::text))
);

--
-- Name: legacy_ward_mappings; Type: TABLE; Schema: reference; Owner: -
--

CREATE TABLE reference.legacy_ward_mappings (
    legacy_ward_code character varying(5) NOT NULL,
    current_ward_code character varying(5) NOT NULL,
    mapping_method character varying(30) NOT NULL,
    confidence numeric(5,4) NOT NULL,
    verified boolean DEFAULT false NOT NULL,
    verified_by uuid,
    verified_at timestamp with time zone,
    note text,
    CONSTRAINT ck_legacy_ward_mappings_confidence CHECK (((confidence >= (0)::numeric) AND (confidence <= (1)::numeric))),
    CONSTRAINT ck_legacy_ward_mappings_method CHECK (((mapping_method)::text = ANY ((ARRAY['OFFICIAL'::character varying, 'MANUAL'::character varying, 'NAME_EXACT'::character varying, 'NAME_NORMALIZED'::character varying, 'SPATIAL'::character varying, 'COMPOSITE'::character varying])::text[]))),
    CONSTRAINT ck_legacy_ward_mappings_verification CHECK ((((verified = false) AND (verified_by IS NULL) AND (verified_at IS NULL)) OR ((verified = true) AND (verified_by IS NOT NULL) AND (verified_at IS NOT NULL))))
);

--
-- Name: legacy_wards; Type: TABLE; Schema: reference; Owner: -
--

CREATE TABLE reference.legacy_wards (
    code character varying(5) NOT NULL,
    district_code character varying(3) NOT NULL,
    name character varying(255) NOT NULL,
    name_en character varying(255),
    full_name character varying(255) NOT NULL,
    full_name_en character varying(255),
    code_name character varying(255) NOT NULL,
    administrative_unit_id smallint NOT NULL,
    administrative_unit_name character varying(255) NOT NULL,
    CONSTRAINT ck_legacy_wards_code_format CHECK (((code)::text ~ '^[0-9]{5}$'::text)),
    CONSTRAINT ck_legacy_wards_full_name_not_blank CHECK ((btrim((full_name)::text) <> ''::text)),
    CONSTRAINT ck_legacy_wards_name_not_blank CHECK ((btrim((name)::text) <> ''::text))
);

--
-- Name: provinces; Type: TABLE; Schema: reference; Owner: -
--

CREATE TABLE reference.provinces (
    code character varying(2) NOT NULL,
    name character varying(255) NOT NULL,
    name_en character varying(255),
    full_name character varying(255) NOT NULL,
    full_name_en character varying(255),
    code_name character varying(255) NOT NULL,
    postal_code_prefix character varying(255),
    administrative_unit_id smallint NOT NULL,
    CONSTRAINT ck_provinces_code_format CHECK (((code)::text ~ '^[0-9]{2}$'::text)),
    CONSTRAINT ck_provinces_full_name_not_blank CHECK ((btrim((full_name)::text) <> ''::text)),
    CONSTRAINT ck_provinces_name_not_blank CHECK ((btrim((name)::text) <> ''::text))
);

--
-- Name: wards; Type: TABLE; Schema: reference; Owner: -
--

CREATE TABLE reference.wards (
    code character varying(5) NOT NULL,
    province_code character varying(2) NOT NULL,
    name character varying(255) NOT NULL,
    name_en character varying(255),
    full_name character varying(255) NOT NULL,
    full_name_en character varying(255),
    code_name character varying(255) NOT NULL,
    postal_code character varying(20),
    administrative_unit_id smallint NOT NULL,
    CONSTRAINT ck_wards_code_format CHECK (((code)::text ~ '^[0-9]{5}$'::text)),
    CONSTRAINT ck_wards_full_name_not_blank CHECK ((btrim((full_name)::text) <> ''::text)),
    CONSTRAINT ck_wards_name_not_blank CHECK ((btrim((name)::text) <> ''::text))
);

