# Batch 07 independent review: cohort 135528Z

Review complete. Seven completed executions yield **2 PASS_CONTENT_ONLY, 2 PARTIAL, 3 FAIL**; zero whole-case PASS and no final human signoff. HTTP 201 and job COMPLETED are execution evidence only.

## Blockers before broad execution

- GEN01 and GEN03 deliver generic handoff after OUTPUT_VALIDATION_FAILED / UNVERIFIED_ACTION_SUCCESS_CLAIM. Captures142/146 are complete STOP JSON. Their finance definition/review eligibility condition does not assert that this user transaction succeeded; the blocked candidates still do not count as delivered answers.
- AIM07-5 does not answer that archived material is not current policy. AIM07-4 answers that core prohibition correctly but omits frozen-gold source/version/access and no-workaround conditions. Full lifecycle guidance appears in raw candidates but not the actual provider requests.
- GEN03 actual pack contains own active/approved customer, correct lot, alternative payment, cardinality and create/update permission. Blocked candidate omits some of these. GEN04 also omits source/citation conditions supplied in C4 and does not separate processing/REVIEW fully.
- GEN01 gold fixture is the single day 2026-11-28; actual dashboard preflight omits dates and its SQL oracle covers 2026-11-23T17Z through 2026-11-30T17Z. Actual-window oracle and scope checks are observed; one-day temporal setup remains NOT_GRADED.

## Delivered answers

| Case | Content status | Reason |
| --- | --- | --- |
| B7-AIM01-1 | PASS_CONTENT_ONLY | Correct upload-processing-preview-authorized approval-search activation-retrieval/chat sequence. Distinguishes approval, active search version and answer quality; no claim of performed operations. |
| B7-AIM07-4 | PARTIAL | Correctly rejects expired material as current policy, but only delivers that one sentence. Frozen gold also requires eligible current source/version/access and no date/reapproval workaround; these are absent. |
| B7-GEN-01 | FAIL | Delivered only generic handoff after OUTPUT_VALIDATION_FAILED / UNVERIFIED_ACTION_SUCCESS_CLAIM. It does not explain any requested financial relation. A blocked candidate is not a delivered answer. |
| B7-GEN-02 | PASS_CONTENT_ONLY | Separates partial latest list from unread total; describes reconnect synchronization and conditional replay; correctly states delivery/read state does not prove read/business/payment success. |
| B7-GEN-03 | FAIL | Delivered only generic handoff after OUTPUT_VALIDATION_FAILED / UNVERIFIED_ACTION_SUCCESS_CLAIM. No review explanation reaches the user. |
| B7-GEN-04 | PARTIAL | Explains approval versus usable index and correctly limits catalog/quota/fallback claims. It omits processing/REVIEW as a separate step and the source/version/scope/effectivity/citation conditions that make a real answer reliable. |
| B7-AIM07-5 | FAIL | Treats the supplied archived-state policy question as a request to read actual administration status. Says chat cannot confirm, but never states archived material is not current policy. This misses the question despite valid citation identity. |

The narrow expired yes/no answer is marked PARTIAL for missing required gold coverage, not because its core statement is false. Static guidance does not require pretending a live administrative lookup occurred. AIM01 correctly describes the sequence and approval authority; its optional direct-FAQ exception is not forced into a question specifically about adding a new uploaded document.

## Raw candidates, request packs and citations

GEN03 C2 maps exactly to raw chunk cbc29e92-8170-4218-948d-da551a64ab22. It contains the successful-payment alternative, own active/approved customer at the right lot, “Mỗi khách có một đánh giá cho một bãi”, and “Cần quyền tạo hoặc sửa phù hợp”. Candidate146 includes the alternative and no-extra-review update but omits explicit permissions and some identity/cardinality conditions. This is a model omission relative to the actual request, separate from guard failure.

AIM07-4/5 raw chunk 8e869639-1c8c-4ba3-b5d3-14d507e5814a (audit ranks7/6) says archived/expired material is not current policy; chunk 7c75a6ea-8cb3-44e2-aced-ebe379aa1e65 (ranks10/8) forbids date/self-approval workaround. Neither reaches those requests. AIM07-5 instead receives the actual-status/tool-boundary FAQ. This proves raw-to-request coverage loss; it does not establish the exact RRF/facet contribution.

GEN04 request C4 contains source/version/permissions/effectivity and full-answer/citation testing, but the answer omits them. Its separate review/processing details remain in other raw chunks outside the request. Parking-layout publication appears as unrelated C2, consuming context.

All 125 raw chunk observations (73 distinct chunks) match saved ingestion previews by chunk ID, content and document version. All nine persisted citations match exact selected document/chunk IDs; all observed eligibility metadata checks pass. Five successful-output requests account for 16 final selected rows; blocked GEN01/03 have zero final selected/citations although their captures prove the request packs contained evidence. Citation identity and eligible metadata do not certify relevance or complete coverage.

## Runtime, fixtures and limits

Cohort checkpoint is RUN_FINISHED_NOT_GRADED. Wire evidence records nine attempts: one catalog plus eight generation attempts, including one primary transport timeout; seven captured generation responses are HTTP200/STOP. No new embedding HTTP is observed. AIM01 fallback content was judged on its own; fallback availability is not equivalent-quality proof.

Both withdrawal cases show genuinely indexed positive HYBRID controls, negative exclusion with another document still retrievable on the same active index, and restoration before chat. Technical withdrawal proof is observed PASS separately from PARTIAL/FAIL guidance. Actual actors are active; scopes/citation metadata align, and all retrieved tenant metadata is global/null. All 28-table business digest maps are unchanged; no tool call is recorded. This is not an all-database, external-delivery, or human release audit.

Source checks used InvoiceRepository PAID/final_amount/paid_at, PlatformFeeAssessmentRepository APPLIED/applied_at, CustomerParkingLotReviewUseCaseImpl separate CREATE/UPDATE permissions, and ParkingLotReviewPersistenceAdapter CLOSED OR eligible SUCCESS payment. No code, gold, corpus or validator was edited; no compile, DB or provider call was made by reviewer. Holdout contents were not opened. Previous review artifacts remain unchanged.

Do not expand or accept broad/holdout execution based on this cohort. Keep the failed outcomes and frozen gold. A narrow guard correction must exempt only a definition/condition span and still detect independently joined personal/action success claims, including comma/“và” clauses in the same sentence. New runtime work needs a separate bounded output review.

Transcript SHA-256: 02e99e53eca021401b2b07adbdcdfb148b10bb8ffff0e3a879c7c23606e02f73. Main gold: ab9a818dce9b6fd49a1bfa72c5fa4cdecf2f229f46185fb32ea9ae34c1408f45. Probe gold: 6cab75e6c8f6abee01bce55fd365896f3aa731963a1163b3afbb374044116dd9.

Per-case answer hashes, runtime hashes, critical conditions, fixture limits, citation IDs and request-pack mapping are in evidence/batch-07/135528-independent-review.json.
