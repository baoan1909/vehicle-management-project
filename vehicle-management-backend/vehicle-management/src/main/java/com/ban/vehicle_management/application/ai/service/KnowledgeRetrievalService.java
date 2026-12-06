package com.ban.vehicle_management.application.ai.service;

import com.ban.vehicle_management.application.ai.port.in.KnowledgeRetrievalPortIn;
import com.ban.vehicle_management.application.ai.port.out.AiModelConfigurationPortOut;
import com.ban.vehicle_management.application.ai.port.out.KnowledgeIndexVersionPortOut;
import com.ban.vehicle_management.application.ai.port.out.KnowledgeRetrievalAuditPortOut;
import com.ban.vehicle_management.application.ai.port.out.KnowledgeRetrievalCachePortOut;
import com.ban.vehicle_management.application.ai.port.out.KnowledgeRetrievalPortOut;
import com.ban.vehicle_management.application.ai.cache.model.CachedHybridRow;
import com.ban.vehicle_management.application.ai.cache.model.CachedRetrievalPayload;
import com.ban.vehicle_management.application.ai.mapper.AiCacheMapper;
import com.ban.vehicle_management.infrastructure.cache.AiCacheKeyFactory;
import com.ban.vehicle_management.domain.ai.model.AiModelConfiguration;
import com.ban.vehicle_management.domain.ai.model.EmbeddingRequest;
import com.ban.vehicle_management.domain.ai.model.EmbeddingResult;
import com.ban.vehicle_management.domain.ai.model.GroundedConfidenceCalculator;
import com.ban.vehicle_management.domain.ai.model.HybridSearchRow;
import com.ban.vehicle_management.domain.ai.model.KnowledgeIndexVersion;
import com.ban.vehicle_management.domain.ai.model.KnowledgeRetrievalResult;
import com.ban.vehicle_management.domain.ai.model.KnowledgeRetrievalContext;
import com.ban.vehicle_management.domain.ai.model.KnowledgeSearchResult;
import com.ban.vehicle_management.domain.ai.model.RetrievalAudit;
import com.ban.vehicle_management.domain.ai.model.VietnameseQueryNormalizer;
import com.ban.vehicle_management.shared.enumeration.ai.AiUseCase;
import com.ban.vehicle_management.shared.enumeration.ai.AiModelStatus;
import com.ban.vehicle_management.shared.enumeration.ai.KnowledgeAccessScope;
import com.ban.vehicle_management.shared.exception.BadRequestException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Knowledge retrieval entry point used by the assistant RAG tool and by the admin
 * retrieval-test screen.
 *
 * <p>Flow: normalize query → resolve authenticated access context → resolve ACTIVE
 * index → embed query → single-statement hybrid search (vector + lexical, weighted
 * RRF, per-document cap) → grounded confidence → evidence threshold → audit.</p>
 *
 * <p>A null tenant is deliberately restricted to global chunks. A non-null
 * tenant may see global chunks plus chunks owned by that exact tenant, provided
 * TENANT_PRIVATE is present in the server-resolved scope allowlist.</p>
 */
@Service
public class KnowledgeRetrievalService implements KnowledgeRetrievalPortIn {
    private static final com.ban.vehicle_management.application.ai.mapper.AiValueMapper GENERATED_VALUES =
            org.mapstruct.factory.Mappers.getMapper(com.ban.vehicle_management.application.ai.mapper.AiValueMapper.class);

    public static boolean isInfrastructureFailure(KnowledgeRetrievalResult result) {
        return result != null && (DIAG_EMBEDDING_FAILED.equals(result.diagnosticCode())
                || DIAG_RETRIEVAL_FAILED.equals(result.diagnosticCode())
                || DIAG_INDEX_CONFIG_INVALID.equals(result.diagnosticCode()));
    }


    public static final String DIAG_FEATURE_DISABLED = "FEATURE_DISABLED";
    public static final String DIAG_NO_ACTIVE_KNOWLEDGE_INDEX = "NO_ACTIVE_KNOWLEDGE_INDEX";
    public static final String DIAG_INDEX_CONFIG_INVALID = "INDEX_CONFIG_INVALID";
    public static final String DIAG_EMBEDDING_FAILED = "EMBEDDING_FAILED";
    public static final String DIAG_RETRIEVAL_FAILED = "RETRIEVAL_FAILED";
    public static final String DIAG_INSUFFICIENT_EVIDENCE = "INSUFFICIENT_EVIDENCE";

