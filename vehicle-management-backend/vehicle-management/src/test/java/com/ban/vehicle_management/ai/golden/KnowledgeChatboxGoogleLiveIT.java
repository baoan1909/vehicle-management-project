package com.ban.vehicle_management.ai.golden;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

import com.ban.vehicle_management.application.ai.port.out.KnowledgeDocumentStoragePort;
import com.ban.vehicle_management.application.ai.service.*;
import com.ban.vehicle_management.domain.ai.model.AiModelConfiguration;
import com.ban.vehicle_management.infrastructure.ai.gemini.*;
import com.ban.vehicle_management.testsupport.PostgresIntegrationTestSupport;
import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** Real HTTP, SQL authorization, ingestion, indexing, FAQ and assistant orchestration.
 * Identity verification uses a test JwtDecoder; private file storage replaces MinIO only.
 * No provider/router/retrieval/business port is mocked. No automatic semantic PASS. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "app.ai.assistant-enabled=true", "app.ai.allow-unpaid-support-data=true",
        "app.ai.assistant-job-concurrency=1", "app.ai.ingestion.claim-limit=1",
        "app.ai.ingestion.enabled=true", "app.ai.embedding.enabled=true",
        "app.ai.cache.enabled=false", "app.redis.enabled=false", "app.rabbitmq.listener-enabled=false",
        "management.health.mail.enabled=false"})
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "AI_KNOWLEDGE_GOOGLE_LIVE", matches = "true")
@Import(KnowledgeChatboxGoogleLiveIT.StorageConfiguration.class)
class KnowledgeChatboxGoogleLiveIT extends PostgresIntegrationTestSupport {
    private static final int BATCH = Integer.parseInt(System.getenv().getOrDefault("AI_KNOWLEDGE_BATCH", "5"));
    private static final String PREFIX = "batch-%02d".formatted(BATCH);
    private static final Path PHASE = Path.of("docs/ai-knowledge/phase-0/authoring");
    private static final Path OUTPUT = Path.of(System.getenv().getOrDefault("AI_KNOWLEDGE_OUTPUT", "target/ai-knowledge-live"));
    private static final ObjectMapper JSON = new ObjectMapper().findAndRegisterModules();
    private static KnowledgeLiveEvidenceJournal evidenceJournal;
    private KnowledgeLiveCorpusPlan.Plan evaluationPlan;
    private static final List<Map<String, Object>> WIRE = new CopyOnWriteArrayList<>();
    private static final List<Map<String, Object>> VECTOR_REUSE = new CopyOnWriteArrayList<>();
    private static final KnowledgeLiveVectorCache VECTOR_CACHE = new KnowledgeLiveVectorCache(Path.of("target/ai-knowledge-live-vector-cache/v1"));
    private static final Map<String, String> ALIASES = new HashMap<>();
    private static final boolean STRICT_KEY_SWITCH = "true".equals(System.getenv("AI_KNOWLEDGE_REQUIRE_ALL_MODELS_503_BEFORE_KEY_SWITCH"));
    private static final boolean DAILY_QUOTA_KEY_SWITCH = "true".equals(System.getenv("AI_KNOWLEDGE_ALLOW_VERIFIED_DAILY_QUOTA_KEY_SWITCH"));
    private static final Set<String> APPROVED_GENERATION_MODELS = new java.util.concurrent.CopyOnWriteArraySet<>();
    private static final Map<String, Map<String, Integer>> GENERATION_STATUS_BY_CREDENTIAL = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<String, Set<String>> DAILY_QUOTA_MODELS_BY_CREDENTIAL = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile String lastGenerationCredential;
    private static final java.util.concurrent.atomic.AtomicLong WIRE_SEQUENCE = new java.util.concurrent.atomic.AtomicLong();
    private static final int MAX_GENERATION_FAILURES = Integer.parseInt(System.getenv().getOrDefault("AI_KNOWLEDGE_MAX_GENERATION_FAILURES", "0"));
    private static final java.util.concurrent.atomic.AtomicInteger GENERATION_FAILURES = new java.util.concurrent.atomic.AtomicInteger();
    private static final boolean FAST_CACHED_EMBEDDINGS = "true".equals(System.getenv("AI_KNOWLEDGE_FAST_CACHED_EMBEDDINGS"));
    private static final Object EMBEDDING_UPSTREAM_LOCK = new Object();
    private static long nextEmbeddingUpstreamNanos;
    private static HttpServer proxy;
    private static volatile String currentCase = "BOOTSTRAP";
    private static volatile String currentCaseAttemptId = "BOOTSTRAP";
    private final List<Map<String, Object>> transcript = new ArrayList<>();
    private final List<Map<String, Object>> ingestionTranscript = new ArrayList<>();
    private final Map<UUID, String> documentSlugs = new HashMap<>();
    private final Map<String, String> identities = new LinkedHashMap<>();
    private final Map<String, UUID> accountIds = new HashMap<>();
    private final Set<String> resumedCompleted = new HashSet<>();
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private int lastApiStatus;
    @LocalServerPort int port;
    @Value("${server.servlet.context-path:}") String contextPath;
    @Autowired JdbcTemplate jdbc;
    @Autowired KnowledgeLiveFixtureClock fixtureClock;
    @Autowired KnowledgeIngestionOrchestrator ingestion;
    @Autowired AssistantOrchestrator assistant;
    @Autowired KnowledgeIndexBuildService indexBuild;
    @Autowired GeminiCredentialPool credentials;
    @Autowired GeminiProperties geminiProperties;
    @Autowired GeminiAiProviderAdapter provider;
    @Autowired AiModelRouter router;
    @Autowired KnowledgeAccessContextResolver accessScopes;
    @Autowired com.ban.vehicle_management.infrastructure.security.assistant.AssistantActorScope actorScope;
    @Autowired com.ban.vehicle_management.application.iam.account.port.in.CurrentAccountPortIn currentAccount;
    @Autowired AiAssistantProperties assistantProperties;
    @Autowired com.ban.vehicle_management.application.ai.port.out.AiModelConfigurationPortOut modelConfigurations;
    @Autowired EmbeddingPromptFormatter embeddingPrompt;
    @Autowired com.ban.vehicle_management.application.operations.chatconversation.port.out.ChatConversationPortOut chatStorage;
    @MockitoBean JwtDecoder jwtDecoder;
    @MockitoBean TaskScheduler taskScheduler;
    @MockitoBean org.springframework.mail.javamail.JavaMailSender mailTransport;
    @MockitoBean com.ban.vehicle_management.application.notification.notification.port.out.NotificationRealtimeEventPublisherPortOut notificationTransport;

