-- Consolidated migration 12/28: google_ai_and_knowledge
-- Reproduces the final schema/reference data of the 169 migrations through 20261128120000.
-- Fresh local installation only; never apply over the old Flyway history.

--
-- Name: ai_message_citations; Type: TABLE; Schema: ai; Owner: -
--

CREATE TABLE ai.ai_message_citations (
    citation_id uuid DEFAULT gen_random_uuid() NOT NULL,
    message_id uuid NOT NULL,
    document_id uuid NOT NULL,
    chunk_id uuid NOT NULL,
    title character varying(240) NOT NULL,
    source_page integer,
    source_section character varying(200),
    retrieval_score numeric(8,5),
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    retrieval_audit_id uuid,
    index_version_id uuid,
    citation_order integer DEFAULT 0 NOT NULL,
    label character varying(20) NOT NULL
);

--
-- Name: ai_model_catalog; Type: TABLE; Schema: ai; Owner: -
--

CREATE TABLE ai.ai_model_catalog (
    provider character varying(30) NOT NULL,
    model_id character varying(120) NOT NULL,
    display_name character varying(200),
    model_version character varying(80),
    input_token_limit integer,
    output_token_limit integer,
    supported_actions jsonb DEFAULT '[]'::jsonb NOT NULL,
    discovered_at timestamp with time zone DEFAULT now() NOT NULL,
    last_seen_at timestamp with time zone DEFAULT now() NOT NULL,
    status character varying(20) DEFAULT 'CANDIDATE'::character varying NOT NULL,
    CONSTRAINT ck_ai_model_catalog_provider CHECK (((provider)::text = 'GEMINI'::text)),
    CONSTRAINT ck_ai_model_catalog_status CHECK (((status)::text = ANY ((ARRAY['CANDIDATE'::character varying, 'ACTIVE'::character varying, 'FALLBACK'::character varying, 'DISABLED'::character varying])::text[]))),
    CONSTRAINT ck_ai_model_catalog_supported_actions_array CHECK ((jsonb_typeof(supported_actions) = 'array'::text))
);

--
-- Name: ai_model_configurations; Type: TABLE; Schema: ai; Owner: -
--

CREATE TABLE ai.ai_model_configurations (
    configuration_id uuid DEFAULT gen_random_uuid() NOT NULL,
    provider character varying(30) NOT NULL,
    use_case character varying(40) NOT NULL,
    model_id character varying(120) NOT NULL,
    api_version character varying(30),
    temperature numeric(4,2) DEFAULT 0.30 NOT NULL,
    max_output_tokens integer DEFAULT 1024 NOT NULL,
    priority integer DEFAULT 100 NOT NULL,
    rollout_percentage integer DEFAULT 100 NOT NULL,
    status character varying(20) NOT NULL,
    requires_function_calling boolean DEFAULT false NOT NULL,
    requires_structured_output boolean DEFAULT true NOT NULL,
    free_tier_approved boolean DEFAULT false NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    updated_at timestamp with time zone,
    updated_by uuid,
    output_dimension integer,
    CONSTRAINT ck_ai_model_config_embedding_dimension CHECK ((((use_case)::text <> 'EMBEDDING'::text) OR (output_dimension IS NOT NULL))),
    CONSTRAINT ck_ai_model_config_max_tokens CHECK ((max_output_tokens > 0)),
    CONSTRAINT ck_ai_model_config_output_dimension CHECK (((output_dimension IS NULL) OR (output_dimension = 768))),
    CONSTRAINT ck_ai_model_config_provider CHECK (((provider)::text = 'GEMINI'::text)),
    CONSTRAINT ck_ai_model_config_rollout CHECK (((rollout_percentage >= 0) AND (rollout_percentage <= 100))),
    CONSTRAINT ck_ai_model_config_status CHECK (((status)::text = ANY ((ARRAY['CANDIDATE'::character varying, 'ACTIVE'::character varying, 'FALLBACK'::character varying, 'DISABLED'::character varying])::text[]))),
    CONSTRAINT ck_ai_model_config_temperature CHECK (((temperature >= (0)::numeric) AND (temperature <= (2)::numeric))),
    CONSTRAINT ck_ai_model_config_use_case CHECK (((use_case)::text = ANY ((ARRAY['SUPPORT_CHAT'::character varying, 'INTENT_CLASSIFICATION'::character varying, 'CONVERSATION_SUMMARY'::character varying, 'EMBEDDING'::character varying])::text[])))
);

