# Batch 07 facet policy: independent source review

Status: SOURCE_REVIEW_COMPLETE_LIMITED_COVERAGE. Final source snapshot 2026-11-30T13:54:49.036Z. No new model answer or whole case is graded.

Reviewed KnowledgeQueryFacets, HybridEvidenceSelector, retrieval policy v5, repository eligibility, cache/fingerprint, boundedness, lifecycle routing and financial presentation. Reviewer performed no compile, test, DB or provider call; read no new cohort output or frozen holdout contents; edited no Java/main/gold/corpus/validator. Only this review and its evidence JSON were written.

## Delta findings

| ID | Priority/status | Finding and disposition |
| --- | --- | --- |
| FACET-01 | P2 / CLOSED_SOURCE_ONLY | Previous selector repeatedly normalized every candidate while calculating term frequency. Current source precomputes body/title sets, document frequency and the same log inverse-frequency once; selectedIds removes repeated list membership. Original DB scores/row identity and overlap formula remain. See HybridEvidenceSelector.java:23, :33, :35 and :45. No performance test was run by reviewer. |
| FACET-02 | P2 / CLOSED_SOURCE_ONLY | Folded chờ/cho and bản/ban previously vanished as framing words, dropping chờ duyệt/xuất bản below the two-term rule. Current framing retains those words (and doc/lap/tu/den); an added source test covers approval/publication. See KnowledgeQueryFacets.java:10 and KnowledgeQueryFacetsTest.java:43. No Java execution was performed by reviewer. |
| FACET-03 | P2 / OPEN_OBSERVABILITY_LIMIT | Cache misses persist all distinct candidate IDs and facet list in audit snapshot, but the returned eight-argument result omits snapshot. Cache hits rebuild audit from selected rows only without facets/all candidates. Dedup also does not preserve each row-to-facet branch occurrence. Label cache-hit evidence selected-only; use persisted miss audit for full diagnostics. This is not an observed ACL bypass or delivered-answer failure. See KnowledgeRetrievalService.java:276, :282 and :468. |
| FACET-04 | P3 / VERSIONING_DEPENDENCY_DOCUMENTED | Default retrieval-policy-v5 changes retrieval/generation cache namespaces. Facet/selector VERSION constants do not independently enter the key/fingerprint; future semantic changes need a policy bump or explicit inclusion. A pinned old environment policy value does not prove default invalidation. See AiCacheKeyFactory.java:47 and AssistantOrchestrator.java:714. |

## Source checks

- Original and each facet reuse tenant, scopes, active index, full-query vector, thresholds and repository eligibility. No new ACL bypass found. SQL checks READY chunk/document, ACTIVE source, reviewed metadata, all three scopes/tenant boundaries, effective dates, matching document version and embedding/index. See KnowledgeChunkRepository.java:251 and KnowledgeRetrievalService.java:256.
- Dedup retains the original returned row with the highest existing fusedScore for each chunk; no DB relevance score is fabricated. Final selected ranks and per-document limits remain separate. See HybridEvidenceSelector.java:19.
- Query <=500 characters; at most three facet searches plus original, with one reused embedding. Each search returns <=50 candidates; union <=200 before dedup (default <=80). Prefetch per-document is clamped before multiplication to <=12; final defaults five/three. Nonpositive selector budgets return empty. SQL branch limits/content size remain trusted configuration; this is an application fanout bound, not a database CPU guarantee.
- Positive cache rows are checked again via areChunksEligible for current tenant/index/scopes. Existing withdrawn/expired eligibility checks remain in the repository.
- First-three facet budget and lifecycle alias early-return deliberately limit coverage. Early pipeline steps can consume slots before index/citation/catalog/fallback; the fourth finance aspect (current parked vehicles) may have no dedicated facet. Original full-question vector remains, so facet omission alone does not prove an answer fails. It also does not prove all question parts are covered.
- Lifecycle routing stays subject-specific; bare document wording is not broadly matched. Financial style v7 expresses eligibility as a condition and avoids claiming user transaction success. Validator, prompt-injection screening and exact chunk citation allowlist remain. Shorter lexical facets change evidence signals, so unchanged numeric thresholds do not prove calibrated confidence.

## Validation and gate

Reviewer ran no tests. Test source includes complement selection, strongest observed dedup row, scope/index reuse, one embedding/four searches, budgets, and retained approval/publication phrases. Parent reported 98 focused tests passed before the final precompute/framing/clamp delta; final compilation/testing is parent-owned and not re-certified here.

The inspected source delta closes FACET-01/02. No new critical source blocker was found for controlled diagnostic probes. Preserve the frozen main/gold, validator, and explicit cache provenance. Broad execution/holdout acceptance is NOT granted: prior semantic blockers and real multi-part coverage still require independent output review. No whole-case PASS or human signoff follows from this artifact.

Main SHA-256: ab9a818dce9b6fd49a1bfa72c5fa4cdecf2f229f46185fb32ea9ae34c1408f45. Frozen holdout was not reopened.

Current selector SHA-256: abca55e7dbc308ffd0cdc275bdf172498ed42fca235f9dafc996dd9db41dfd8d. Facets SHA-256: 95957d9316e31c7cd3fbbc8acb766252fb7d387251d1f2cbe2dee947252a4cd7. Service SHA-256: 01db3ee9db1e3e0a33a6a254cdc8799ba189f8b57b08df1b5f3b9c41f390f321. Full hashes, original finding evidence and closure notes: evidence/batch-07/facet-policy-code-review.json.