    @org.springframework.beans.factory.annotation.Autowired
    private CommonKnowledgeService commonKnowledge;
    @org.springframework.beans.factory.annotation.Value("${app.ai.common-faq.enabled:true}")
    private boolean commonFaqEnabled = true;

    private static final Logger log = LoggerFactory.getLogger(KnowledgeRetrievalService.class);

    private final KnowledgeRetrievalPortOut retrievalPortOut;
    private final KnowledgeIndexVersionPortOut indexVersionPortOut;
    private final AiModelConfigurationPortOut configurationPortOut;
    private final KnowledgeRetrievalAuditPortOut auditPortOut;
    private final EmbeddingService embeddingService;
    private final EmbeddingPromptFormatter promptFormatter;
    private final PiiRedactionService piiRedactionService;
    private final EmbeddingProperties properties;
    private final RetrievalProperties retrievalProperties;
    private final KnowledgeAccessContextResolver accessContextResolver;
    private final ResolveQueryEmbeddingService queryEmbeddingService;
    private final KnowledgeRetrievalCachePortOut retrievalCache;
    private final AiCacheKeyFactory cacheKeyFactory;
    private final SensitiveQueryGuard sensitiveGuard;
    private final AiCacheProperties cacheProperties;
    private final AiCacheMapper cacheMapper;