--
-- Name: ai_model_warnings; Type: TABLE; Schema: ai; Owner: -
--

CREATE TABLE ai.ai_model_warnings (
    warning_id uuid DEFAULT gen_random_uuid() NOT NULL,
    provider character varying(30) NOT NULL,
    model_id character varying(120),
    configuration_id uuid,
    warning_code character varying(80) NOT NULL,
    severity character varying(20) NOT NULL,
    status character varying(20) DEFAULT 'OPEN'::character varying NOT NULL,
    detail character varying(500),
    detected_at timestamp with time zone DEFAULT now() NOT NULL,
    resolved_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone,
    CONSTRAINT ck_ai_model_warnings_provider CHECK (((provider)::text = 'GEMINI'::text)),
    CONSTRAINT ck_ai_model_warnings_severity CHECK (((severity)::text = ANY ((ARRAY['INFO'::character varying, 'WARNING'::character varying, 'CRITICAL'::character varying])::text[]))),
    CONSTRAINT ck_ai_model_warnings_status CHECK (((status)::text = ANY ((ARRAY['OPEN'::character varying, 'ACKNOWLEDGED'::character varying, 'RESOLVED'::character varying])::text[])))
);

--
-- Name: ai_retrieval_audit_results; Type: TABLE; Schema: ai; Owner: -
--

CREATE TABLE ai.ai_retrieval_audit_results (
    audit_result_id uuid DEFAULT gen_random_uuid() NOT NULL,
    retrieval_audit_id uuid NOT NULL,
    document_id uuid NOT NULL,
    chunk_id uuid NOT NULL,
    vector_rank integer,
    lexical_rank integer,
    vector_score numeric(8,5),
    lexical_score numeric(8,5),
    fused_score numeric(12,8),
    final_rank integer,
    selected_for_context boolean DEFAULT false NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL
);

--
-- Name: ai_retrieval_audits; Type: TABLE; Schema: ai; Owner: -
--

CREATE TABLE ai.ai_retrieval_audits (
    retrieval_audit_id uuid DEFAULT gen_random_uuid() NOT NULL,
    run_id uuid,
    conversation_id uuid,
    input_message_id uuid,
    requested_by uuid,
    query_redacted text NOT NULL,
    result_count integer DEFAULT 0 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    output_message_id uuid,
    tenant_id uuid,
    normalized_query_hash character varying(64),
    active_index_version_id uuid,
    retrieval_policy_version character varying(60),
    threshold_version character varying(60),
    access_scopes text,
    vector_candidate_count integer DEFAULT 0 NOT NULL,
    lexical_candidate_count integer DEFAULT 0 NOT NULL,
    fused_result_count integer DEFAULT 0 NOT NULL,
    final_result_count integer DEFAULT 0 NOT NULL,
    top_k integer DEFAULT 0 NOT NULL,
    max_chunks_per_document integer DEFAULT 0 NOT NULL,
    grounded_confidence numeric(4,3),
    diagnostic_code character varying(80),
    latency_ms bigint,
    retrieval_method character varying(40) DEFAULT 'HYBRID'::character varying NOT NULL,
    source_snapshot text,
    CONSTRAINT ck_retrieval_method CHECK (((retrieval_method)::text = ANY ((ARRAY['HYBRID'::character varying, 'COMMON_FAQ'::character varying, 'COMMON_CONFLICT'::character varying])::text[])))
);

--
-- Name: ai_runs; Type: TABLE; Schema: ai; Owner: -
--

