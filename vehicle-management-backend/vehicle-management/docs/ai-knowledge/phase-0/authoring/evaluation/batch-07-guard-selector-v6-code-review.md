# Batch 07 guard v5 / selector v2 / cache policy v6: source delta review

Status: SOURCE_REVIEW_COMPLETE_NO_NEW_CRITICAL_FINDING. Snapshot 2026-11-30T14:12:22.056Z. This review is source only and leaves the seven-case 135528Z content results unchanged.

## Security and fixture checks

- **GUARD-V5 — NO_NEW_BYPASS_FOUND_BY_SOURCE_INSPECTION**. Every forbidden claim match is checked separately. New record-set definition/eligibility prefix must match the whole folded prefix; assistant/system actor and personal completion suffix prevent exemption. Any earlier forbidden success pattern in the same raw clause prefix prevents a second joined claim inheriting the same new exception. No STATIC intent bypass, toolSucceeded change, global success-pattern deletion or numeric threshold change observed. References: AssistantOutputValidator.java:199, AssistantOutputValidator.java:206, AssistantOutputValidator.java:219, AssistantOutputValidator.java:239.
  Limit: This is source inspection of the new branch, not formal proof for all natural-language forms. Existing conditional/negation/verification branches are retained. A real corrected output is still required.

- **JOINED-CLAIMS — SOURCE_NEGATIVES_COVER_CRITICAL_EXAMPLES**. Test source includes personal completion suffix, comma-separated assistant action, and/đồng thời same-sentence personal/system completion, a second personal invoice claim after an allowed requirement, assistant subject, and following-sentence cancellation. Two positive examples correspond to the blocked record-set/eligibility capture shapes. References: AssistantOutputValidatorTest.java:60, AssistantOutputValidator.java:242.
  Limit: Reviewer did not execute these tests. No passing live answer is inferred from test source or parent compile status.

- **SELECTOR-V2 — NO_AUTHORIZATION_OR_SCORE_FABRICATION_CHANGE_FOUND**. Additional original-question overlap uses the precomputed body IDF of already eligible candidate rows. Terms present in a body have an inverse-frequency entry. This changes local selection preference, while retaining original DB branch/fused scores, chunk identities, max-facet fanout, final limit and per-document cap. One-time tokenization/precompute remains. References: HybridEvidenceSelector.java:23, HybridEvidenceSelector.java:34, HybridEvidenceSelector.java:40, HybridEvidenceSelector.java:50.
  Limit: Original question similarity is a heuristic. It does not prove lifecycle/compound coverage or calibrated confidence. First-three/lifecycle alias limits and raw-to-request packing risks remain until new output inspection.

- **CACHE-V6 — CURRENT_DEFAULT_NAMESPACE_CHANGE_PRESENT**. Policy default v6 is present in properties and application YAML. Retrieval key and generation fingerprint include retrieval policy; validator/style versions are also in generation fingerprint. This invalidates default v5 retrieval/generation reuse. No scope/tenant eligibility removal observed. References: RetrievalProperties.java:55, application.yaml:191, AiCacheKeyFactory.java:47, AssistantOrchestrator.java:714.
  Limit: Facet/selector algorithm constants still rely on the policy bump rather than entering the shared fingerprint independently. Environment overrides must use the intended version; cache-hit all-candidate/facet provenance limitation from prior review remains.

- **STYLE-V8 — CONDITION_PRESERVATION_PROMPT_PRESENT**. Style explicitly keeps subject, state, scope, permission and relevant OR branches; it forbids collapsing create/update conditions and expresses completed-state prerequisites as conditions. This addresses observed model omissions without changing frozen gold. References: AssistantResponseStyle.java:34, AssistantResponseStyle.java:38.
  Limit: Prompt instruction is not evidence that a generated answer follows it.

- **DECLARED-DATES — TEMPORAL_FIX_CLOSED_SOURCE_ONLY**. When a dashboard route has no explicit fromDate or toDate and gold declares both, the helper parses LocalDate values and appends both before actual rawApi call and recorded preflight path. Any existing date parameter, including one-sided/invalid negative routes, is preserved. Other API routes are unchanged. Actual response dates are checked by the independent SQL/canonical oracle. References: KnowledgeLiveDashboardFixture.java:15, KnowledgeLiveDashboardFixture.java:17, KnowledgeChatboxGoogleLiveIT.java:590, KnowledgeChatboxGoogleLiveIT.java:594, KnowledgeLiveDashboardFixtureTest.java:17, KnowledgeLiveDashboardFixtureTest.java:30.
  Limit: Cohort135528 temporal mismatch is preserved as historical NOT_GRADED. No corrected runtime preflight was read by reviewer; next cohort must show the one-day window and values.

The new guard branch is scoped to each matched claim span. Its anchored prefix, assistant actor, personal suffix and prior-success checks preserve rejection of independently joined personal/action claims. The inspected change does not bypass validation for STATIC_KNOWLEDGE, delete global success patterns, or weaken a numeric retrieval threshold. The two earlier blocked candidates remain delivered FAIL in their original cohort.

Selector v2 is a local ordering heuristic over already eligible rows. It does not add a new authorization context, synthesize source content or DB fused score, expand query fanout, or make context coverage complete. Current default policy v6 changes retrieval/generation namespaces. The previous cache-hit selected-only provenance limitation remains.

Date application closes the recorded one-day fixture defect in source: declared dates are appended before the actual request only if neither date parameter exists. Explicit and one-sided negative routes are preserved. A new runtime observation must still prove the corrected one-day window; prior default-week evidence is not relabeled.

## Validation limits and gate

Reviewer did not compile, run tests, query a DB or call Google. Test source was inspected for the two definition/eligibility positives, ten direct/joined negative claim forms, original-question lifecycle disambiguation, and date-preservation cases. Parent-reported compilation/testing is not independent reviewer execution evidence. No new cohort output after 135528Z was read. No Java, corpus, main/gold, validator or holdout file was edited by reviewer.

No new critical source blocker was found for the already authorized bounded diagnostics after required checks. Broad/holdout acceptance, whole-case PASS and human signoff remain ungranted. Actual lifecycle coverage, review permissions/cardinality, financial guard behavior and declared-date preflight need a separate completed-cohort review.

Main gold SHA-256 ab9a818dce9b6fd49a1bfa72c5fa4cdecf2f229f46185fb32ea9ae34c1408f45; generation probe SHA-256 6cab75e6c8f6abee01bce55fd365896f3aa731963a1163b3afbb374044116dd9. Full source hashes and per-check limits: evidence/batch-07/guard-selector-v6-code-review.json.