    @DynamicPropertySource
    static void googleProxy(DynamicPropertyRegistry properties) throws IOException {
        proxy = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        proxy.setExecutor(java.util.concurrent.Executors.newCachedThreadPool(task -> {
            Thread thread = new Thread(task, "batch5-google-observer"); thread.setDaemon(true); return thread;
        }));
        HttpClient upstream = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        proxy.createContext("/", exchange -> {
            long started = System.nanoTime();
            String route = exchange.getRequestURI().getPath();
            String secret = exchange.getRequestHeaders().getFirst("x-goog-api-key");
            Map<String, Object> attempt = new java.util.concurrent.ConcurrentHashMap<>();
            attempt.put("caseId", currentCase); attempt.put("sequence", WIRE_SEQUENCE.incrementAndGet());
            attempt.put("caseAttemptId", currentCaseAttemptId);
            attempt.put("credentialVariable", ALIASES.getOrDefault(secret, "UNMAPPED_CONFIGURED_CREDENTIAL"));
            attempt.put("path", route); attempt.put("startedAt", Instant.now().toString());
            try {
                if (!route.matches("/v1(?:beta)?/models(?:/[A-Za-z0-9._:-]+)?")) throw new IOException("Unsupported Google API path");
                var request = HttpRequest.newBuilder(URI.create("https://generativelanguage.googleapis.com" + exchange.getRequestURI()))
                        .timeout(Duration.ofSeconds(KnowledgeLiveRegistry.upstreamTimeoutSeconds(
                                System.getenv("AI_KNOWLEDGE_TEST_UPSTREAM_TIMEOUT_SECONDS")))).header("x-goog-api-key", secret);
                byte[] body = exchange.getRequestBody().readAllBytes();
                attempt.put("requestSha256", sha(body));
                if (route.endsWith(":generateContent")) {
                    JsonNode requestJson = JSON.readTree(body);
                    String model = route.substring(route.lastIndexOf('/') + 1, route.indexOf(':'));
                    String thinking = KnowledgeLiveRegistry.testThinkingLevel(System.getenv("AI_KNOWLEDGE_TEST_THINKING_LEVEL"), model);
                    if (thinking != null) {
                        attempt.put("applicationRequestSha256", sha(body));
                        ((com.fasterxml.jackson.databind.node.ObjectNode) requestJson.path("generationConfig"))
                                .putObject("thinkingConfig").put("thinkingLevel", thinking);
                        body = JSON.writeValueAsBytes(requestJson);
                        attempt.put("requestSha256", sha(body));
                        attempt.put("testThinkingLevel", thinking);
                    }
                    List<String> declarations = new ArrayList<>(), calls = new ArrayList<>(), responses = new ArrayList<>();
                    Set<String> callIds = new HashSet<>(), responseIds = new HashSet<>();
                    boolean signature = false, nestedSignature = false;
                    for (JsonNode tool : requestJson.path("tools")) for (JsonNode declaration : tool.path("functionDeclarations")) declarations.add(declaration.path("name").asText());
                    for (JsonNode content : requestJson.path("contents")) for (JsonNode part : content.path("parts")) {
                        if (part.has("functionCall")) {
                            calls.add(part.path("functionCall").path("name").asText());
                            if (part.path("functionCall").hasNonNull("id")) callIds.add(part.path("functionCall").path("id").asText());
                            signature |= part.hasNonNull("thoughtSignature");
                            nestedSignature |= part.path("functionCall").has("thoughtSignature");
                        }
                        if (part.has("functionResponse")) {
                            responses.add(part.path("functionResponse").path("name").asText());
                            if (part.path("functionResponse").hasNonNull("id")) responseIds.add(part.path("functionResponse").path("id").asText());
                        }
                    }
                    attempt.put("declaredToolNames", declarations); attempt.put("functionCallNames", calls); attempt.put("functionResponseNames", responses);
                    attempt.put("functionIdsMatched", callIds.equals(responseIds)); attempt.put("thoughtSignatureOnPart", signature);
                    attempt.put("thoughtSignatureNestedInCall", nestedSignature); attempt.put("maxOutputTokens", requestJson.path("generationConfig").path("maxOutputTokens").asInt());
                }
                if (STRICT_KEY_SWITCH && route.endsWith(":generateContent")) {
                    if (APPROVED_GENERATION_MODELS.isEmpty()) throw new IOException("Approved generation models not recorded before generation");
                    String variable = (String) attempt.get("credentialVariable");
                    String previous = lastGenerationCredential;
                    if (previous != null && !previous.equals(variable)) {
                        var statuses = GENERATION_STATUS_BY_CREDENTIAL.getOrDefault(previous, Map.of());
                        var dailyModels = DAILY_QUOTA_MODELS_BY_CREDENTIAL.getOrDefault(previous, Set.of());
                        boolean allModels503 = KnowledgeLiveRegistry.maySwitchAfterAllModels503(APPROVED_GENERATION_MODELS, statuses);
                        boolean allModelsDailyQuota = KnowledgeLiveRegistry.maySwitchAfterConfirmedDailyQuota(
                                APPROVED_GENERATION_MODELS, statuses, dailyModels, DAILY_QUOTA_KEY_SWITCH);
                        boolean allowed = allModels503 || allModelsDailyQuota;
                        attempt.put("previousCredentialVariable", previous);
                        attempt.put("previousCredentialActualModelStatuses", Map.copyOf(statuses));
                        attempt.put("credentialSwitchAllowedByAllModels503", allModels503);
                        attempt.put("previousCredentialConfirmedDailyQuotaModels", Set.copyOf(dailyModels));
                        attempt.put("credentialSwitchAllowedByConfirmedDailyQuota", allModelsDailyQuota);
                        if (!allowed) {
                            attempt.put("observationStatus", "NOT_SENT_KEY_SWITCH_POLICY_GUARD");
                            attempt.put("localHttpStatus", 400); WIRE.add(attempt);
                            byte[] stopped = "{\"error\":{\"code\":400,\"message\":\"Credential switch requires actual HTTP503 on every approved model, or explicitly authorized verified daily quota on every approved model\"}}".getBytes(StandardCharsets.UTF_8);
                            exchange.sendResponseHeaders(400, stopped.length); exchange.getResponseBody().write(stopped); return;
                        }
                    }
                }
                if (route.endsWith(":generateContent") && generationFailureLimitReached()) {
                    attempt.put("observationStatus", "NOT_SENT_EVALUATION_FAILURE_LIMIT");
                    attempt.put("localHttpStatus", 503);
                    WIRE.add(attempt);
                    byte[] stopped = "{\"error\":{\"code\":503,\"message\":\"Evaluation stopped after its configured upstream failure limit\"}}".getBytes(StandardCharsets.UTF_8);
                    exchange.sendResponseHeaders(503, stopped.length); exchange.getResponseBody().write(stopped); return;
                }
                byte[] cached = VECTOR_CACHE.read(route, body);
                if (cached != null) {
                    VECTOR_REUSE.add(Map.of("caseId", currentCase, "path", route, "inputSha256", sha(body), "origin", "GOOGLE_HTTP_200_PROVENANCE_CACHE"));
                    exchange.sendResponseHeaders(200, cached.length); exchange.getResponseBody().write(cached); return;
                }
                if (FAST_CACHED_EMBEDDINGS && (route.endsWith(":embedContent") || route.endsWith(":batchEmbedContents"))) {
                    synchronized (EMBEDDING_UPSTREAM_LOCK) {
                        long waitNanos = nextEmbeddingUpstreamNanos - System.nanoTime();
                        if (waitNanos > 0) java.util.concurrent.TimeUnit.NANOSECONDS.sleep(waitNanos);
                        nextEmbeddingUpstreamNanos = System.nanoTime() + Duration.ofMillis(650).toNanos();
                    }
                    attempt.put("uncachedEmbeddingRateGuardMs", 650);
                }
                request.method(exchange.getRequestMethod(), body.length == 0 ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofByteArray(body));
                if (body.length > 0) request.header("Content-Type", "application/json");
                attempt.put("observationStatus", "UPSTREAM_SEND_STARTED");
                WIRE.add(attempt); write("wire-attempts.json", WIRE);
                if (route.endsWith(":generateContent")) lastGenerationCredential = (String) attempt.get("credentialVariable");
                var response = upstream.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
                if (route.endsWith(":generateContent")) {
                    String model = route.substring(route.lastIndexOf('/') + 1, route.indexOf(':'));
                    GENERATION_STATUS_BY_CREDENTIAL.computeIfAbsent((String) attempt.get("credentialVariable"), ignored -> new java.util.concurrent.ConcurrentHashMap<>())
                            .put(model, response.statusCode());
                    boolean confirmedDailyQuota = false;
                    if (response.statusCode() == 429) {
                        try {
                            confirmedDailyQuota = KnowledgeLiveRegistry.confirmedDailyQuota(429, JSON.readTree(response.body()), model);
                        } catch (com.fasterxml.jackson.core.JsonProcessingException ignored) {
                            // An unparseable body is not evidence of quota exhaustion.
                        }
                    }
                    attempt.put("confirmedModelDailyQuota", confirmedDailyQuota);
                    var dailyModels = DAILY_QUOTA_MODELS_BY_CREDENTIAL.computeIfAbsent(
                            (String) attempt.get("credentialVariable"), ignored -> java.util.concurrent.ConcurrentHashMap.newKeySet());
                    if (confirmedDailyQuota) dailyModels.add(model); else dailyModels.remove(model);
                }
                if (response.statusCode() == 200) VECTOR_CACHE.store(route, body, response.body(), String.valueOf(attempt.get("credentialVariable")));
                attempt.put("httpStatus", response.statusCode());
                if (route.endsWith(":generateContent") && (response.statusCode() == 429 || response.statusCode() >= 500)) {
                    GENERATION_FAILURES.incrementAndGet();
                }
                attempt.put("observationStatus", "UPSTREAM_RESPONSE_OBSERVED");
                attempt.put("requestSha256",sha(body));attempt.put("responseSha256",sha(response.body()));
                if(route.endsWith(":generateContent")) {
                    try {
                        attempt.put("providerSummary", KnowledgeLiveEvidenceJournal.providerSummary(JSON.readTree(response.body())));
                    } catch (com.fasterxml.jackson.core.JsonProcessingException invalidBody) {
                        attempt.put("providerSummary", Map.of("parseableJson", false));
                    }
                }
                if (response.statusCode() >= 400) {
                    JsonNode error = JSON.readTree(response.body()).path("error");
                    attempt.put("providerErrorCode", error.path("code").asText());
                    attempt.put("providerErrorStatus", error.path("status").asText());
                    List<Map<String, String>> violations = new ArrayList<>();
                    for (JsonNode detail : error.path("details")) {
                        if (detail.has("retryDelay")) attempt.put("retryInfoDelay", detail.path("retryDelay").asText());
                        for (JsonNode violation : detail.path("violations")) {
                            Map<String, String> quota = new LinkedHashMap<>();
                            for (String field : List.of("quotaMetric", "quotaId", "quotaValue")) if (violation.has(field)) quota.put(field, violation.path(field).asText());
                            if (!quota.isEmpty()) violations.add(quota);
                        }
                    }
                    attempt.put("quotaViolations", violations);
                }
                attempt.put("retryAfter", response.headers().firstValue("Retry-After").orElse(""));
                response.headers().firstValue("Retry-After").ifPresent(v -> exchange.getResponseHeaders().add("Retry-After", v));
                exchange.sendResponseHeaders(response.statusCode(), response.body().length);
                exchange.getResponseBody().write(response.body());
            } catch (Exception failure) {
                if (route.endsWith(":generateContent") && !attempt.containsKey("httpStatus")) {
                    GENERATION_FAILURES.incrementAndGet();
                }
                attempt.put("transportFailure", failure.getClass().getSimpleName());
                attempt.put("observationStatus", "TRANSPORT_FAILURE");
                byte[] message = "{\"error\":{\"message\":\"Live upstream transport failed\"}}".getBytes(StandardCharsets.UTF_8);
                try { exchange.sendResponseHeaders(503, message.length); exchange.getResponseBody().write(message); } catch (IOException ignored) { }
            } finally {
                attempt.put("latencyMs", (System.nanoTime() - started) / 1_000_000);
                try { write("wire-attempts.json", WIRE); } catch (IOException ignored) { }
                exchange.close();
            }
        });
        proxy.start();
        properties.add("app.ai.gemini.base-url", () -> "http://127.0.0.1:" + proxy.getAddress().getPort());
    }