CREATE TABLE ai.ai_runs (
    run_id uuid DEFAULT gen_random_uuid() NOT NULL,
    conversation_id uuid NOT NULL,
    input_message_id uuid NOT NULL,
    output_message_id uuid,
    provider character varying(30) NOT NULL,
    model_id character varying(120) NOT NULL,
    prompt_version character varying(40) NOT NULL,
    status character varying(20) NOT NULL,
    latency_ms bigint,
    input_tokens integer,
    output_tokens integer,
    failure_code character varying(80),
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    configuration_id uuid,
    rollout_version integer DEFAULT 1 NOT NULL,
    attempt_number integer DEFAULT 1 NOT NULL,
    provider_status integer,
    provider_error_code character varying(80),
    provider_error_message_redacted character varying(500),
    field_violations_redacted jsonb DEFAULT '[]'::jsonb NOT NULL,
    failure_retryable boolean,
    CONSTRAINT ck_ai_runs_field_violations_array CHECK ((jsonb_typeof(field_violations_redacted) = 'array'::text)),
    CONSTRAINT ck_ai_runs_provider CHECK (((provider)::text = 'GEMINI'::text)),
    CONSTRAINT ck_ai_runs_provider_status CHECK (((provider_status IS NULL) OR ((provider_status >= 100) AND (provider_status <= 599)))),
    CONSTRAINT ck_ai_runs_status CHECK (((status)::text = ANY ((ARRAY['RUNNING'::character varying, 'SUCCEEDED'::character varying, 'FAILED'::character varying])::text[])))
);

--
-- Name: ai_tool_calls; Type: TABLE; Schema: ai; Owner: -
--

CREATE TABLE ai.ai_tool_calls (
    tool_call_id uuid DEFAULT gen_random_uuid() NOT NULL,
    run_id uuid,
    tool_name character varying(80) NOT NULL,
    request_payload_redacted jsonb DEFAULT '{}'::jsonb NOT NULL,
    response_payload_redacted jsonb DEFAULT '{}'::jsonb NOT NULL,
    status character varying(20) NOT NULL,
    idempotency_key character varying(120),
    confirmed_by uuid,
    confirmed_at timestamp with time zone,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    conversation_id uuid,
    input_message_id uuid,
    requested_by uuid,
    tool_type character varying(20) DEFAULT 'READ_ONLY'::character varying NOT NULL,
    argument_payload_redacted jsonb DEFAULT '{}'::jsonb NOT NULL,
    executed_at timestamp with time zone,
    expires_at timestamp with time zone,
    failure_code character varying(80),
    updated_at timestamp with time zone,
    version integer DEFAULT 0 NOT NULL,
    CONSTRAINT ck_ai_tool_calls_argument_object CHECK ((jsonb_typeof(argument_payload_redacted) = 'object'::text)),
    CONSTRAINT ck_ai_tool_calls_request_object CHECK ((jsonb_typeof(request_payload_redacted) = 'object'::text)),
    CONSTRAINT ck_ai_tool_calls_response_object CHECK ((jsonb_typeof(response_payload_redacted) = 'object'::text)),
    CONSTRAINT ck_ai_tool_calls_status CHECK (((status)::text = ANY ((ARRAY['REQUESTED'::character varying, 'VALIDATED'::character varying, 'AWAITING_CONFIRMATION'::character varying, 'EXECUTING'::character varying, 'SUCCEEDED'::character varying, 'FAILED'::character varying, 'DENIED'::character varying, 'EXPIRED'::character varying])::text[]))),
    CONSTRAINT ck_ai_tool_calls_tool_type CHECK (((tool_type)::text = ANY ((ARRAY['READ_ONLY'::character varying, 'WRITE'::character varying])::text[])))
);

--
-- Name: assistant_jobs; Type: TABLE; Schema: ai; Owner: -
--

CREATE TABLE ai.assistant_jobs (
    job_id uuid DEFAULT gen_random_uuid() NOT NULL,
    input_message_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    status character varying(20) DEFAULT 'PENDING'::character varying NOT NULL,
    attempt_count integer DEFAULT 0 NOT NULL,
    next_attempt_at timestamp with time zone DEFAULT now() NOT NULL,
    locked_at timestamp with time zone,
    error_code character varying(80),
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone,
    locked_by character varying(80),
    lock_expires_at timestamp with time zone,
    CONSTRAINT ck_assistant_jobs_attempt_count CHECK ((attempt_count >= 0)),
    CONSTRAINT ck_assistant_jobs_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'PROCESSING'::character varying, 'RETRYING'::character varying, 'WAITING_CONFIRMATION'::character varying, 'COMPLETED'::character varying, 'FAILED'::character varying, 'EXPIRED'::character varying])::text[])))
);