    public KnowledgeRetrievalService(
            KnowledgeRetrievalPortOut retrievalPortOut,
            KnowledgeIndexVersionPortOut indexVersionPortOut,
            AiModelConfigurationPortOut configurationPortOut,
            KnowledgeRetrievalAuditPortOut auditPortOut,
            EmbeddingService embeddingService,
            EmbeddingPromptFormatter promptFormatter,
            PiiRedactionService piiRedactionService,
            EmbeddingProperties properties,
            RetrievalProperties retrievalProperties,
            KnowledgeAccessContextResolver accessContextResolver
    ) {
        this(retrievalPortOut, indexVersionPortOut, configurationPortOut, auditPortOut,
                embeddingService, promptFormatter, piiRedactionService, properties,
                retrievalProperties, accessContextResolver, null, null, null, null, null, null);
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public KnowledgeRetrievalService(
            KnowledgeRetrievalPortOut retrievalPortOut,
            KnowledgeIndexVersionPortOut indexVersionPortOut,
            AiModelConfigurationPortOut configurationPortOut,
            KnowledgeRetrievalAuditPortOut auditPortOut,
            EmbeddingService embeddingService,
            EmbeddingPromptFormatter promptFormatter,
            PiiRedactionService piiRedactionService,
            EmbeddingProperties properties,
            RetrievalProperties retrievalProperties,
            KnowledgeAccessContextResolver accessContextResolver,
            ResolveQueryEmbeddingService queryEmbeddingService,
            KnowledgeRetrievalCachePortOut retrievalCache,
            AiCacheKeyFactory cacheKeyFactory,
            SensitiveQueryGuard sensitiveGuard,
            AiCacheProperties cacheProperties,
            AiCacheMapper cacheMapper
    ) {
        this.retrievalPortOut = retrievalPortOut;
        this.indexVersionPortOut = indexVersionPortOut;
        this.configurationPortOut = configurationPortOut;
        this.auditPortOut = auditPortOut;
        this.embeddingService = embeddingService;
        this.promptFormatter = promptFormatter;
        this.piiRedactionService = piiRedactionService;
        this.properties = properties;
        this.retrievalProperties = retrievalProperties;
        this.accessContextResolver = accessContextResolver;
        this.queryEmbeddingService = queryEmbeddingService;
        this.retrievalCache = retrievalCache;
        this.cacheKeyFactory = cacheKeyFactory;
        this.sensitiveGuard = sensitiveGuard;
        this.cacheProperties = cacheProperties;
        this.cacheMapper = cacheMapper;
    }

    @Override
    public KnowledgeRetrievalResult searchForCurrentUser(String query, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        return search(KnowledgeRetrievalContext.global(), query, accessContextResolver.resolveScopes(), safeLimit);
    }

    public KnowledgeRetrievalResult search(
            KnowledgeRetrievalContext retrievalContext,
            String query,
            List<String> accessScopes,
            int limit) {
        Instant startedAt = Instant.now();
        KnowledgeRetrievalContext context = retrievalContext == null
                ? KnowledgeRetrievalContext.global()
                : retrievalContext;
        if (query == null || query.isBlank()) {
            return auditedEmpty(context, null, query, accessScopes, limit, startedAt, DIAG_FEATURE_DISABLED);
        }
        List<String> scopes = accessScopes == null ? List.of() : List.copyOf(accessScopes);
        if (scopes.contains(KnowledgeAccessScope.TENANT_PRIVATE.name()) && context.tenantId() == null) {
            throw new BadRequestException("TENANT_CONTEXT_REQUIRED");
        }
        String redactedQuery = piiRedactionService.redact(query).value();
        VietnameseQueryNormalizer.NormalizedQuery normalized;
        try {
            normalized = VietnameseQueryNormalizer.normalize(redactedQuery);
        } catch (IllegalArgumentException exception) {
            return auditedEmpty(context, null, redactedQuery, scopes, limit, startedAt, DIAG_FEATURE_DISABLED);
        }
        if (commonFaqEnabled && commonKnowledge != null) {
            try {
                var common = commonKnowledge.lookup(context, redactedQuery, scopes);
                if (common.isPresent()) {
                    var resolution = common.get();
                    String method = resolution.conflict() ? "COMMON_CONFLICT" : CommonKnowledgeService.METHOD;
                    String diagnostic = resolution.conflict() ? "COMMON_ANSWER_CONFLICT" : null;
                    var source = resolution.source();
                    List<HybridSearchRow> rows = source == null ? List.of() : List.of(new HybridSearchRow(
                            source.documentId(),source.chunkId(),source.title(),source.content(),source.summary(),
                            source.sourcePage(),source.sourceSection(),null,1,null,source.score(),null,1));
                    var audit = persistAudit(context, redactedQuery, normalized.normalized(), null, scopes,
                            rows, rows.size(), limit, source == null ? 0.0 : 1.0, diagnostic, startedAt, method, resolution.snapshot());
                    return new KnowledgeRetrievalResult(diagnostic,null,source == null ? List.of() : List.of(source.evidence()),
                            audit.retrievalAuditId(),source == null ? BigDecimal.ZERO : BigDecimal.ONE,source != null,
                            normalized.normalized(),CommonKnowledgeService.POLICY,method,resolution.snapshot(),resolution.answer());
                }
            } catch (RuntimeException exception) {
                log.warn("Reviewed FAQ retrieval unavailable error={}", exception.getClass().getSimpleName());
                return auditedEmpty(context,null,redactedQuery,scopes,limit,startedAt,DIAG_RETRIEVAL_FAILED);
            }
        }
        if (!properties.isEnabled()) return auditedEmpty(context,null,redactedQuery,scopes,limit,startedAt,DIAG_FEATURE_DISABLED);
        KnowledgeIndexVersion active = indexVersionPortOut.findActive().orElse(null);
        if (active == null) {
            return auditedEmpty(context, null, redactedQuery, scopes, limit, startedAt,
                    DIAG_NO_ACTIVE_KNOWLEDGE_INDEX);
        }
        AiModelConfiguration configuration = findUsableEmbeddingConfiguration(active);
        if (configuration == null || !promptFormatter.supports(active.getEmbeddingPromptVersion())) {
            return auditedEmpty(context, active.getIndexVersionId(), redactedQuery, scopes, limit,
                    startedAt, DIAG_INDEX_CONFIG_INVALID);
        }
        EmbeddingResult result;
        try {
            String formatted = promptFormatter.formatQuery(active.getEmbeddingPromptVersion(), redactedQuery);
            int effectiveTopKForKey = Math.min(Math.max(1, limit), retrievalProperties.getFinalTopK());
            // Retrieval cache first: key carries index/checksum/policy/scope/tenant/topK/query.
            CachedRetrievalPayload cachedHit = readRetrievalCache(
                    context, active, scopes, normalized.normalized(), effectiveTopKForKey);
            if (cachedHit != null) {
                KnowledgeRetrievalResult materialized = materializeCachedHit(context, redactedQuery, normalized.normalized(),
                        active, scopes, cachedHit, effectiveTopKForKey, startedAt);
                if (materialized != null) return materialized;
            }
            if (queryEmbeddingService != null) {
                result = queryEmbeddingService.embedQuery(formatted, redactedQuery, configuration,
                        active.getDimension(), active.getEmbeddingPromptVersion());
            } else {
                result = embeddingService.embed(new EmbeddingRequest(formatted, null), configuration);
            }
            if (!result.isSuccess() || result.getVector() == null
                    || result.getVector().dimension() != active.getDimension()) {
                return auditedEmpty(context, active.getIndexVersionId(), redactedQuery, scopes, limit,
                        startedAt, DIAG_EMBEDDING_FAILED);
            }
        } catch (Exception exception) {
            log.warn("Query embedding failed", exception);
            return auditedEmpty(context, active.getIndexVersionId(), redactedQuery, scopes, limit,
                    startedAt, DIAG_EMBEDDING_FAILED);
        }
        try {
            int effectiveTopK = Math.min(Math.max(1, limit), retrievalProperties.getFinalTopK());
            List<String> facets=com.ban.vehicle_management.domain.ai.model.KnowledgeQueryFacets.plan(redactedQuery);
            int candidateLimit=facets.isEmpty()?effectiveTopK:Math.min(50,Math.max(effectiveTopK,Math.max(retrievalProperties.getVectorCandidateLimit(),retrievalProperties.getLexicalCandidateLimit())));
            int candidatePerDocument=facets.isEmpty()?retrievalProperties.getMaxChunksPerDocument():2*Math.max(1,Math.min(6,retrievalProperties.getMaxChunksPerDocument()));
            List<HybridSearchRow> originalRows = retrievalPortOut.hybridSearch(
                    context.tenantId(),
                    active.getIndexVersionId(),
                    result.getVector(),
                    VietnameseQueryNormalizer.forLexicalSearch(redactedQuery),
                    scopes,
                    retrievalProperties.getVectorCandidateLimit(),
                    retrievalProperties.getLexicalCandidateLimit(),
                    retrievalProperties.getMinimumVectorScore(),
                    retrievalProperties.getMinimumLexicalScore(),
                    retrievalProperties.getRrfRankConstant(),
                    retrievalProperties.getWeightVector(),
                    retrievalProperties.getWeightLexical(),
                    candidatePerDocument,
                    candidateLimit);
            List<HybridSearchRow> candidates=new java.util.ArrayList<>(originalRows);
            for(String facet:facets)candidates.addAll(retrievalPortOut.hybridSearch(
                    context.tenantId(),active.getIndexVersionId(),result.getVector(),facet,scopes,
                    retrievalProperties.getVectorCandidateLimit(),retrievalProperties.getLexicalCandidateLimit(),
                    retrievalProperties.getMinimumVectorScore(),retrievalProperties.getMinimumLexicalScore(),
                    retrievalProperties.getRrfRankConstant(),retrievalProperties.getWeightVector(),retrievalProperties.getWeightLexical(),
                    candidatePerDocument,candidateLimit));
            List<HybridSearchRow> rows=facets.isEmpty()?originalRows:com.ban.vehicle_management.domain.ai.model.HybridEvidenceSelector.select(
                    redactedQuery,facets,candidates,effectiveTopK,retrievalProperties.getMaxChunksPerDocument());
            List<KnowledgeSearchResult> fused = rows.stream()
                    .map(row -> new KnowledgeSearchResult(
                            row.documentId(), row.chunkId(), row.title(), row.content(), row.summary(),
                            row.sourcePage(), row.sourceSection(), row.fusedScore()))
                    .toList();
            double confidence = groundedConfidence(rows, fused.size());
            boolean sufficient = !fused.isEmpty()
                    && GroundedConfidenceCalculator.decide(confidence,
                            retrievalProperties.getGroundedConfidenceThreshold(),
                            retrievalProperties.getCautionConfidenceThreshold())
                    != GroundedConfidenceCalculator.EvidenceDecision.INSUFFICIENT;
            String diagnostic = sufficient ? null : DIAG_INSUFFICIENT_EVIDENCE;
            String snapshot=facets.isEmpty()?null:"{\"strategy\":\"bounded-facets\",\"facets\":[\""+String.join("\",\"",facets)+"\"],\"candidateCount\":"+candidates.stream().map(HybridSearchRow::chunkId).distinct().count()+"}";
            RetrievalAudit audit = persistAudit(context, redactedQuery, normalized.normalized(),
                    active.getIndexVersionId(), scopes,facets.isEmpty()?rows:com.ban.vehicle_management.domain.ai.model.HybridEvidenceSelector.auditRows(rows,candidates), fused.size(), effectiveTopK,
                    confidence, diagnostic, startedAt,"HYBRID",snapshot);
            writeRetrievalCache(context, active, scopes, normalized.normalized(), effectiveTopK,
                    rows, confidence, sufficient, diagnostic);
            return new KnowledgeRetrievalResult(diagnostic, active.getIndexVersionId(), fused,
                    audit.retrievalAuditId(),
                    BigDecimal.valueOf(confidence).setScale(3, RoundingMode.HALF_UP),
                    sufficient, normalized.normalized(), retrievalProperties.getPolicyVersion());
        } catch (Exception exception) {
            log.warn("Hybrid retrieval failed", exception);
            return auditedEmpty(context, active.getIndexVersionId(), redactedQuery, scopes, limit,
                    startedAt, DIAG_RETRIEVAL_FAILED);
        }
    }

    private double groundedConfidence(List<HybridSearchRow> rows, int finalCount) {
        if (rows.isEmpty()) {
            return 0.0;
        }
        double topVector = rows.stream()
                .filter(row -> row.vectorScore() != null)
                .mapToDouble(row -> row.vectorScore().doubleValue())
                .max().orElse(0.0);
        double topLexical = rows.stream()
                .filter(row -> row.lexicalScore() != null)
                .mapToDouble(row -> Math.min(1.0, row.lexicalScore().doubleValue()))
                .max().orElse(0.0);
        long both = rows.stream()
                .filter(row -> row.vectorRank() != null && row.lexicalRank() != null)
                .count();
        double agreement = (double) both / (double) rows.size();
        long traceable = rows.stream().filter(row -> row.documentId() != null && row.chunkId() != null)
                .map(HybridSearchRow::chunkId).distinct().count();
        // topK is a maximum, not a requirement to fill the context with five chunks.
        // Citation coverage measures traceable returned evidence; citation count has
        // its own independent signal in the confidence calculator.
        double coverage = Math.min(1.0, (double) traceable / Math.max(1, finalCount));
        return GroundedConfidenceCalculator.confidence(new GroundedConfidenceCalculator.EvidenceSignals(
                topVector, topLexical, agreement, coverage, 1.0, true, (int) traceable));
    }

    private KnowledgeRetrievalResult auditedEmpty(
            KnowledgeRetrievalContext context, UUID activeIndexVersionId, String rawQuery,
            List<String> scopes, int limit, Instant startedAt, String diagnostic) {
        List<String> safeScopes = scopes == null ? List.of() : List.copyOf(scopes);
        String normalizedQuery = null;
        if (rawQuery != null && !rawQuery.isBlank()) {
            try {
                normalizedQuery = VietnameseQueryNormalizer.normalize(rawQuery).normalized();
            } catch (IllegalArgumentException ignored) {
                normalizedQuery = null;
            }
        }
        RetrievalAudit audit = persistAudit(context, rawQuery, normalizedQuery,
                activeIndexVersionId, safeScopes, List.of(), 0, limit, 0.0, diagnostic, startedAt);
        return new KnowledgeRetrievalResult(diagnostic, activeIndexVersionId, List.of(),
                audit.retrievalAuditId(), BigDecimal.ZERO, false, normalizedQuery,
                retrievalProperties.getPolicyVersion());
    }

    public boolean verifyCommonEvidence(KnowledgeRetrievalContext context, List<String> scopes, KnowledgeRetrievalResult result) {
        return !result.isCommonFaq() || (commonKnowledge != null && commonKnowledge.verify(context, scopes, result));
    }

    private RetrievalAudit persistAudit(KnowledgeRetrievalContext context, String rawQuery, String normalizedQuery,
            UUID index, List<String> scopes, List<HybridSearchRow> rows, int count, int limit, double confidence,
            String diagnostic, Instant started) {
        return persistAudit(context,rawQuery,normalizedQuery,index,scopes,rows,count,limit,confidence,diagnostic,started,"HYBRID",null);
    }

    private RetrievalAudit persistAudit(
            KnowledgeRetrievalContext context,
            String rawQuery, String normalizedQuery, UUID activeIndexVersionId, List<String> scopes,
            List<HybridSearchRow> rows, int finalCount, int limit, double confidence,
            String diagnostic, Instant startedAt, String retrievalMethod, String sourceSnapshot) {
        Instant now = Instant.now();
        String redacted = "";
        try {
            redacted = piiRedactionService.redact(rawQuery == null ? "" : rawQuery).value();
        } catch (Exception ignored) {
            redacted = "";
        }
        List<RetrievalAudit.RetrievalAuditResult> results = rows.stream()
                .map(row -> new RetrievalAudit.RetrievalAuditResult(
                        row.documentId(), row.chunkId(), row.vectorRank(), row.lexicalRank(),
                        row.vectorScore(), row.lexicalScore(), row.fusedScore(), row.finalRank(), false))
                .toList();
        RetrievalAudit audit = new RetrievalAudit(
                UUID.randomUUID(), context.runId(), context.conversationId(), context.inputMessageId(), null,
                context.requestedBy(), context.tenantId(),
                redacted.length() > 2000 ? redacted.substring(0, 2000) : redacted,
                normalizedQuery == null ? null : sha256Hex(normalizedQuery),
                activeIndexVersionId, retrievalProperties.getPolicyVersion(),
                retrievalProperties.getThresholdVersion(),
                String.join(",", scopes),
                (int) rows.stream().filter(row -> row.vectorRank() != null).count(),
                (int) rows.stream().filter(row -> row.lexicalRank() != null).count(),
                rows.size(), finalCount, limit, retrievalProperties.getMaxChunksPerDocument(),
                BigDecimal.valueOf(confidence).setScale(3, RoundingMode.HALF_UP),
                diagnostic,
                Math.max(0, now.toEpochMilli() - startedAt.toEpochMilli()),
                now, results, retrievalMethod, sourceSnapshot);
        return auditPortOut.save(audit);
    }

    private AiModelConfiguration findUsableEmbeddingConfiguration(KnowledgeIndexVersion active) {
        AiModelConfiguration configuration = configurationPortOut.findById(active.getModelConfigurationId()).orElse(null);
        if (configuration == null
                || configuration.getUseCase() != AiUseCase.EMBEDDING
                || configuration.getOutputDimension() == null
                || configuration.getOutputDimension() != active.getDimension()
                || configuration.getStatus() == AiModelStatus.DISABLED
                || configuration.getProvider() != active.getProvider()
                || !configuration.getModelId().equals(active.getModelId())) {
            return null;
        }
        return configuration;
    }

    private boolean retrievalCacheReady(String redactedQuery) {
        return retrievalCache != null && cacheKeyFactory != null && sensitiveGuard != null
                && cacheProperties != null && cacheProperties.isEnabled() && cacheKeyFactory.hmacReady()
                && sensitiveGuard.isCacheable(redactedQuery);
    }

    private String retrievalTier(List<String> scopes) {
        if (scopes != null && scopes.contains("TENANT_PRIVATE")) {
            return "TENANT_PRIVATE";
        }
        if (scopes != null && scopes.contains("CUSTOMER")) {
            return "CUSTOMER";
        }
        return "PUBLIC";
    }

    private String buildRetrievalKey(KnowledgeRetrievalContext context, KnowledgeIndexVersion active,
            List<String> scopes, String normalizedQuery, int topK) {
        return cacheKeyFactory.retrievalKey(active.getIndexVersionId(), active.getContentChecksum(),
                retrievalProperties.getPolicyVersion() + ":" + com.ban.vehicle_management.domain.ai.model.KnowledgeQueryFacets.VERSION
                        + ":traceable-citation-coverage-v1", retrievalProperties.getThresholdVersion(),
                scopes, context.tenantId(), topK, normalizedQuery);
    }

    private CachedRetrievalPayload readRetrievalCache(KnowledgeRetrievalContext context,
            KnowledgeIndexVersion active, List<String> scopes, String normalizedQuery, int topK) {
        try {
            String redactedForGuard = normalizedQuery;
            if (!retrievalCacheReady(redactedForGuard) && !retrievalCacheReady(normalizedQuery)) {
                return null;
            }
            String key = buildRetrievalKey(context, active, scopes, normalizedQuery, topK);
            return retrievalCache.get(key).filter(payload ->
                    active.getIndexVersionId().equals(payload.activeIndexVersionId())
                            && java.util.Objects.equals(
                                    active.getContentChecksum() == null ? "na" : active.getContentChecksum(),
                                    payload.contentChecksum() == null ? "na" : payload.contentChecksum())
                            && retrievalProperties.getPolicyVersion().equals(payload.retrievalPolicyVersion())
                            && retrievalProperties.getThresholdVersion().equals(payload.thresholdVersion())
                            && cacheKeyFactory.scopeFingerprint(scopes).equals(payload.scopeFingerprint())
                            && cacheKeyFactory.tenantFingerprint(context.tenantId()).equals(payload.tenantFingerprint())
                            && payload.topK() == topK).orElse(null);
        } catch (Exception exception) {
            log.debug("Retrieval cache read skipped error={}", exception.getClass().getSimpleName());
            return null;
        }
    }

    private KnowledgeRetrievalResult materializeCachedHit(KnowledgeRetrievalContext context,
            String redactedQuery, String normalizedQuery, KnowledgeIndexVersion active,
            List<String> scopes, CachedRetrievalPayload cached, int topK, Instant startedAt) {
        List<HybridSearchRow> rows;
        try {
            if (cacheMapper != null && cached.rows() != null) {
                rows = cacheMapper.toDomainRows(cached.rows());
            } else if (cached.rows() != null) {
                rows = cached.rows().stream().map(row -> GENERATED_VALUES.toHybridSearchRow(java.util.Objects.requireNonNull(row))).toList();
            } else {
                rows = List.of();
            }
        } catch (Exception exception) {
            log.debug("Cached retrieval mapping failed error={}", exception.getClass().getSimpleName());
            return null;
        }
        if (!rows.isEmpty() && !retrievalPortOut.areChunksEligible(context.tenantId(), active.getIndexVersionId(),
                scopes, rows.stream().map(HybridSearchRow::chunkId).distinct().toList())) {
            return null;
        }
        List<KnowledgeSearchResult> fused = rows.stream()
                .map(row -> new KnowledgeSearchResult(
                        row.documentId(), row.chunkId(), row.title(), row.content(), row.summary(),
                        row.sourcePage(), row.sourceSection(), row.fusedScore()))
                .toList();
        // Fresh audit row for every request, even on cache hit.
        RetrievalAudit audit = persistAudit(context, redactedQuery, normalizedQuery,
                active.getIndexVersionId(), scopes, rows, fused.size(), topK,
                cached.groundedConfidence(), cached.diagnosticCode(), startedAt);
        return new KnowledgeRetrievalResult(cached.diagnosticCode(), active.getIndexVersionId(), fused,
                audit.retrievalAuditId(),
                BigDecimal.valueOf(cached.groundedConfidence()).setScale(3, RoundingMode.HALF_UP),
                cached.evidenceSufficient(), normalizedQuery, retrievalProperties.getPolicyVersion());
    }

    private void writeRetrievalCache(KnowledgeRetrievalContext context, KnowledgeIndexVersion active,
            List<String> scopes, String normalizedQuery, int topK,
            List<HybridSearchRow> rows, double confidence, boolean sufficient, String diagnostic) {
        try {
            if (!retrievalCacheReady(normalizedQuery)) {
                return;
            }
            List<CachedHybridRow> cachedRows;
            if (cacheMapper != null) {
                cachedRows = cacheMapper.toCachedRows(rows);
            } else {
                cachedRows = rows.stream().map(row -> GENERATED_VALUES.toCachedHybridRow(java.util.Objects.requireNonNull(row))).toList();
            }
            String key = buildRetrievalKey(context, active, scopes, normalizedQuery, topK);
            CachedRetrievalPayload payload = new CachedRetrievalPayload(1, Instant.now(),
                    active.getIndexVersionId(), active.getContentChecksum(),
                    retrievalProperties.getPolicyVersion(), retrievalProperties.getThresholdVersion(),
                    cacheKeyFactory.scopeFingerprint(scopes),
                    cacheKeyFactory.tenantFingerprint(context.tenantId()), topK,
                    List.copyOf(cachedRows), confidence, sufficient, !sufficient, diagnostic);
            boolean negative = !sufficient;
            // Negative cache only for successful retrieval with insufficient evidence.
            retrievalCache.put(key, payload, negative, retrievalTier(scopes));
        } catch (Exception exception) {
            log.debug("Retrieval cache write skipped error={}", exception.getClass().getSimpleName());
        }
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte value : bytes) {
                hex.append(Character.forDigit((value >> 4) & 0xF, 16));
                hex.append(Character.forDigit(value & 0xF, 16));
            }
            return hex.toString();
        } catch (Exception exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }
}