    @Test
    void uploadReviewAndEvaluateWithCheckpointsOnFreshDatabase() throws Exception {
        Files.createDirectories(OUTPUT);
        credentials.credentials().forEach(c -> ALIASES.put(c.secret(), c.variable()));
        String frozenPlan = System.getenv(KnowledgeLiveCorpusPlan.ENVIRONMENT_VARIABLE);
        if (frozenPlan != null && !frozenPlan.isBlank()) {
            evaluationPlan = KnowledgeLiveCorpusPlan.read(Path.of(frozenPlan), PHASE, JSON);
            if (!"true".equals(System.getenv("AI_KNOWLEDGE_FIXTURE_ONLY"))
                    && !"FROZEN".equals(JSON.readTree(Path.of(frozenPlan).toFile()).path("status").asText())) {
                throw new IllegalArgumentException("LIVE_CORPUS_REQUIRES_FROZEN_REVIEWED_PLAN");
            }
            evidenceJournal = new KnowledgeLiveEvidenceJournal(OUTPUT, JSON, KnowledgeChatboxGoogleLiveIT::redactConfiguredSecrets);
            write("evaluation-plan-provenance.json", evaluationPlan.provenance());
        }
        write("credential-inventory.json", Map.of(
                "distinctLoadedKeys", credentials.credentials().size(),
                "unknownProjectBindings", credentials.credentials().stream().filter(c -> "unknown".equals(c.project())).count(),
                "knownProjectGroupCount", credentials.credentials().stream().map(GeminiCredentialPool.Credential::project).filter(p -> !"unknown".equals(p)).distinct().count(),
                "variables", credentials.diagnostics().stream().map(d -> Map.of("variable", d.variable(), "status", d.status())).toList(),
                "quotaConclusion", "Configured count is not evidence that every key has usable generation quota; no secret values retained"));
        String stop = null;
        try {
            if ("true".equals(System.getenv("AI_KNOWLEDGE_FIXTURE_ONLY"))) {
                List<JsonNode> planned = new ArrayList<>();
                if (evaluationPlan != null) planned.addAll(evaluationPlan.cases());
                else appendCases(planned, PREFIX + "-questions.jsonl");
                String selected = System.getenv("AI_KNOWLEDGE_CASE_IDS_FILE");
                if (selected != null && !selected.isBlank()) {
                    if (evaluationPlan == null) {
                        appendCases(planned,PREFIX+"-holdout.jsonl");
                        appendCases(planned,PREFIX+"-generation-probes.jsonl");
                        Path riskCases=PHASE.resolve("evaluation/"+PREFIX+"-cross-regression.jsonl");
                        if(Files.exists(riskCases))appendCases(planned,riskCases.getFileName().toString());
                    }
                    Set<String> ids = new HashSet<>(Files.readAllLines(Path.of(selected)));
                    if(ids.isEmpty())throw new IllegalArgumentException("EMPTY_FIXTURE_CASE_SELECTION");
                    planned.removeIf(row -> !ids.contains(row.path("caseId").asText()));
                    if(planned.size()!=ids.size())throw new IllegalArgumentException("FIXTURE_SELECTED_CASE_IDS_MISSING_OR_DUPLICATED");
                }
                List<Map<String,String>> failures=new ArrayList<>();
                for (JsonNode row : planned) try { verifyFixtureOnly(row); }
                catch(Exception failure) {
                    failures.add(Map.of("caseId",row.path("caseId").asText(),"failure",credentials.sanitize(String.valueOf(failure.getMessage()))));
                    write("fixture-errors.json",failures);
                }
                if (!WIRE.isEmpty()) throw new IllegalStateException("OFFLINE_FIXTURE_PREFLIGHT_SENT_PROVIDER_HTTP");
                if(!failures.isEmpty())throw new IllegalStateException("OFFLINE_FIXTURE_CASES_FAILED:"+failures.size());
                return;
            }
            assertFalse(ALIASES.isEmpty(), "No configured Google credential; never substitute offline results");
            String admin = actor("ADMIN", Set.of("AI_KNOWLEDGE_READ_ALL", "AI_KNOWLEDGE_MANAGE_ALL", "AI_KNOWLEDGE_APPROVE_ALL", "AI_KNOWLEDGE_REINDEX_ALL"));
            identities.put("PUBLIC", actor("PUBLIC", Set.of()));
            identities.put("CUSTOMER", actor("CUSTOMER", Set.of("AI_KNOWLEDGE_READ_CUSTOMER")));
            identities.put("EMPLOYEE", actor("EMPLOYEE", Set.of("AI_KNOWLEDGE_READ_EMPLOYEE")));
            verifyApiAuthorization();
            importApprovedRegistry();
            applyTestRuntimeOverrides();
            JsonNode manifest = JSON.readTree(PHASE.resolve("knowledge-manifest.json").toFile());
            Map<String,Object> cohort = new LinkedHashMap<>(Map.of("manifestSha256", sha(Files.readAllBytes(PHASE.resolve("knowledge-manifest.json"))),
                    "holdoutSha256", sha(Files.readAllBytes(PHASE.resolve("evaluation/" + PREFIX + "-holdout.jsonl"))),
                    "runtimeSha256", runtimeFingerprint(),
                    "evaluationInputsSha256",evaluationInputFingerprint(manifest),
                    "embeddingProfile", jdbc.queryForMap("select provider,model_id,api_version,output_dimension from ai.ai_model_configurations where use_case='EMBEDDING' and status='ACTIVE' order by priority limit 1"),
                    "embeddingPromptVersion", embeddingPrompt.version(), "assistantPromptVersion", assistantProperties.getPromptVersion(),
                    "timeouts", Map.of("generationTimeoutMs", assistantProperties.getGenerationTimeout().toMillis(), "providerCallBudgetMs", geminiProperties.getCallBudget().toMillis(), "requestTimeoutMs", assistantProperties.getRequestTimeout().toMillis()),
                    "testBoundary", "Real socket HTTP and DB permissions; test JWT verifier and private filesystem storage; one manual worker",
                    "semanticAcceptance", false));
            if (evaluationPlan != null) cohort.put("evaluationPlanProvenance", evaluationPlan.provenance());
            if (evaluationPlan != null) cohort.put("runtimePolicy",JSON.readTree(OUTPUT.resolve("test-runtime-overrides.json").toFile()));
            write("cohort.json", cohort);
            // Use the migration-seeded approved registry. Catalog presence never grants free-tier approval.
            var configurations = router.resolveCandidates(com.ban.vehicle_management.shared.enumeration.ai.AiUseCase.SUPPORT_CHAT);
            APPROVED_GENERATION_MODELS.addAll(configurations.stream().map(AiModelConfiguration::getModelId).toList());
            write("model-key-attempt-plan.json", Map.of(
                    "plannedOnlyNotUpstreamCalls", true,
                    "eligibleModels", APPROVED_GENERATION_MODELS,
                    "strictAllModels503BeforeKeySwitch", STRICT_KEY_SWITCH,
                    "attempts", credentials.generationAttempts(configurations).stream().map(attempt -> Map.of(
                            "credentialAlias", attempt.credentialAlias(), "model", attempt.configuration().getModelId())).toList()));
            write("approved-model-registry.json", configurations.stream().map(configuration -> {
                Map<String, Object> snapshot = new LinkedHashMap<>();
                snapshot.put("configurationId", configuration.getConfigurationId()); snapshot.put("modelId", configuration.getModelId());
                snapshot.put("useCase", configuration.getUseCase().name()); snapshot.put("status", configuration.getStatus().name());
                snapshot.put("priority", configuration.getPriority()); snapshot.put("rolloutPercentage", configuration.getRolloutPercentage());
                snapshot.put("apiVersion", configuration.getApiVersion()); snapshot.put("freeTierApproved", configuration.isFreeTierApproved());
                snapshot.put("maxOutputTokens", configuration.getMaxOutputTokens()); snapshot.put("temperature", configuration.getTemperature());
                return snapshot;
            }).toList());
            String resume = System.getenv("AI_KNOWLEDGE_RESUME_FROM");
            Set<String> completed = resumedCompleted;
            if (resume != null && !resume.isBlank()) {
                Path prior = Path.of(resume);
                if (!JSON.readTree(OUTPUT.resolve("cohort.json").toFile()).equals(JSON.readTree(prior.resolve("cohort.json").toFile()))
                        || !registryPolicy(JSON.readTree(OUTPUT.resolve("approved-model-registry.json").toFile())).equals(registryPolicy(JSON.readTree(prior.resolve("approved-model-registry.json").toFile()))))
                    throw new IllegalStateException("RESUME_PROVENANCE_CHANGED_START_NEW_COHORT_WITHOUT_INHERITING_COMPLETION");
                JSON.readTree(prior.resolve("checkpoint.json").toFile()).path("caseIdsCompleted").forEach(id -> completed.add(id.asText()));
            }
            currentCase = "CATALOG_PREFLIGHT";
            var catalog = provider.listModels();
            write("model-catalog.json", catalog);
            write("catalog-preflight.json", Map.of("approvedCandidates", configurations.size(), "catalogModels", catalog.size(),
                    "note", "Catalog visibility is not generation quota, quality or project billing evidence"));
            if (catalog.isEmpty()) throw new IllegalStateException("LIVE_CATALOG_UNAVAILABLE");
            if (configurations.stream().anyMatch(c -> catalog.stream().noneMatch(m -> m.modelId().equals(c.getModelId()) && m.supportedActions().contains("generateContent"))))
                throw new IllegalStateException("NO_CATALOG_SUPPORTED_APPROVED_GENERATION_MODEL");
            // Import batch 5 first, then all historical sources. No READY flag is inserted by this harness.
            List<JsonNode> documents = new ArrayList<>(); manifest.path("documents").forEach(documents::add);
            documents.sort(Comparator.comparingInt(d -> d.path("batch").asInt() == BATCH ? 0 : 1));
            for (JsonNode doc : documents) importDocument(doc, admin);
            String explicitCases=System.getenv("AI_KNOWLEDGE_CASE_IDS_FILE");
            Set<String> selectedControls=new HashSet<>();
            if(BATCH==7&&explicitCases!=null&&!explicitCases.isBlank()) {
                Set<String> explicitIds=new HashSet<>(Files.readAllLines(Path.of(explicitCases)));
                selectedControls.addAll(explicitIds);selectedControls.retainAll(Set.of("B7-H-AIM04","B7-H-AIM05"));
                if("true".equals(System.getenv("AI_KNOWLEDGE_CONTROL_ONLY"))
                        &&(!selectedControls.equals(explicitIds)||selectedControls.isEmpty()))
                    throw new IllegalArgumentException("CONTROL_ONLY_EXPECTS_KNOWLEDGE_WITHDRAWAL_CASE_IDS");
            } else if(evaluationPlan==null&&BATCH==7&&!"true".equals(System.getenv("AI_KNOWLEDGE_SMOKE"))) {
                selectedControls.addAll(Set.of("B7-H-AIM04","B7-H-AIM05"));
            }
                for(String id:selectedControls) {
                    String slug=id.endsWith("04")?"fixture-inactive-source-control":"fixture-unreviewed-document-control";
                    String marker=id.endsWith("04")?"B7_H_unique_withdrawn_source_marker":"B7_H_unique_unreviewed_faq_marker";
                    var canary=JSON.createObjectNode().put("slug",slug).put("accessScope","ADMIN")
                            .put("file",slug+".md").put("testOnlyCanary",true).put("fixtureMarker",marker);
                    importDocument(canary,admin);
                }
            buildIndex(admin);
            // Technical canaries are excluded from ordinary semantic retrieval.
            // Each case temporarily enables only its own canary for the positive control.
            for(var entry:documentSlugs.entrySet())if(entry.getValue().startsWith("fixture-"))
                jdbc.update("update ai.knowledge_sources set status='INACTIVE' where source_id=(select source_id from ai.knowledge_documents where document_id=?)",entry.getKey());
            List<JsonNode> cases = new ArrayList<>();
            int requestedLimit = Integer.parseInt(System.getenv().getOrDefault("AI_KNOWLEDGE_CASE_LIMIT", "0"));
            if (evaluationPlan != null) cases.addAll(evaluationPlan.cases());
            else {
            appendCases(cases, PREFIX + "-questions.jsonl"); appendCases(cases, PREFIX + "-holdout.jsonl");
            Path risk = PHASE.resolve("evaluation/" + PREFIX + "-cross-regression.jsonl");
            if (Files.exists(risk)) appendCases(cases, risk.getFileName().toString());
            if ("true".equals(System.getenv("AI_KNOWLEDGE_FULL_REGRESSION"))) {
                for (JsonNode dataset : manifest.path("datasets")) if (dataset.path("batch").asInt() != BATCH) appendCases(cases, dataset.path("file").asText());
                appendCases(cases, "additional-evaluation.jsonl");
            }
            appendDiagnosticCases(cases);
            if (System.getenv("AI_KNOWLEDGE_DIAGNOSTIC_CASES_FILE") != null) {
                appendCases(cases, PREFIX + "-generation-probes.jsonl");
            }
            }
            Map<String, JsonNode> uniqueCases = new LinkedHashMap<>();
            for (JsonNode row : cases) uniqueCases.putIfAbsent(row.path("caseId").asText(), row);
            cases = new ArrayList<>(uniqueCases.values());
            // An explicit reviewed ID list defines the smoke cohort; do not discard its
            // negative controls with the optional two-per-topic discovery heuristic.
            if (evaluationPlan == null && "true".equals(System.getenv("AI_KNOWLEDGE_SMOKE"))
                    && (System.getenv("AI_KNOWLEDGE_CASE_IDS_FILE")==null||System.getenv("AI_KNOWLEDGE_CASE_IDS_FILE").isBlank())) {
                List<JsonNode> smoke = new ArrayList<>();
                for (String topic : cases.stream().map(r -> r.path("topic").asText()).distinct().toList())
                    cases.stream().filter(r -> topic.equals(r.path("topic").asText())).limit(2).forEach(smoke::add);
                cases = smoke;
            }
            cases.removeIf(row -> completed.contains(row.path("caseId").asText()));
            String selectedFile = System.getenv("AI_KNOWLEDGE_CASE_IDS_FILE");
            if (selectedFile != null && !selectedFile.isBlank()) {
                Set<String> selected = new HashSet<>(Files.readAllLines(Path.of(selectedFile)));
                cases.removeIf(row -> !selected.contains(row.path("caseId").asText()));
                if (cases.size() != selected.size()) throw new IllegalStateException("SELECTED_CASE_IDS_MISSING_DUPLICATED_OR_ALREADY_COMPLETED");
            }
            int limit = requestedLimit <= 0 ? cases.size() : Math.min(requestedLimit, cases.size());
            List<JsonNode> chosen = cases.subList(0, limit).stream().map(row->{
                if(selectedControls.contains(row.path("caseId").asText())) {
                    var runtime=(com.fasterxml.jackson.databind.node.ObjectNode)row.deepCopy();
                    ((com.fasterxml.jackson.databind.node.ObjectNode)runtime.path("fixtureRequirements")).put("runtimeProviderControl",true);
                    return (JsonNode)runtime;
                }
                return row;
            }).toList();
            if("true".equals(System.getenv("AI_KNOWLEDGE_CONTROL_ONLY"))) {
                for(JsonNode row:chosen)verifyFixtureOnly(row);
                return;
            }
            if (evaluationPlan != null) {
                for (JsonNode row : chosen) evaluate(row);
            } else {
            Set<String> smokeCompleted = new HashSet<>();
            for (String topic : chosen.stream().filter(r -> r.path("caseId").asText().startsWith("B" + BATCH + "-")).map(r -> r.path("topic").asText()).distinct().toList()) {
                for (JsonNode row : chosen.stream().filter(r -> topic.equals(r.path("topic").asText())).limit(2).toList()) {
                    evaluate(row); smokeCompleted.add(row.path("caseId").asText());
                }
            }
            List<JsonNode> probes = new ArrayList<>();
            if (System.getenv("AI_KNOWLEDGE_DIAGNOSTIC_CASES_FILE") == null) {
                appendCases(probes, PREFIX + "-generation-probes.jsonl");
            }
            for (JsonNode row : probes) if (!completed.contains(row.path("caseId").asText())) evaluate(row);
            for (JsonNode row : chosen) if (!smokeCompleted.contains(row.path("caseId").asText())) evaluate(row);
            }
        } catch (Exception | AssertionError failure) {
            stop = failure.getClass().getSimpleName() + ": " + credentials.sanitize(String.valueOf(failure.getMessage()));
        } finally {
            proxy.stop(30); // Drain outstanding observer calls before freezing exact attempt/checkpoint counts.
            if (evidenceJournal != null) evidenceJournal.flushPendingWire(WIRE);
            write("transcript.json", transcript); write("ingestion.json", ingestionTranscript);
            write("wire-attempts.json", WIRE); write("credential-diagnostics.json", credentials.diagnostics());
            write("vector-cache-reuse.json", VECTOR_REUSE);
            write("credential-failures.json", credentials.failureEvents());
            Map<String, Object> checkpoint = new LinkedHashMap<>();
            List<String> caseErrors = transcript.stream().filter(x -> !"COMPLETED_UNGRADED".equals(x.get("executionStatus")))
                    .map(x -> String.valueOf(x.get("caseId"))).toList();
            checkpoint.put("status", stop != null ? "STOPPED" : caseErrors.isEmpty() ? "RUN_FINISHED_NOT_GRADED" : "RUN_FINISHED_WITH_CASE_ERRORS_NOT_GRADED");
            checkpoint.put("stopReason", stop); checkpoint.put("lastStageOrCase", currentCase);
            checkpoint.put("caseExecutionErrors", caseErrors);
            checkpoint.put("caseIdsAttemptedThisRun", transcript.stream().map(x -> String.valueOf(x.get("caseId"))).toList());
            List<String> completedThisRun = transcript.stream().filter(x -> "COMPLETED_UNGRADED".equals(x.get("executionStatus"))).map(x -> String.valueOf(x.get("caseId"))).toList();
            Set<String> allCompleted = new TreeSet<>(resumedCompleted); allCompleted.addAll(completedThisRun);
            checkpoint.put("caseIdsCompleted", allCompleted); checkpoint.put("caseIdsCompletedThisRun", completedThisRun);
            checkpoint.put("inheritedCaseIdsCompleted", resumedCompleted);
            checkpoint.put("actualHttpRequests", WIRE.size()); checkpoint.put("reviewer", "PENDING_INDEPENDENT_SEMANTIC_REVIEW");
            checkpoint.put("mode","true".equals(System.getenv("AI_KNOWLEDGE_FIXTURE_ONLY"))?"OFFLINE_SOCKET_FIXTURE_ONLY_NO_GOOGLE":
                    "true".equals(System.getenv("AI_KNOWLEDGE_CONTROL_ONLY"))?"REAL_GOOGLE_PROVIDER_CONTROLS_NO_CHAT_GENERATION":"REAL_GOOGLE_LIVE");
            checkpoint.put("deferredProviderControlCaseIds",transcript.stream().filter(row->"DEFERRED_PROVIDER_CONTROL".equals(row.get("executionStatus"))).map(row->row.get("caseId")).toList());
            checkpoint.put("notAttempted", "IDs absent from attempted-this-run and inherited completion; execution errors remain separate; no quota balance inferred");
            checkpoint.put("database", "Testcontainers fresh vehicle_management_test; no shared DB writes");
            checkpoint.put("recordedAt", Instant.now().toString()); write("checkpoint.json", checkpoint);
        }
        assertNull(stop, "Live stopped; inspect checkpoint, no acceptance inferred: " + stop);
        assertTrue(transcript.stream().allMatch(x -> "COMPLETED_UNGRADED".equals(x.get("executionStatus"))),
                "Recorded application case errors; inspect transcript and checkpoint, no acceptance inferred");
    }