--
-- Name: knowledge_chunks; Type: TABLE; Schema: ai; Owner: -
--

CREATE TABLE ai.knowledge_chunks (
    chunk_id uuid DEFAULT gen_random_uuid() NOT NULL,
    document_id uuid NOT NULL,
    tenant_id uuid,
    title character varying(240) NOT NULL,
    content text NOT NULL,
    summary text,
    source_page integer,
    source_section character varying(200),
    chunk_index integer NOT NULL,
    access_scope character varying(40) DEFAULT 'PUBLIC'::character varying NOT NULL,
    document_version integer DEFAULT 1 NOT NULL,
    status character varying(20) DEFAULT 'READY'::character varying NOT NULL,
    search_vector tsvector GENERATED ALWAYS AS (to_tsvector('simple'::regconfig, (((((COALESCE(title, ''::character varying))::text || ' '::text) || COALESCE(content, ''::text)) || ' '::text) || COALESCE(summary, ''::text)))) STORED,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone,
    token_count integer,
    content_hash character varying(64) DEFAULT ''::character varying NOT NULL,
    heading_path character varying(500),
    start_block_index integer,
    end_block_index integer,
    chunker_version character varying(64),
    search_vector_unaccent tsvector,
    CONSTRAINT ck_knowledge_chunks_access_scope CHECK (((access_scope)::text = ANY ((ARRAY['PUBLIC'::character varying, 'CUSTOMER'::character varying, 'EMPLOYEE'::character varying, 'ADMIN'::character varying, 'TENANT_PRIVATE'::character varying])::text[]))),
    CONSTRAINT ck_knowledge_chunks_status CHECK (((status)::text = ANY ((ARRAY['DRAFT'::character varying, 'READY'::character varying, 'ARCHIVED'::character varying])::text[])))
);

--
-- Name: knowledge_document_blocks; Type: TABLE; Schema: ai; Owner: -
--

CREATE TABLE ai.knowledge_document_blocks (
    block_id uuid DEFAULT gen_random_uuid() NOT NULL,
    document_id uuid NOT NULL,
    doc_version integer DEFAULT 1 NOT NULL,
    block_index integer NOT NULL,
    kind character varying(32) NOT NULL,
    heading_path character varying(500),
    source_page integer,
    source_section character varying(200),
    content text NOT NULL,
    hash character varying(64),
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT ck_knowledge_document_blocks_kind CHECK (((kind)::text = ANY ((ARRAY['HEADING'::character varying, 'PARAGRAPH'::character varying, 'TABLE'::character varying, 'LIST'::character varying, 'PAGE_MARKER'::character varying])::text[])))
);

--
-- Name: knowledge_documents; Type: TABLE; Schema: ai; Owner: -
--

CREATE TABLE ai.knowledge_documents (
    document_id uuid DEFAULT gen_random_uuid() NOT NULL,
    source_id uuid NOT NULL,
    tenant_id uuid,
    title character varying(240) NOT NULL,
    object_key character varying(500),
    mime_type character varying(120),
    checksum_sha256 character varying(64),
    document_version integer DEFAULT 1 NOT NULL,
    access_scope character varying(40) DEFAULT 'PUBLIC'::character varying NOT NULL,
    status character varying(20) DEFAULT 'PENDING'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone,
    document_key uuid NOT NULL,
    supersedes_document_id uuid,
    original_filename character varying(255),
    file_extension character varying(32),
    file_size_bytes bigint,
    failure_code character varying(80),
    effective_from timestamp with time zone,
    effective_to timestamp with time zone,
    reviewed_at timestamp with time zone,
    reviewed_by uuid,
    archived_at timestamp with time zone,
    archived_by uuid,
    CONSTRAINT ck_knowledge_documents_access_scope CHECK (((access_scope)::text = ANY ((ARRAY['PUBLIC'::character varying, 'CUSTOMER'::character varying, 'EMPLOYEE'::character varying, 'ADMIN'::character varying, 'TENANT_PRIVATE'::character varying])::text[]))),
    CONSTRAINT ck_knowledge_documents_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'PROCESSING'::character varying, 'REVIEW'::character varying, 'READY'::character varying, 'FAILED'::character varying, 'ARCHIVED'::character varying])::text[])))
);

--
-- Name: knowledge_embeddings; Type: TABLE; Schema: ai; Owner: -
--

CREATE TABLE ai.knowledge_embeddings (
    embedding_id uuid DEFAULT gen_random_uuid() NOT NULL,
    chunk_id uuid NOT NULL,
    embedding public.vector(768) NOT NULL,
    embedding_model character varying(120) NOT NULL,
    embedding_dimension integer DEFAULT 768 NOT NULL,
    document_version integer NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    index_version_id uuid NOT NULL,
    CONSTRAINT ck_knowledge_embeddings_dimension CHECK ((embedding_dimension = 768))
);

--
-- Name: knowledge_index_versions; Type: TABLE; Schema: ai; Owner: -
--

CREATE TABLE ai.knowledge_index_versions (
    index_version_id uuid DEFAULT gen_random_uuid() NOT NULL,
    version_code character varying(120) NOT NULL,
    model_configuration_id uuid NOT NULL,
    provider character varying(30) NOT NULL,
    model_id character varying(120) NOT NULL,
    dimension integer NOT NULL,
    chunker_version character varying(60) NOT NULL,
    embedding_prompt_version character varying(60) NOT NULL,
    distance_metric character varying(20) NOT NULL,
    normalization character varying(20) NOT NULL,
    status character varying(20) NOT NULL,
    expected_chunk_count integer DEFAULT 0 NOT NULL,
    embedded_chunk_count integer DEFAULT 0 NOT NULL,
    failed_chunk_count integer DEFAULT 0 NOT NULL,
    content_checksum character varying(64),
    failure_code character varying(80),
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    created_by uuid,
    ready_at timestamp with time zone,
    activated_at timestamp with time zone,
    activated_by uuid,
    retired_at timestamp with time zone,
    updated_at timestamp with time zone,
    updated_by uuid,
    build_lease_id uuid,
    build_lease_until timestamp with time zone,
    version integer DEFAULT 0 NOT NULL,
    CONSTRAINT ck_knowledge_index_versions_counts CHECK (((expected_chunk_count >= 0) AND (embedded_chunk_count >= 0) AND (failed_chunk_count >= 0))),
    CONSTRAINT ck_knowledge_index_versions_dimension CHECK ((dimension = 768)),
    CONSTRAINT ck_knowledge_index_versions_distance CHECK (((distance_metric)::text = ANY ((ARRAY['COSINE'::character varying, 'L2'::character varying, 'IP'::character varying])::text[]))),
    CONSTRAINT ck_knowledge_index_versions_normalization CHECK (((normalization)::text = ANY ((ARRAY['NONE'::character varying, 'L2'::character varying])::text[]))),
    CONSTRAINT ck_knowledge_index_versions_provider CHECK (((provider)::text = 'GEMINI'::text)),
    CONSTRAINT ck_knowledge_index_versions_status CHECK (((status)::text = ANY ((ARRAY['DRAFT'::character varying, 'BUILDING'::character varying, 'READY'::character varying, 'ACTIVE'::character varying, 'RETIRED'::character varying, 'FAILED'::character varying])::text[])))
);

--
-- Name: knowledge_ingestion_job_events; Type: TABLE; Schema: ai; Owner: -
--

CREATE TABLE ai.knowledge_ingestion_job_events (
    event_id bigint NOT NULL,
    ingestion_job_id uuid NOT NULL,
    event_type character varying(64) NOT NULL,
    stage character varying(32),
    detail character varying(500),
    created_at timestamp with time zone DEFAULT now() NOT NULL
);

--
-- Name: knowledge_ingestion_job_events_event_id_seq; Type: SEQUENCE; Schema: ai; Owner: -
--

CREATE SEQUENCE ai.knowledge_ingestion_job_events_event_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

--
-- Name: knowledge_ingestion_job_events_event_id_seq; Type: SEQUENCE OWNED BY; Schema: ai; Owner: -
--