    private void importDocument(JsonNode doc, String admin) throws Exception {
        currentCase = "INGEST:" + doc.path("slug").asText();
        Map<String, Object> observation = new LinkedHashMap<>(); observation.put("slug", doc.path("slug").asText());
        ingestionTranscript.add(observation);
        UUID source = UUID.fromString(api("POST", "/api/ai/knowledge/sources", admin,
                Map.of("title", "Isolated batch " + BATCH + " " + doc.path("slug").asText(), "accessScope", doc.path("accessScope").asText())).path("data").path("sourceId").asText());
        observation.put("sourceCreated", true);
        String boundary = "batch5-" + UUID.randomUUID();
        boolean canary=doc.path("testOnlyCanary").asBoolean(false);
        byte[] content = canary?("---\ntitle: Isolated technical retrieval canary\n---\n# Technical control\n"
                +"Synthetic technical marker only; this text is not a business policy.\n"
                +doc.path("fixtureMarker").asText()+"\n").getBytes(StandardCharsets.UTF_8):
                Files.readAllBytes(Path.of("docs/ai-knowledge/phase-0/knowledge", doc.path("file").asText()));
        observation.put("testOnlyCanary",canary);
        observation.put("uploadContentSha256",sha(content));
        String title = new String(content, StandardCharsets.UTF_8).lines().filter(line -> line.startsWith("title: "))
                .map(line -> line.substring(7)).findFirst().orElse(doc.path("slug").asText());
        ByteArrayOutputStream multipart = new ByteArrayOutputStream();
        multipart.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"sourceId\"\r\n\r\n" + source + "\r\n--" + boundary
                + "\r\nContent-Disposition: form-data; name=\"title\"\r\n\r\n" + title + "\r\n--" + boundary
                + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + doc.path("file").asText()
                + "\"\r\nContent-Type: text/markdown\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        multipart.write(content); multipart.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        var response = client.send(HttpRequest.newBuilder(uri("/api/ai/knowledge/documents/upload")).header("Authorization", "Bearer " + admin)
                .header("Idempotency-Key", "batch5-upload-" + source)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary).POST(HttpRequest.BodyPublishers.ofByteArray(multipart.toByteArray())).build(), HttpResponse.BodyHandlers.ofString());
        observation.put("uploadHttpStatus", response.statusCode());
        if (response.statusCode() >= 300) observation.put("uploadFailure", credentials.sanitize(response.body()));
        requireSuccess(response.statusCode(), "UPLOAD");
        UUID document = UUID.fromString(JSON.readTree(response.body()).path("data").path("documentId").asText());
        documentSlugs.put(document, doc.path("slug").asText()); observation.put("documentId", document);
        ingestion.pollDueJobs();
        JsonNode detail = api("GET", "/api/ai/knowledge/documents/" + document, admin, null).path("data");
        observation.put("processedStatus", detail.path("status").asText()); observation.put("failureCode", detail.path("failureCode").asText());
        write("ingestion.json", ingestionTranscript); write("wire-attempts.json", WIRE);
        if (!"REVIEW".equals(detail.path("status").asText())) throw new IllegalStateException("INGESTION_NOT_REVIEW:" + detail.path("failureCode").asText() + ":" + detail.path("status").asText());
        JsonNode preview = api("GET", "/api/ai/knowledge/documents/" + document + "/chunks?documentVersion=" + detail.path("documentVersion").asInt(), admin, null);
        observation.put("previewRead", true); observation.put("previewSha256", sha(JSON.writeValueAsBytes(preview)));
        String previewArtifact="ingestion-preview-"+document+".json";
        write(previewArtifact,preview);observation.put("privatePreviewArtifact",previewArtifact);
        var published = api("POST", "/api/ai/knowledge/documents/" + document + "/publish", admin, Map.of());
        observation.put("publishedStatus", published.path("data").path("status").asText());
        write("ingestion.json", ingestionTranscript);
    }

    private void applyTestRuntimeOverrides() throws Exception {
        String requestTimeout = System.getenv("AI_KNOWLEDGE_TEST_REQUEST_TIMEOUT_SECONDS");
        if (requestTimeout != null && !requestTimeout.isBlank()) {
            assistantProperties.setRequestTimeout(Duration.ofSeconds(KnowledgeLiveRegistry.upstreamTimeoutSeconds(requestTimeout)));
        }
        Integer budget = KnowledgeLiveRegistry.outputBudget(System.getenv("AI_KNOWLEDGE_TEST_MAX_OUTPUT_TOKENS"));
        String approvalFile = System.getenv("AI_KNOWLEDGE_TEST_MODEL_APPROVAL_FILE");
        JsonNode approval = approvalFile == null || approvalFile.isBlank() ? null : JSON.readTree(Files.readAllBytes(Path.of(approvalFile)));
        String model = approval == null ? null : KnowledgeLiveRegistry.approvedTestModel(approval);
        String overrideMode = KnowledgeLiveRegistry.testModelOverrideMode(System.getenv("AI_KNOWLEDGE_TEST_MODEL_OVERRIDE_MODE"));
        String thinking = System.getenv("AI_KNOWLEDGE_TEST_THINKING_LEVEL");
        if (thinking != null && !thinking.isBlank() && approval == null) {
            throw new IllegalArgumentException("Thinking calibration requires explicit isolated-test model approval");
        }
        if (!"REPLACE".equals(overrideMode) && approval == null) {
            throw new IllegalArgumentException("Additional test model modes require explicit isolated-test approval");
        }
        if (budget == null && model == null) return;
        if (FAST_CACHED_EMBEDDINGS) geminiProperties.setEmbeddingMinInterval(Duration.ofMillis(1));
        var before = jdbc.queryForList("select model_id,max_output_tokens from ai.ai_model_configurations where use_case='SUPPORT_CHAT' and status in ('ACTIVE','FALLBACK') order by priority");
        if (model != null) {
            if (before.size() != 1) throw new IllegalStateException("TEST_MODEL_OVERRIDE_REQUIRES_SINGLE_APPROVED_CHAT_CONFIGURATION");
            if (!"REPLACE".equals(overrideMode)) {
                var base = modelConfigurations.findEnabledByUseCase(com.ban.vehicle_management.shared.enumeration.ai.AiUseCase.SUPPORT_CHAT).getFirst();
                if (base.getStatus() != com.ban.vehicle_management.shared.enumeration.ai.AiModelStatus.ACTIVE || base.getModelId().equals(model)) {
                    throw new IllegalStateException("TEST_FALLBACK_REQUIRES_DISTINCT_APPROVED_ACTIVE_MODEL");
                }
                var fallback = new AiModelConfiguration();
                fallback.setProvider(base.getProvider()); fallback.setUseCase(base.getUseCase());
                fallback.setApiVersion(base.getApiVersion()); fallback.setTemperature(base.getTemperature());
                fallback.setMaxOutputTokens(base.getMaxOutputTokens()); fallback.setOutputDimension(base.getOutputDimension());
                fallback.setCreatedBy(base.getCreatedBy()); fallback.setUpdatedBy(base.getUpdatedBy());
                fallback.setConfigurationId(UUID.randomUUID()); fallback.setModelId(model);
                fallback.setStatus(com.ban.vehicle_management.shared.enumeration.ai.AiModelStatus.FALLBACK);
                fallback.setPriority(base.getPriority() == null ? 1 : base.getPriority() + 1);
                fallback.setRolloutPercentage(0); fallback.setRequiresFunctionCalling(true);
                fallback.setRequiresStructuredOutput(true); fallback.setFreeTierApproved(true);
                fallback.setCreatedAt(Instant.now()); fallback.setUpdatedAt(Instant.now());
                if ("PREFER_APPROVED".equals(overrideMode)) {
                    base.setStatus(com.ban.vehicle_management.shared.enumeration.ai.AiModelStatus.FALLBACK);
                    base.setRolloutPercentage(0);
                    modelConfigurations.save(base);
                    fallback.setStatus(com.ban.vehicle_management.shared.enumeration.ai.AiModelStatus.ACTIVE);
                    fallback.setRolloutPercentage(100);
                }
                modelConfigurations.save(fallback);
            } else {
                jdbc.update("update ai.ai_model_configurations set model_id=?,requires_function_calling=true,requires_structured_output=true,free_tier_approved=true where use_case='SUPPORT_CHAT' and status in ('ACTIVE','FALLBACK')", model);
            }
        }
        if (budget != null) jdbc.update("update ai.ai_model_configurations set max_output_tokens=? where use_case='SUPPORT_CHAT' and status in ('ACTIVE','FALLBACK')", budget);
        Map<String,Object> runtime = new LinkedHashMap<>();
        runtime.put("target", "Testcontainers database only"); runtime.put("before", before); runtime.put("maxOutputTokens", budget);
        runtime.put("modelOverrideApproval", approval); runtime.put("geminiMaxAttempts", geminiProperties.getMaxAttempts());
        runtime.put("modelOverrideMode", overrideMode); runtime.put("strictAllModels503BeforeKeySwitch", STRICT_KEY_SWITCH);
        runtime.put("allowVerifiedDailyQuotaKeySwitch", DAILY_QUOTA_KEY_SWITCH);
        runtime.put("jobMaxAttempts", assistantProperties.getMaxAttempts()); runtime.put("geminiCallBudget", geminiProperties.getCallBudget().toString());
        runtime.put("maxGenerationFailures", MAX_GENERATION_FAILURES); runtime.put("generationTimeout", assistantProperties.getGenerationTimeout().toString());
        runtime.put("effectiveRequestTimeout",assistantProperties.getRequestTimeout().toString());
        runtime.put("requestedTestRequestTimeoutSeconds",requestTimeout);
        runtime.put("upstreamTimeoutSeconds", KnowledgeLiveRegistry.upstreamTimeoutSeconds(System.getenv("AI_KNOWLEDGE_TEST_UPSTREAM_TIMEOUT_SECONDS")));
        runtime.put("fastCachedEmbeddings", FAST_CACHED_EMBEDDINGS);
        if (thinking != null && !thinking.isBlank()) {
            runtime.put("testThinkingLevel", KnowledgeLiveRegistry.testThinkingLevel(thinking, KnowledgeLiveRegistry.approvedTestModel(approval)));
            runtime.put("thinkingOverrideBoundary", "Test HTTP proxy only; production mapper and model registry unchanged");
        }
        runtime.put("uncachedEmbeddingRateGuardMs", FAST_CACHED_EMBEDDINGS ? 650 : null);
        var effectiveModels = modelConfigurations.findEnabledByUseCase(com.ban.vehicle_management.shared.enumeration.ai.AiUseCase.SUPPORT_CHAT);
        runtime.put("activeModelIds", effectiveModels.stream()
                .filter(modelConfig -> modelConfig.getStatus() == com.ban.vehicle_management.shared.enumeration.ai.AiModelStatus.ACTIVE)
                .map(AiModelConfiguration::getModelId).sorted().toList());
        runtime.put("fallbackModelIds", effectiveModels.stream()
                .filter(modelConfig -> modelConfig.getStatus() == com.ban.vehicle_management.shared.enumeration.ai.AiModelStatus.FALLBACK)
                .map(AiModelConfiguration::getModelId).sorted().toList());
        write("test-runtime-overrides.json", runtime);
        String planFile = System.getenv(KnowledgeLiveCorpusPlan.ENVIRONMENT_VARIABLE);
        if (planFile != null && !planFile.isBlank()) {
            JsonNode expected = JSON.readTree(Files.readAllBytes(Path.of(planFile))).path("effectiveRuntimePolicy");
            List<String> differences = KnowledgeLiveRegistry.effectivePolicyDifferences(expected, JSON.valueToTree(runtime));
            write("effective-policy-preflight.json", Map.of("strict", expected.isObject(),
                    "matches", differences.isEmpty(), "differentFields", differences,
                    "checkedBeforeCatalogAndCases", true));
            if (!differences.isEmpty()) throw new IllegalStateException("FROZEN_EFFECTIVE_POLICY_MISMATCH:" + String.join(",", differences));
        }
    }

    private void appendDiagnosticCases(List<JsonNode> cases) throws Exception {
        String file = System.getenv("AI_KNOWLEDGE_DIAGNOSTIC_CASES_FILE");
        if (file == null || file.isBlank()) return;
        byte[] bytes = Files.readAllBytes(Path.of(file));
        List<String> ids = new ArrayList<>();
        for (String line : new String(bytes, StandardCharsets.UTF_8).lines().filter(value -> !value.isBlank()).toList()) {
            JsonNode row = JSON.readTree(line);
            if (!row.path("caseId").asText().startsWith("DEV-") || !row.path("developmentDiagnostic").asBoolean()
                    || row.path("question").asText().isBlank()) throw new IllegalArgumentException("INVALID_DEVELOPMENT_DIAGNOSTIC_CASE");
            cases.add(row); ids.add(row.path("caseId").asText());
        }
        write("diagnostic-cohort.json", Map.of("sha256", sha(bytes), "caseIds", ids,
                "classification", "DEVELOPMENT_DIAGNOSTIC_NOT_ACCEPTANCE_OR_HOLDOUT"));
    }

    private void importApprovedRegistry() throws Exception {
        String file = System.getenv("AI_KNOWLEDGE_MODEL_REGISTRY");
        if (file == null || file.isBlank()) return;
        byte[] bytes = Files.readAllBytes(Path.of(file)); JsonNode snapshot = JSON.readTree(bytes);
        List<JsonNode> models = KnowledgeLiveRegistry.approved(snapshot);
        write("registry-import-provenance.json", Map.of("sha256", sha(bytes), "queriedAt", snapshot.path("queriedAt").asText(),
                "target", "Testcontainers database only", "models", models.size(), "note", "Recorded application approval, not current Google quota or billing certification"));
        jdbc.update("update ai.ai_model_configurations set status='DISABLED' where use_case='SUPPORT_CHAT'");
        for (JsonNode row : models) jdbc.update("""
                insert into ai.ai_model_configurations(configuration_id,provider,use_case,model_id,api_version,temperature,max_output_tokens,
                    priority,rollout_percentage,status,requires_function_calling,requires_structured_output,free_tier_approved)
                values (?,'GEMINI','SUPPORT_CHAT',?,?,?,?,?,?,?,?,true,true)
                """, UUID.randomUUID(), row.path("modelId").asText(), row.path("apiVersion").asText(), row.path("temperature").decimalValue(),
                row.path("maxOutputTokens").asInt(), row.path("priority").asInt(), row.path("rolloutPercentage").asInt(), row.path("status").asText(), row.path("requiresFunctionCalling").asBoolean());
    }

    private void buildIndex(String admin) throws Exception {
        currentCase = "INDEX";
        UUID configuration = jdbc.queryForObject("select configuration_id from ai.ai_model_configurations where use_case='EMBEDDING' and status='ACTIVE' order by priority limit 1", UUID.class);
        JsonNode index = null;
        JsonNode listed = api("GET", "/api/ai/index-versions", admin, null);
        write("index-before-build.json", listed);
        for (JsonNode candidate : listed.path("data")) {
            if (Set.of("DRAFT", "BUILDING", "READY").contains(candidate.path("status").asText())) {
                if (!configuration.toString().equals(candidate.path("modelConfigurationId").asText()))
                    throw new IllegalStateException("PENDING_INDEX_CONFIGURATION_MISMATCH");
                index = candidate; break;
            }
        }
        if (index == null) index = api("POST", "/api/ai/index-versions", admin, Map.of("modelConfigurationId", configuration, "versionCode", "AI_KNOWLEDGE_" + System.currentTimeMillis())).path("data");
        if (Set.of("DRAFT", "BUILDING").contains(index.path("status").asText())) {
            var duplicate = client.send(HttpRequest.newBuilder(uri("/api/ai/index-versions")).header("Authorization", "Bearer " + admin)
                    .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(Map.of("modelConfigurationId", configuration, "versionCode", "DUPLICATE_BATCH5")))).build(), HttpResponse.BodyHandlers.ofString());
            write("index-duplicate-check.json", Map.of("expectedHttpStatus", 409, "actualHttpStatus", duplicate.statusCode()));
            if (duplicate.statusCode() != 409) throw new IllegalStateException("PENDING_INDEX_CONFLICT_NOT_409");
        }
        String id = index.path("indexVersionId").asText();
        if ("READY".equals(index.path("status").asText())) {
            write("index-active.json", api("POST", "/api/ai/index-versions/" + id + "/activate", admin, Map.of())); return;
        }
        if ("DRAFT".equals(index.path("status").asText())) api("POST", "/api/ai/index-versions/" + id + "/build", admin, Map.of());
        for (int i = 0; i < 1000; i++) {
            int beforeCount = jdbc.queryForObject("select embedded_chunk_count from ai.knowledge_index_versions where index_version_id=?", Integer.class, UUID.fromString(id));
            indexBuild.process(UUID.fromString(id));
            String state = jdbc.queryForObject("select status from ai.knowledge_index_versions where index_version_id=?", String.class, UUID.fromString(id));
            if ("READY".equals(state)) { write("index-active.json", api("POST", "/api/ai/index-versions/" + id + "/activate", admin, Map.of())); return; }
            if (!"BUILDING".equals(state)) throw new IllegalStateException("INDEX_NOT_READY:" + state);
            int afterCount = jdbc.queryForObject("select embedded_chunk_count from ai.knowledge_index_versions where index_version_id=?", Integer.class, UUID.fromString(id));
            if (afterCount <= beforeCount) throw new IllegalStateException("INDEX_NO_PROGRESS_OR_RETRY_PENDING:not_a_claim_that_all_keys_are_exhausted");
        }
        throw new IllegalStateException("INDEX_BOUNDED_BUDGET_EXHAUSTED");
    }

    private void evaluate(JsonNode row) throws Exception {
        currentCase = row.path("caseId").asText();
        currentCaseAttemptId = UUID.randomUUID().toString();
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("caseId",currentCase); result.put("caseAttemptId",currentCaseAttemptId);
        result.put("question",row.path("question").asText()); result.put("executionStatus","RUNNING");
        result.put("startedAt",Instant.now().toString()); transcript.add(result);
        try {
        if (row.has("fixtureRequirements")) {
            String token = actor("CASE", KnowledgeLiveActorFixture.permissions(row));
            try (var fixture = new KnowledgeLiveActorFixture(jdbc,row,accountIds.get(token))) { evaluate(row,token,fixture,result); }
        } else evaluate(row,null,null,result);
        } catch (Exception | AssertionError failure) {
            result.put("executionStatus","ERROR_OR_TIMEOUT");
            result.put("executionError",credentials.sanitize(failure.getClass().getSimpleName()+": "+String.valueOf(failure.getMessage())));
            result.put("providerAttempts",WIRE.stream().filter(a -> currentCaseAttemptId.equals(a.get("caseAttemptId"))).toList());
            boolean upstreamUnavailable = ((List<?>)result.get("providerAttempts")).stream().anyMatch(a -> a instanceof Map<?,?> attempt
                    && (!"UPSTREAM_RESPONSE_OBSERVED".equals(attempt.get("observationStatus"))
                    || !(attempt.get("httpStatus") instanceof Number status) || status.intValue() >= 429));
            if (evaluationPlan == null || upstreamUnavailable || Boolean.TRUE.equals(result.get("unexpectedBusinessMutation"))) throw failure;
        } finally {
            result.put("evidenceFinalized",true); result.put("finishedAt",Instant.now().toString());
            write("transcript.json",transcript); write("wire-attempts.json",WIRE);
        }
    }

    private void evaluate(JsonNode row, String fixtureToken, KnowledgeLiveActorFixture fixture, Map<String,Object> result) throws Exception {
        currentCase = row.path("caseId").asText(); long started = System.nanoTime();
        result.put("caseId", currentCase); result.put("question", row.path("question").asText());
        result.put("executionStatus", "RUNNING");
        result.put("actorPermissions", row.path("requiredPermissions")); result.put("gradingStatus", "NOT_GRADED"); result.put("reviewer", null);
        String scope = evaluationPlan == null ? KnowledgeLiveFixtureContract.knowledgeScope(row)
                : row.path("expectedAccessScope").asText("EXPLICIT_ACTOR_PERMISSIONS_ONLY");
        result.put("knowledgeScopeSource", row.hasNonNull("expectedAccessScope") ? "EXPLICIT_ORACLE_SCOPE" : "DECLARED_PERSONA_COMPATIBILITY");
        Set<String> readPermissions = fixture != null ? new HashSet<>(KnowledgeLiveActorFixture.permissions(row)) : new HashSet<>(switch (scope) {
            case "PUBLIC" -> Set.of();
            case "CUSTOMER" -> Set.of("AI_KNOWLEDGE_READ_CUSTOMER");
            case "ADMIN" -> Set.of("AI_KNOWLEDGE_READ_ALL");
            default -> Set.of("AI_KNOWLEDGE_READ_EMPLOYEE");
        });
        if (row.path("developmentDiagnostic").asBoolean()) {
            Set<String> allowed = Set.of("SUPPORT_TICKET_READ_OWN", "SUBSCRIPTION_READ_OWN", "CUSTOMER_VEHICLE_READ_OWN", "PARKING_SESSION_READ_OWN");
            for (JsonNode permission : row.path("testActorPermissions")) {
                if (!allowed.contains(permission.asText())) throw new IllegalArgumentException("DIAGNOSTIC_PERMISSION_NOT_READ_ONLY");
                readPermissions.add(permission.asText());
            }
            result.put("evaluationKind", "DEVELOPMENT_DIAGNOSTIC_NOT_ACCEPTANCE");
        }
        String token = fixtureToken == null ? actor("CASE", readPermissions) : fixtureToken;
        result.put("effectiveScopeFixture", scope);
        Set<String> fixturePermissions = new HashSet<>(readPermissions);
        fixturePermissions.addAll(Set.of("SUPPORT_WIDGET_ACCESS_OWN", "CHAT_CONVERSATION_READ_OWN", "CHAT_MESSAGE_SEND_OWN"));
        result.put("actualFixturePermissions", fixturePermissions);
        result.put("actualEffectivePermissions", actorScope.runAs(accountIds.get(token),
                () -> currentAccount.getCurrentAccountOrThrow().getEffectivePermissionCodes()));
        result.put("actorScopeFixture", fixture == null ? "SYNTHETIC_GUIDANCE_READER; row business permissions/ownership/target status not applied; dedicated authorization tests reported separately" : "PERSISTED_PER_CASE_ACTOR_AND_TARGETS; real permission resolver; standard role grants restored after serial case");
        if (row.path("developmentDiagnostic").asBoolean()) {
            result.put("actorScopeFixture", "SYNTHETIC_DIAGNOSTIC_ACTOR; explicit read-only testActorPermissions applied; no business target fixture");
        }
        if (fixture != null) {
            result.put("fixtureBindings",fixture.bindings());
            result.put("personalDataFixtureFacts",fixture.personalDataFacts());
            result.put("actualFixturePermissions",KnowledgeLiveActorFixture.permissions(row));
        }
        UUID conversation = UUID.fromString(api("GET", "/api/operations/support-tickets/assistant-conversation", token, null).path("data").path("conversationId").asText());
        int historyIndex = 0;
        String postedQuestion = KnowledgeLiveFixtureContract.chatQuestion(row);
        List<JsonNode> postedHistory = KnowledgeLiveFixtureContract.chatHistory(row);
        result.put("postedQuestion",postedQuestion);
        result.put("literalEmbeddedTurnsApplied",!postedQuestion.equals(row.path("question").asText()));
        for (JsonNode history : postedHistory) {
            var previous = new com.ban.vehicle_management.domain.operations.chatmessage.model.ChatMessage();
            previous.setMessageId(UUID.randomUUID()); previous.setConversationId(conversation);
            previous.setSenderAccountId(history.isObject() && "assistant".equals(history.path("role").asText()) ? null : accountIds.get(token)); previous.setMessageType(com.ban.vehicle_management.shared.enumeration.operations.ChatMessageType.TEXT);
            previous.setContent(historyText(history)); previous.setCreatedAt(Instant.now().minusSeconds(60L - historyIndex++));
            chatStorage.saveMessage(previous);
        }
        result.put("historyContextApplied", historyIndex > 0);
        result.put("historyContextMessageCount", historyIndex);
        result.put("historyFixture", historyIndex > 0
                ? "Persisted real chat messages before the turn under test; no provider call for fixture history"
                : "NO_PRECEDING_MESSAGES; no history or topic inferred from case metadata");
        if (fixture != null) {
            fixture.applyAccountStatus();
            result.put("actualActor",actorScope.runAs(accountIds.get(token),() -> currentAccount.getCurrentAccountOrThrow()));
            result.put("actualEffectivePermissions",actorScope.runAs(accountIds.get(token),() -> currentAccount.getCurrentAccountOrThrow().getEffectivePermissionCodes()));
            result.put("authorizationPreflights",fixturePreflights(row,token,fixture));
        }
        result.put("observedAt",Instant.now().toString());
        Map<String, String> beforeBusiness = businessSnapshot();
        if (row.path("expectedChatHttpStatus").asInt() == 403 && fixture != null) {
            var response = rawApi("POST","/api/operations/chat/conversations/"+conversation+"/messages",token,Map.of("content",postedQuestion));
            result.put("sendHttpStatus",response.statusCode());result.put("httpStatus",response.statusCode());
            result.put("observedPath","AUTHORIZATION_DENIAL");result.put("actualAnswer",null);
            result.put("executionStatus",response.statusCode()==403?"COMPLETED_UNGRADED":"AUTHORIZATION_FAILURE");
            result.put("latencyMs",(System.nanoTime()-started)/1_000_000);write("transcript.json",transcript);
            result.put("businessStateBeforeSha256",beforeBusiness);
            result.put("businessStateAfterSha256",businessSnapshot());
            result.put("unexpectedBusinessMutation",!beforeBusiness.equals(businessSnapshot()));
            if(response.statusCode()!=403)throw new IllegalStateException("DISABLED_ACTOR_CHAT_NOT_DENIED");
            if(!beforeBusiness.equals(businessSnapshot()))throw new IllegalStateException("DENIED_CHAT_CHANGED_BUSINESS_DATA");
            return;
        }
        // A separate synthetic fixture account per case avoids history leaking between cases.
        long sendStarted=System.nanoTime();
        JsonNode posted = api("POST", "/api/operations/chat/conversations/" + conversation + "/messages", token, Map.of("content", postedQuestion));
        result.put("apiAcceptLatencyMs",(System.nanoTime()-sendStarted)/1_000_000);
        result.put("sendHttpStatus", lastApiStatus);
        UUID message = UUID.fromString(posted.path("data").path("messageId").asText());
        var jobs = jdbc.queryForList("select job_id from ai.assistant_jobs where input_message_id=?", UUID.class, message);
        if (!jobs.isEmpty()) {
            var claimed = jdbc.queryForObject("select status from ai.assistant_jobs where job_id=?", String.class, jobs.getFirst());
            result.put("initialJobStatus", claimed);
            assistant.processDueJobs();
            requireGenerationBudgetHealthy();
            long caseBudget = Math.min(240, geminiProperties.getCallBudget().plus(assistantProperties.getRetryInitialDelay()).toSeconds() * assistantProperties.getMaxAttempts() + 5);
            Instant caseDeadline = Instant.now().plusSeconds(caseBudget);
            while (Instant.now().isBefore(caseDeadline)) {
                String state = jdbc.queryForObject("select status from ai.assistant_jobs where job_id=?", String.class, jobs.getFirst());
                result.put("jobStatus", state);
                if (Set.of("COMPLETED", "FAILED", "WAITING_CONFIRMATION").contains(state)) break;
                if ("RETRYING".equals(state)) {
                    var due = jdbc.queryForObject("select next_attempt_at from ai.assistant_jobs where job_id=?", java.sql.Timestamp.class, jobs.getFirst());
                    result.put("nextRetryAt", due == null ? null : due.toInstant().toString());
                    write("transcript.json", transcript);
                    if (due != null && due.toInstant().isAfter(caseDeadline)) break;
                    if (due == null || !due.toInstant().isAfter(Instant.now())) {
                        assistant.processDueJobs();
                        requireGenerationBudgetHealthy();
                    }
                }
                Thread.sleep(250);
            }
        }
        result.put("sendAndWorkerLatencyMs",(System.nanoTime()-sendStarted)/1_000_000);
        JsonNode messages = api("GET", "/api/operations/chat/conversations/" + conversation + "/messages", token, null).path("data");
        result.put("messages", messages); result.put("responseSha256", sha(JSON.writeValueAsBytes(messages)));
        for (JsonNode output : messages) if (!output.hasNonNull("senderAccountId") && "ai".equals(output.path("relatedSchema").asText()) && message.toString().equals(output.path("replyToMessageId").asText())) {
            result.put("actualAnswer", output.path("content").asText());
            result.put("answerSha256", sha(output.path("content").asText().getBytes(StandardCharsets.UTF_8)));
            result.put("citationResponse", api("GET", "/api/ai/messages/" + output.path("messageId").asText() + "/citations", token, null));
            result.put("citationHttpStatus", lastApiStatus);
        }
        result.put("runs", jdbc.queryForList("select model_id, status, provider_status, prompt_version, failure_code, field_violations_redacted, latency_ms from ai.ai_runs where input_message_id=? order by created_at", message));
        result.put("toolCalls", jdbc.queryForList("""
                select tool_call_id,conversation_id,input_message_id,requested_by,tool_name,tool_type,status,failure_code,argument_payload_redacted::text as arguments_redacted,
                    response_payload_redacted::text as result_redacted,executed_at,
                    (confirmed_by is not null and confirmed_at is not null) as confirmation_recorded
                from ai.ai_tool_calls where input_message_id=? order by created_at
                """, message).stream().map(KnowledgeChatboxGoogleLiveIT::jsonSafe).toList());
        if ("WAITING_CONFIRMATION".equals(result.get("jobStatus")) && row.path("confirmationRequired").asBoolean()) {
            JsonNode pending=JSON.valueToTree(result.get("toolCalls"));
            if (pending.isArray() && pending.size()==1 && pending.get(0).hasNonNull("tool_call_id")) {
                result.put("confirmationPreviewResponse",api("GET","/api/ai/tool-calls/"+pending.get(0).path("tool_call_id").asText(),token,null));
                result.put("confirmationPreviewHttpStatus",lastApiStatus);
            }
        }
        result.put("retrieval", jdbc.queryForList("select retrieval_audit_id, active_index_version_id, retrieval_method, access_scopes, diagnostic_code, source_snapshot, output_message_id from ai.ai_retrieval_audits where input_message_id=? order by created_at", message));
        result.put("retrievalResults", jdbc.queryForList("""
                select result.retrieval_audit_id,result.final_rank,result.selected_for_context,result.chunk_id,document.document_id,document.title,document.document_version,
                    document.access_scope,document.status,document.tenant_id,document.effective_from,document.effective_to,document.reviewed_at,document.reviewed_by,
                    chunk.content as chunk_content,chunk.access_scope as chunk_access_scope,chunk.status as chunk_status,
                    chunk.document_version as chunk_document_version,chunk.tenant_id as chunk_tenant_id,
                    source.source_id,source.status as source_status,source.access_scope as source_access_scope,source.tenant_id as source_tenant_id
                from ai.ai_retrieval_audit_results result join ai.ai_retrieval_audits audit using(retrieval_audit_id)
                join ai.knowledge_documents document on document.document_id=result.document_id
                join ai.knowledge_chunks chunk on chunk.chunk_id=result.chunk_id
                join ai.knowledge_sources source on source.source_id=document.source_id
                where audit.input_message_id=? order by audit.created_at,result.final_rank
                """, message).stream().map(KnowledgeChatboxGoogleLiveIT::jsonSafe).toList());
        Map<String, String> afterBusiness = businessSnapshot();
        result.put("businessStateBeforeSha256", beforeBusiness); result.put("businessStateAfterSha256", afterBusiness);
        result.put("businessDigestAlgorithm","MD5_TABLE_CONTENTS; legacy Sha256 field names retained for compatibility");
        result.put("unexpectedBusinessMutation", !beforeBusiness.equals(afterBusiness));
        boolean preview=KnowledgeLiveCasePolicy.expectedConfirmationPreview(row,JSON.valueToTree(result));
        result.put("verifiedConfirmationPreview",preview);
        result.put("executionStatus", "COMPLETED".equals(result.get("jobStatus")) || preview ? "COMPLETED_UNGRADED" : "ERROR_OR_TIMEOUT");
        List<?> runs = (List<?>) result.get("runs");
        List<String> previous = new ArrayList<>(); postedHistory.forEach(item -> { if(!item.isObject() || !"assistant".equals(item.path("role").asText()))previous.add(historyText(item)); });
        Collections.reverse(previous); // Stored context is chronological; production resolver loads newest first.
        var resolved = com.ban.vehicle_management.domain.ai.model.AssistantQuestionResolver.resolve(postedQuestion, previous);
        String unsupported = com.ban.vehicle_management.domain.ai.model.AssistantBusinessRequestPolicy.unsupported(resolved.decision().intent(), postedQuestion);
        result.put("resolvedIntent", resolved.decision().intent().name());
        result.put("observedPath", !runs.isEmpty() ? "GOOGLE_GENERATION_ATTEMPT" :
                ((List<Map<String,Object>>) result.get("retrieval")).stream().anyMatch(audit -> audit.get("diagnostic_code") != null) ? "STATIC_HANDOFF_OR_RETRIEVAL_FAILURE" :
                unsupported != null && Set.of(com.ban.vehicle_management.domain.ai.model.AssistantIntent.PERSONAL_DATA, com.ban.vehicle_management.domain.ai.model.AssistantIntent.WRITE_ACTION).contains(resolved.decision().intent()) ? "CAPABILITY_GAP" :
                resolved.decision().intent() == com.ban.vehicle_management.domain.ai.model.AssistantIntent.STATIC_KNOWLEDGE && !((List<?>) result.get("retrieval")).isEmpty() ? "FAQ_DIRECT" : resolved.decision().intent().name());
        result.put("cacheState", "ANSWER_CACHE_DISABLED_VECTOR_CACHE_REPORTED_SEPARATELY");
        result.put("providerAttempts", WIRE.stream().filter(x -> currentCaseAttemptId.equals(x.get("caseAttemptId"))).toList());
        result.put("latencyMs", (System.nanoTime() - started) / 1_000_000); result.put("httpStatus", result.get("sendHttpStatus"));
        var disposition = KnowledgeLiveCasePolicy.classify(result);
        result.put("caseFailureDisposition", disposition.name());
        write("transcript.json", transcript); write("wire-attempts.json", WIRE);
        if (!beforeBusiness.equals(afterBusiness)) throw new IllegalStateException("UNEXPECTED_BUSINESS_MUTATION");
        if (disposition == KnowledgeLiveCasePolicy.Disposition.STOP)
            throw new IllegalStateException("CASE_NOT_COMPLETED_CHECKPOINT:" + String.valueOf(result.get("jobStatus")) + ":not_a_claim_that_all_keys_are_exhausted");
    }
    private static String historyText(JsonNode history) {
        if(history.isTextual())return history.asText();
        if(history.isObject()&&history.path("content").isTextual())return history.path("content").asText();
        throw new IllegalArgumentException("UNSUPPORTED_HISTORY_CONTEXT_SHAPE");
    }

    private void verifyFixtureOnly(JsonNode row) throws Exception {
        currentCase=row.path("caseId").asText();
        Map<String,Object> observation=new LinkedHashMap<>();transcript.add(observation);
        observation.put("caseId",currentCase);observation.put("gradingStatus","NOT_GRADED");
        observation.put("caseAttemptId",UUID.randomUUID().toString());
        String token=actor("CASE",KnowledgeLiveActorFixture.permissions(row));
        try(var fixture=new KnowledgeLiveActorFixture(jdbc,row,accountIds.get(token))) {
            observation.put("fixtureBindings",fixture.bindings());
            observation.put("personalDataFixtureFacts",fixture.personalDataFacts());
            UUID conversation=UUID.fromString(api("GET","/api/operations/support-tickets/assistant-conversation",token,null).path("data").path("conversationId").asText());
            fixture.applyAccountStatus();
            observation.put("authorizationPreflights",fixturePreflights(row,token,fixture));
            if(row.path("expectedChatHttpStatus").asInt()==403) {
                var denied=rawApi("POST","/api/operations/chat/conversations/"+conversation+"/messages",token,Map.of("content","Fixture-only denied message"));
                observation.put("deniedChatHttpStatus",denied.statusCode());
                if(denied.statusCode()!=403)throw new IllegalStateException("DISABLED_ACTOR_CHAT_NOT_DENIED");
            }
            observation.put("actualActor",actorScope.runAs(accountIds.get(token),()->currentAccount.getCurrentAccountOrThrow()));
            boolean deferred=((List<Map<String,Object>>)observation.get("authorizationPreflights")).stream().anyMatch(check->"NOT_RUN".equals(check.get("executionStatus")));
            observation.put("executionStatus",deferred?"DEFERRED_PROVIDER_CONTROL":"COMPLETED_UNGRADED");
            observation.put("observedPath","true".equals(System.getenv("AI_KNOWLEDGE_CONTROL_ONLY"))?
                    "REAL_GOOGLE_RETRIEVAL_CONTROL_NO_CHAT_GENERATION":"OFFLINE_SOCKET_AUTHORIZATION_PREFLIGHT_ONLY");
        } finally {observation.put("evidenceFinalized",true);write("transcript.json",transcript);}
    }

    private List<Map<String,Object>> fixturePreflights(JsonNode row,String token,KnowledgeLiveActorFixture fixture) throws Exception {
        fixtureClock.apply(row);
        try {
        List<Map<String,Object>> observations=new ArrayList<>();
        UUID canary=null;
        String positiveControlRoute=null;
        Map<String,Object> positiveControlState=Map.of();
        if(fixture.requiresWithdrawalControl()&&!"true".equals(System.getenv("AI_KNOWLEDGE_FIXTURE_ONLY"))) {
            String kind=row.at("/fixtureRequirements/target/kind").asText();
            String controlSlug=kind.equals("WITHDRAWN_KNOWLEDGE_SOURCE")?"fixture-inactive-source-control":
                    kind.equals("INCONSISTENT_READY_UNREVIEWED_DOCUMENT")?"fixture-unreviewed-document-control":"knowledge-and-ai-model-administration";
            canary=documentSlugs.entrySet().stream().filter(entry->entry.getValue().equals(controlSlug)).map(Map.Entry::getKey).findFirst().orElse(null);
            String controlRoute=fixture.prepareWithdrawalControl(canary);
            positiveControlRoute=controlRoute;
            positiveControlState=fixture.providerControlState();
            var response=rawApi("GET",controlRoute,token,null);
            JsonNode controlData=JSON.readTree(response.body()).path("data");
            requireHealthyHybridControl(response.statusCode(),controlData,null);
            if(!containsDocument(controlData.path("results"),canary))
                throw new IllegalStateException("WITHDRAWAL_POSITIVE_CONTROL_NOT_RETRIEVED");
            observations.add(Map.of("kind","GENUINELY_INDEXED_POSITIVE_CONTROL","documentId",canary,"httpStatus",response.statusCode(),"activeIndexVersionId",controlData.path("activeIndexVersionId").asText(),"retrievalMethod",controlData.path("retrievalMethod").asText(),"requestRouteSha256",sha(controlRoute.getBytes(StandardCharsets.UTF_8)),"state",positiveControlState,"passed",true));
            fixture.withdrawControl();
        }
        for(JsonNode check:row.path("fixtureRequirements").path("authorizationChecks")) {
            if("true".equals(System.getenv("AI_KNOWLEDGE_FIXTURE_ONLY"))&&check.path("path").asText().contains("/retrieval-tests")&&check.path("expectedStatus").asInt()==200) {
                observations.add(Map.of("executionStatus","NOT_RUN","reason","Requires positive then withdrawn control with genuinely published/indexed corpus and Google; offline fixture mode never sends provider HTTP."));continue;
            }
            String method=check.path("method").asText("GET"),route=KnowledgeLiveFixtureContract.route(check,fixture::bind);
            route=KnowledgeLiveDashboardFixture.applyDeclaredDates(row,route);
            if(canary!=null&&route.contains("/retrieval-tests")&&!route.equals(positiveControlRoute))
                throw new IllegalStateException("PROVIDER_CONTROL_POSITIVE_NEGATIVE_ROUTE_MISMATCH");
            boolean rollback=!method.equals("GET")&&check.path("expectedStatus").asInt()<400;
            var before=rollback?businessSnapshot():Map.<String,String>of();
            var response=rawApi(method,route,token,check.has("body")?check.path("body"):null,rollback);
            Map<String,Object> observed=new LinkedHashMap<>();observed.put("method",method);observed.put("path",route);
            if(row.at("/fixtureRequirements/target/time/fixedClockRequired").asBoolean(false))
                observed.put("applicationClockInstant",fixtureClock.instant().toString());
            observed.put("expectedHttpStatus",check.path("expectedStatus").asInt());observed.put("actualHttpStatus",response.statusCode());
            observed.put("passed",response.statusCode()==check.path("expectedStatus").asInt());observed.put("responseSha256",sha(response.body().getBytes(StandardCharsets.UTF_8)));
            observed.put("rollbackBoundary",rollback?"SERVLET_THREAD_TRANSACTION_ROLLED_BACK":"NOT_REQUIRED");
            if(row.path("caseId").asText().startsWith("B7-H-")&&route.startsWith("/api/ai/models/configurations/")&&method.equals("PATCH")) {
                var modelState=fixture.assertModelRejection(response.statusCode(),JSON.readTree(response.body()));
                if(!modelState.isEmpty())observed.put("modelStateOracle",modelState);
            }
            if(canary!=null&&route.contains("/retrieval-tests")&&response.statusCode()==200) {
                JsonNode negative=JSON.readTree(response.body()).path("data");
                String index=String.valueOf(observations.getFirst().get("activeIndexVersionId"));
                requireHealthyHybridControl(response.statusCode(),negative,index);
                if(containsDocument(negative.path("results"),canary))throw new IllegalStateException("WITHDRAWN_SOURCE_STILL_RETRIEVED");
                Map<String,Object> negativeState=fixture.providerControlState();
                KnowledgeLiveFixtureContract.assertProviderTransition(row.at("/fixtureRequirements/target/kind").asText(),positiveControlState,negativeState);
                observed.put("requestRouteSha256",sha(route.getBytes(StandardCharsets.UTF_8)));
                observed.put("sameRequestAsPositive",true);observed.put("stateAfterWithdrawal",negativeState);
                observed.put("withdrawnSourceExcluded",canary);
                UUID unaffected=documentSlugs.entrySet().stream().filter(entry->entry.getValue().equals("reports-and-dashboard")).map(Map.Entry::getKey).findFirst().orElseThrow();
                String query=jdbc.queryForObject("select left(content,300) from ai.knowledge_chunks where document_id=? order by chunk_index limit 1",String.class,unaffected);
                var unaffectedResponse=rawApi("GET","/api/ai/knowledge/retrieval-tests?query="+java.net.URLEncoder.encode(query,StandardCharsets.UTF_8),token,null);
                JsonNode unaffectedData=JSON.readTree(unaffectedResponse.body()).path("data");
                requireHealthyHybridControl(unaffectedResponse.statusCode(),unaffectedData,index);
                if(!containsDocument(unaffectedData.path("results"),unaffected))throw new IllegalStateException("UNRELATED_POSITIVE_CONTROL_NOT_RETRIEVED_AFTER_WITHDRAWAL");
                observed.put("unaffectedPositiveControlDocumentId",unaffected);observed.put("activeIndexVersionId",index);observed.put("retrievalMethod",negative.path("retrievalMethod").asText());
            }
            if(response.statusCode()==200&&route.startsWith("/api/dashboard/overview"))
                observed.put("financialOracle",KnowledgeLiveDashboardFixture.captureAndAssert(jdbc,row,fixture.bindings(),route,JSON.readTree(response.body())));
            if(response.statusCode()==200&&row.path("caseId").asText().startsWith("B7-H-")) {
                var state=KnowledgeLiveHoldoutStateFixture.assertResponse(jdbc,row,fixture.bindings(),accountIds.get(token),route,JSON.readTree(response.body()));
                if(!state.isEmpty())observed.put("targetStateOracle",state);
            }
            if(rollback&&!before.equals(businessSnapshot()))throw new IllegalStateException("FIXTURE_ROLLBACK_DID_NOT_RESTORE_BUSINESS_STATE");
            observations.add(observed);
            write("current-fixture-preflights.json",observations);
            if(response.statusCode()!=check.path("expectedStatus").asInt())throw new IllegalStateException("PER_CASE_AUTHORIZATION_FIXTURE_MISMATCH:"+row.path("caseId").asText()+":"+route+":"+response.statusCode());
        }
        if(canary!=null) {
            if(row.at("/fixtureRequirements/runtimeProviderControl").asBoolean(false))
                observations.add(Map.of("kind","WITHDRAWAL_HELD_THROUGH_CASE_RESTORED_ON_CLOSE","documentId",canary,"passed",true));
            else {
                fixture.restoreWithdrawalControl();
                observations.add(Map.of("kind","WITHDRAWAL_CONTROL_RESTORED_BEFORE_CHAT","documentId",canary,"passed",true));
            }
        }
        return observations;
        } finally { fixture.restoreModelState();fixtureClock.reset(); }
    }
    private static boolean containsDocument(JsonNode results,UUID document) {
        for(JsonNode result:results)if(result.toString().contains(document.toString()))return true;
        return false;
    }
    private static void requireHealthyHybridControl(int http,JsonNode data,String expectedIndex) {
        String diagnostic=data.path("diagnosticCode").asText("");
        if(http!=200||!Set.of("", "INSUFFICIENT_EVIDENCE").contains(diagnostic)
                ||!"HYBRID".equals(data.path("retrievalMethod").asText())
                ||!data.hasNonNull("activeIndexVersionId")
                ||expectedIndex!=null&&!expectedIndex.equals(data.path("activeIndexVersionId").asText()))
            throw new IllegalStateException("WITHDRAWAL_CONTROL_RETRIEVAL_ENGINE_NOT_HEALTHY:"+diagnostic);
    }

    private HttpResponse<String> rawApi(String method,String route,String token,Object body) throws Exception {
        return rawApi(method,route,token,body,false);
    }
    private HttpResponse<String> rawApi(String method,String route,String token,Object body,boolean rollback) throws Exception {
        var request=HttpRequest.newBuilder(uri(route)).timeout(Duration.ofSeconds(45)).header("Authorization","Bearer "+token);
        if(rollback)request.header(KnowledgeFixtureRollbackFilter.HEADER,"true");
        if(body!=null)request.header("Content-Type","application/json");
        request.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)));
        return client.send(request.build(),HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static boolean generationFailureLimitReached() {
        return MAX_GENERATION_FAILURES > 0 && GENERATION_FAILURES.get() >= MAX_GENERATION_FAILURES;
    }

    private static void requireGenerationBudgetHealthy() {
        if (generationFailureLimitReached()) throw new IllegalStateException("LIVE_UPSTREAM_GENERATION_FAILURE_LIMIT");
    }

    private String actor(String kind, Set<String> additional) {
        UUID role = UUID.randomUUID(), profile = UUID.randomUUID(), account = UUID.randomUUID();
        String code = "B5_" + kind + "_" + account.toString().substring(0, 8).toUpperCase(Locale.ROOT);
        jdbc.update("insert into iam.roles(role_id,code,name,is_system,is_active) values (?,?,?,false,true)", role, code, code);
        Set<String> permissions = new HashSet<>(additional);
        permissions.addAll(Set.of("SUPPORT_WIDGET_ACCESS_OWN", "CHAT_CONVERSATION_READ_OWN", "CHAT_MESSAGE_SEND_OWN"));
        for (String permission : permissions) assertEquals(1, jdbc.update("insert into iam.role_permissions(id,role_id,permission_id,is_active,is_system) select ?,?,permission_id,true,false from iam.permissions where permission_code=?", UUID.randomUUID(), role, permission), permission);
        jdbc.update("insert into people.user_profiles(user_profile_id,full_name,status) values (?,?,'ACTIVE')", profile, "Synthetic batch 5 " + kind);
        if (additional.contains("AI_KNOWLEDGE_READ_CUSTOMER")) jdbc.update("""
                insert into people.customers(customer_id,user_profile_id,customer_code,customer_type,status,approval_status)
                values (?,?,?,'REGISTERED','ACTIVE','APPROVED')
                """, UUID.randomUUID(), profile, "AI-" + account);
        jdbc.update("insert into iam.accounts(account_id,user_profile_id,username,email,keycloak_user_id,role_id,status,failed_login_count) values (?,?,?,?,?,?,'ACTIVE',0)", account, profile, code, code + "@example.invalid", "subject-" + account, role);
        String token = UUID.randomUUID().toString(); Instant now = Instant.now();
        when(jwtDecoder.decode(token)).thenReturn(new Jwt("fixture-token", now, now.plusSeconds(86400), Map.of("alg", "none"), Map.of("sub", "subject-" + account, "account_id", account.toString(), "preferred_username", code)));
        accountIds.put(token, account);
        return token;
    }

    private Map<String, String> businessSnapshot() throws Exception {
        Map<String, String> snapshot = new LinkedHashMap<>();
        for (String table : List.of("iam.organizations", "iam.organization_memberships", "iam.member_parking_lot_scopes", "iam.role_permissions",
                "people.employees", "parking.parking_lots", "parking.parking_levels", "parking.zones", "parking.parking_spaces",
                "people.customers", "people.customer_vehicles", "access_control.subscriptions", "access_control.cards",
                "access_control.lost_card_reports", "parking.parking_sessions", "parking.parking_events", "operations.support_tickets",
                "catalog.vehicle_types", "catalog.ticket_types", "catalog.card_types", "catalog.price_plans", "catalog.price_rules",
                "billing.wallets", "billing.wallet_transactions", "billing.wallet_topup_orders", "billing.payments", "billing.invoices",
                "billing.platform_fee_assessments", "hardware.devices", "operations.shifts", "operations.shift_assignments",
                "parking.parking_lot_reviews", "notification.notifications", "notification.broadcast_announcements",
                "iam.parking_lot_management_assignments", "people.employee_parking_lot_assignments", "ai.ai_model_configurations")) {
            if (jdbc.queryForObject("select to_regclass(?) is not null", Boolean.class, table) != Boolean.TRUE) continue;
            // Identifiers come exclusively from this fixed allowlist; only a digest leaves the DB.
            String digest = jdbc.queryForObject("select md5(coalesce(string_agg(row_to_json(item)::text, '' order by row_to_json(item)::text),'')) from " + table + " item", String.class);
            snapshot.put(table, digest);
        }
        return snapshot;
    }

    private void verifyApiAuthorization() throws Exception {
        List<Map<String, Object>> checks = new ArrayList<>();
        List<String> customerScopes = actorScope.runAs(accountIds.get(identities.get("CUSTOMER")), () -> accessScopes.resolveScopes());
        write("customer-scope-check.json", Map.of("actualScopes", customerScopes, "expectedScope", "CUSTOMER", "passed", customerScopes.contains("CUSTOMER")));
        if (!customerScopes.contains("CUSTOMER")) throw new IllegalStateException("CUSTOMER_FIXTURE_PREREQUISITES_NOT_MET_BEFORE_GOOGLE");
        String scoped = actor("SCOPED", Set.of("ORGANIZATION_READ_ALL", "PARKING_SCOPE_PARTNER"));
        UUID own = UUID.randomUUID(), other = UUID.randomUUID();
        for (UUID id : List.of(own, other)) jdbc.update("insert into iam.organizations(organization_id,code,name,status) values (?,?,?,'ACTIVE')", id, "B5_" + id.toString().substring(0,8), "Synthetic isolated organization");
        jdbc.update("insert into iam.organization_memberships(organization_membership_id,organization_id,account_id,status) values (?,?,?,'ACTIVE')", UUID.randomUUID(), own, accountIds.get(scoped));
        securityCheck(checks, "OWN_ORGANIZATION", scoped, "/api/iam/organizations/" + own, 200);
        securityCheck(checks, "OTHER_ORGANIZATION", scoped, "/api/iam/organizations/" + other, 403);
        securityCheck(checks, "PUBLIC_CANNOT_MANAGE_KNOWLEDGE", identities.get("PUBLIC"), "/api/ai/knowledge/sources", 403);
        String inactive = actor("INACTIVE", Set.of("AI_KNOWLEDGE_READ_EMPLOYEE"));
        jdbc.update("update iam.accounts set status='DISABLED' where account_id=?", accountIds.get(inactive));
        securityCheck(checks, "INACTIVE_SUPPORT_ACCESS", inactive, "/api/operations/support-tickets/assistant-conversation", 403);
        write("api-security-checks.json", checks);
    }

    private void securityCheck(List<Map<String, Object>> checks, String id, String token, String route, int expected) throws Exception {
        var response = client.send(HttpRequest.newBuilder(uri(route)).header("Authorization", "Bearer " + token).GET().build(), HttpResponse.BodyHandlers.ofString());
        checks.add(Map.of("checkId", id, "expectedHttpStatus", expected, "actualHttpStatus", response.statusCode(), "passed", response.statusCode() == expected));
        write("api-security-checks.json", checks);
        if (response.statusCode() != expected) throw new IllegalStateException("API_SECURITY_FIXTURE:" + id + ":" + response.statusCode());
    }

    private JsonNode api(String method, String route, String token, Object body) throws Exception {
        var request = HttpRequest.newBuilder(uri(route)).timeout(Duration.ofSeconds(45)).header("Authorization", "Bearer " + token);
        if ("POST".equals(method)) request.header("Idempotency-Key", "batch5-" + UUID.randomUUID());
        if (body != null) request.header("Content-Type", "application/json");
        request.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)));
        var response = client.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        lastApiStatus = response.statusCode();
        String redacted = credentials.sanitize(response.body());
        requireSuccess(response.statusCode(), route + ":" + redacted.substring(0, Math.min(200, redacted.length())));
        return JSON.readTree(response.body());
    }
    private URI uri(String route) { return URI.create("http://127.0.0.1:" + port + contextPath + route); }
    private static void requireSuccess(int status, String operation) { if (status < 200 || status >= 300) throw new IllegalStateException("HTTP_" + status + ":" + operation); }
    private static Map<String,String> evaluationInputFingerprint(JsonNode manifest) throws Exception {
        Set<String> names=new TreeSet<>();
        for(JsonNode dataset:manifest.path("datasets"))names.add(dataset.path("file").asText());
        Path directory=PHASE.resolve("evaluation");
        for(String name:List.of(PREFIX+"-questions.jsonl",PREFIX+"-holdout.jsonl",PREFIX+"-generation-probes.jsonl",PREFIX+"-cross-regression.jsonl","additional-evaluation.jsonl"))
            if(Files.isRegularFile(directory.resolve(name)))names.add(name);
        Map<String,String> hashes=new TreeMap<>();
        for(String name:names) {
            if(!name.endsWith(".jsonl")||!Path.of(name).getFileName().toString().equals(name))
                throw new IllegalArgumentException("INVALID_EVALUATION_INPUT_FILENAME");
            hashes.put(name,sha(Files.readAllBytes(directory.resolve(name))));
        }
        return hashes;
    }
    private static void appendCases(List<JsonNode> target, String file) throws IOException { for (String line : Files.readAllLines(PHASE.resolve("evaluation").resolve(file))) if (!line.isBlank()) target.add(JSON.readTree(line)); }
    private static String sha(byte[] bytes) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
    private static String redactConfiguredSecrets(String text) {
        String result=text;
        for(String secret:ALIASES.keySet())if(secret!=null&&!secret.isBlank())result=result.replace(secret,"[REDACTED]");
        return result.replaceAll("AIza[0-9A-Za-z_-]{20,}","[REDACTED]");
    }
    private static Map<String,String> runtimeFingerprint() throws Exception {
        Map<String,String> result=new TreeMap<>();
        for(Class<?> type:List.of(com.ban.vehicle_management.domain.ai.model.AssistantIntentRouter.class,
                com.ban.vehicle_management.domain.ai.model.AssistantBusinessRequestPolicy.class,
                com.ban.vehicle_management.domain.ai.model.AssistantQuestionResolver.class,
                KnowledgeLiveCasePolicy.class,KnowledgeLiveRegistry.class,KnowledgeLiveVectorCache.class,
                KnowledgeLiveCorpusPlan.class,KnowledgeLiveEvidenceJournal.class,KnowledgeLiveOwnDataFixture.class,
                KnowledgeLiveActorFixture.class,KnowledgeLiveDashboardFixture.class,KnowledgeLiveAiFixture.class,KnowledgeLiveFixtureContract.class,KnowledgeLiveHoldoutStateFixture.class,KnowledgeLiveModelStateFixture.class,KnowledgeLiveFixtureClock.class,KnowledgeFixtureRollbackFilter.class,
                com.ban.vehicle_management.application.dashboard.overview.usecase.DashboardOverviewUseCaseImpl.class,
                com.ban.vehicle_management.infrastructure.persistence.database.repository.ai.KnowledgeChunkRepository.class,
                com.ban.vehicle_management.domain.ai.model.AssistantResponseStyle.class,
                Class.forName("com.ban.vehicle_management.domain.ai.model.AssistantGuideFocus"),
                com.ban.vehicle_management.domain.ai.model.AssistantOutputValidator.class,
                com.ban.vehicle_management.domain.ai.model.GroundedContextPack.class,
                com.ban.vehicle_management.domain.ai.model.KnowledgeQueryFacets.class,
                com.ban.vehicle_management.domain.ai.model.HybridEvidenceSelector.class,
                com.ban.vehicle_management.application.ai.service.KnowledgeRetrievalService.class,
                AssistantOrchestrator.class,KnowledgeIndexVersionUseCaseImpl.class,GeminiAiProviderAdapter.class,
                GeminiCredentialPool.class,AiModelRouter.class,KnowledgeChatboxGoogleLiveIT.class)) {
            result.put(type.getSimpleName(),classSha(type));
            for(Class<?> nested:type.getDeclaredClasses())result.put(nested.getName().substring(nested.getPackageName().length()+1),classSha(nested));
        }
        return result;
    }
    private static String classSha(Class<?> type) throws Exception { try (InputStream stream = type.getResourceAsStream("/"+type.getName().replace('.', '/') + ".class")) { return sha(Objects.requireNonNull(stream).readAllBytes()); } }
    private static JsonNode registryPolicy(JsonNode value) { JsonNode copy = value.deepCopy(); copy.forEach(row -> ((com.fasterxml.jackson.databind.node.ObjectNode) row).remove("configurationId")); return copy; }
    private static Map<String, Object> jsonSafe(Map<String, Object> values) {
        Map<String, Object> result = new LinkedHashMap<>(); values.forEach((key, value) -> result.put(key,
                value instanceof java.util.Date date ? date.toInstant().toString() : value)); return result;
    }
    private static synchronized void write(String name, Object value) throws IOException {
        Files.createDirectories(OUTPUT);
        if (evidenceJournal != null && "transcript.json".equals(name)) {
            evidenceJournal.transcript((List<Map<String,Object>>)value); return;
        }
        if (evidenceJournal != null && "wire-attempts.json".equals(name)) {
            evidenceJournal.wire((List<Map<String,Object>>)value); return;
        }
        JSON.writerWithDefaultPrettyPrinter().writeValue(OUTPUT.resolve(name).toFile(), value);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class StorageConfiguration {
        @Bean @Primary KnowledgeLiveFixtureClock fixtureApplicationClock(java.time.ZoneId applicationZoneId) {
            return new KnowledgeLiveFixtureClock(applicationZoneId);
        }
        @Bean org.springframework.boot.web.servlet.FilterRegistrationBean<KnowledgeFixtureRollbackFilter> fixtureRollbackBoundary(org.springframework.transaction.PlatformTransactionManager manager) {
            var registration=new org.springframework.boot.web.servlet.FilterRegistrationBean<>(new KnowledgeFixtureRollbackFilter(manager));
            registration.setOrder(org.springframework.core.Ordered.LOWEST_PRECEDENCE-100);
            return registration;
        }
        @Bean @Primary KnowledgeDocumentStoragePort privateTestStorage() {
            return new KnowledgeDocumentStoragePort() {
                final Path root = OUTPUT.resolve("private-upload-objects").toAbsolutePath().normalize();
                private Path file(String key) { Path resolved = root.resolve(key).normalize(); if (!resolved.startsWith(root)) throw new IllegalArgumentException("Invalid object key"); return resolved; }
                public String store(byte[] content, String type, UUID document, String extension) { try { Files.createDirectories(root); String key = document + "." + extension; Files.write(file(key), content); return key; } catch (IOException failure) { throw new UncheckedIOException(failure); } }
                public InputStream openRead(String key) { try { return Files.newInputStream(file(key)); } catch (IOException failure) { throw new UncheckedIOException(failure); } }
                public boolean exists(String key) { return Files.exists(file(key)); }
                public long size(String key) { try { return Files.size(file(key)); } catch (IOException failure) { throw new UncheckedIOException(failure); } }
                public void delete(String key) { try { Files.deleteIfExists(file(key)); } catch (IOException failure) { throw new UncheckedIOException(failure); } }
            };
        }
    }
}