ALTER SEQUENCE ai.knowledge_ingestion_job_events_event_id_seq OWNED BY ai.knowledge_ingestion_job_events.event_id;

--
-- Name: knowledge_ingestion_jobs; Type: TABLE; Schema: ai; Owner: -
--

CREATE TABLE ai.knowledge_ingestion_jobs (
    ingestion_job_id uuid DEFAULT gen_random_uuid() NOT NULL,
    document_id uuid NOT NULL,
    status character varying(20) DEFAULT 'PENDING'::character varying NOT NULL,
    attempt_count integer DEFAULT 0 NOT NULL,
    error_code character varying(80),
    next_attempt_at timestamp with time zone DEFAULT now() NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone,
    current_stage character varying(32),
    progress_percent integer,
    locked_by character varying(80),
    locked_at timestamp with time zone,
    lock_expires_at timestamp with time zone,
    last_heartbeat_at timestamp with time zone,
    max_attempts integer DEFAULT 3 NOT NULL,
    last_completed_stage character varying(32),
    started_at timestamp with time zone,
    completed_at timestamp with time zone,
    error_message_redacted character varying(500),
    idempotency_key character varying(120),
    requested_by uuid,
    embedding_fingerprint character varying(64),
    CONSTRAINT ck_knowledge_ingestion_jobs_progress CHECK (((progress_percent IS NULL) OR ((progress_percent >= 0) AND (progress_percent <= 100)))),
    CONSTRAINT ck_knowledge_ingestion_jobs_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'PROCESSING'::character varying, 'REVIEW'::character varying, 'READY'::character varying, 'RETRYING'::character varying, 'FAILED'::character varying])::text[])))
);

--
-- Name: knowledge_sources; Type: TABLE; Schema: ai; Owner: -
--

CREATE TABLE ai.knowledge_sources (
    source_id uuid DEFAULT gen_random_uuid() NOT NULL,
    tenant_id uuid,
    title character varying(200) NOT NULL,
    access_scope character varying(40) DEFAULT 'PUBLIC'::character varying NOT NULL,
    status character varying(20) DEFAULT 'ACTIVE'::character varying NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone,
    description character varying(255),
    updated_by_account_id uuid,
    CONSTRAINT ck_knowledge_sources_access_scope CHECK (((access_scope)::text = ANY ((ARRAY['PUBLIC'::character varying, 'CUSTOMER'::character varying, 'EMPLOYEE'::character varying, 'ADMIN'::character varying, 'TENANT_PRIVATE'::character varying])::text[]))),
    CONSTRAINT ck_knowledge_sources_status CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'INACTIVE'::character varying])::text[])))
);

--
-- Name: knowledge_staged_embeddings; Type: TABLE; Schema: ai; Owner: -
--

CREATE TABLE ai.knowledge_staged_embeddings (
    staged_embedding_id uuid DEFAULT gen_random_uuid() NOT NULL,
    chunk_id uuid NOT NULL,
    provider character varying(30) NOT NULL,
    model_configuration_id uuid NOT NULL,
    model_id character varying(120) NOT NULL,
    embedding_dimension integer NOT NULL,
    embedding_prompt_version character varying(60) NOT NULL,
    chunker_version character varying(60) NOT NULL,
    content_hash character varying(64) NOT NULL,
    embedding_fingerprint character(64) NOT NULL,
    embedding public.vector(768) NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT ck_knowledge_staged_dimension CHECK ((embedding_dimension = 768)),
    CONSTRAINT ck_knowledge_staged_provider CHECK (((provider)::text = 'GEMINI'::text))
);

--
-- Name: retired_provider_records; Type: TABLE; Schema: ai; Owner: -
--

CREATE TABLE ai.retired_provider_records (
    record_table text NOT NULL,
    record_key text NOT NULL,
    payload jsonb NOT NULL,
    retired_at timestamp with time zone DEFAULT now() NOT NULL
);

--
-- Name: knowledge_ingestion_job_events event_id; Type: DEFAULT; Schema: ai; Owner: -
--

ALTER TABLE ONLY ai.knowledge_ingestion_job_events ALTER COLUMN event_id SET DEFAULT nextval('ai.knowledge_ingestion_job_events_event_id_seq'::regclass);

