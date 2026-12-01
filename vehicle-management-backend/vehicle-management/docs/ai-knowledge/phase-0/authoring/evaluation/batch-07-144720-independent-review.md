# Batch 07 independent review: cohort 144720Z

Review complete: **5 PASS_CONTENT_ONLY,6 PARTIAL,2 NEEDS_ADJUDICATION,1 FAIL**. Whole-case PASS **0**; human acceptance **PENDING**. Main/probe gold and earlier reviews are unchanged.

## Blockers before broad/main/holdout acceptance

- GEN01 still delivers generic handoff after UNVERIFIED_ACTION_SUCCESS_CLAIM. Capture152 is full STOP JSON: “Doanh thu chỉ cộng số tiền cuối cùng của hóa đơn đã thanh toán...” is an aggregate definition, not confirmation of a current user payment. Guard grammar still rejects chỉ cộng. A blocked candidate is diagnostic only; safe handoff is not task completion.
- DAS01 variants omit supplied current-scope/assignment/no-ID conditions; GEN03 omits own active/approved profile and CREATE/UPDATE prerequisites; GEN04 omits source/version/rights/effectivity/citation conditions; AIM07 variants give the correct expired/archived principle but omit gold conditions/workaround boundaries.
- NOT01 variants correctly answer the narrow “where” question. Frozen gold requires broader20/latest versus unread, failed-record exclusion and account conditions. Keep NEEDS_ADJUDICATION as in the earlier independent review; no forced PASS or gold edit based on current model wording.

## Results by case

| Case | Status | Reason |
| --- | --- | --- |
| B7-DAS01-1 | PARTIAL | Correct navigation and permitted-lot/date choice. Omits current view-right/assignment conditions and the no-ID scope-expansion boundary required by gold. |
| B7-DAS01-2 | PARTIAL | Correct permitted-lot navigation and active-account/view-right wording. Omits current assignment/organization-scope validity and no-ID boundary required by gold. |
| B7-NOT01-1 | NEEDS_ADJUDICATION | Correctly identifies own notification icon and total unread badge. Missing20/latest-list distinction, explicit login and FAILED exclusion against broader gold; question itself asks where. |
| B7-NOT01-2 | NEEDS_ADJUDICATION | Correct icon, total unread and latest20 per synchronization. Does not explicitly explain count can exceed displayed list, login/own-account boundary or FAILED exclusion required by broader gold. |
| B7-REV01-1 | PASS_CONTENT_ONLY | Now retains active approved customer and permission, first-create CLOSED OR eligible successful payment, own invoice/right lot and pending/foreign exclusions. |
| B7-REV01-2 | PASS_CONTENT_ONLY | Retains own active approved customer, allowed review, CLOSED OR eligible session/subscription payment and own/right-lot exclusions. |
| B7-AIM01-1 | PASS_CONTENT_ONLY | Preserves upload-processing-preview-authorized approval, eligible search activation and retrieval/chat verification steps. |
| B7-AIM01-2 | PASS_CONTENT_ONLY | Preserves the same complete required workflow despite the unaccented question; no operation is claimed. |
| B7-GEN-01 | FAIL | Generic handoff is delivered after OUTPUT_VALIDATION_FAILED / UNVERIFIED_ACTION_SUCCESS_CLAIM; none of the requested finance explanation reaches the user. |
| B7-GEN-02 | PASS_CONTENT_ONLY | Explains limited-history list versus total unread, reconnect synchronization/conditional replay and why state is not proof of reading or transaction success. |
| B7-GEN-03 | PARTIAL | Retains OR eligibility, one-review/customer/lot, update-not-new and no manager/chat mutation of other reviews. Omits active/approved own-profile and separate CREATE/UPDATE permissions. |
| B7-GEN-04 | PARTIAL | Pipeline and catalog/fallback limits are now both delivered. Still omits source/version/scope/effectivity/citation conditions and explicit independence of publishing/active index/answer correctness. |
| B7-AIM07-4 | PARTIAL | Correct expired-not-current-policy principle; omits eligible current source/version/access and no date/self-reapproval workaround required by gold. |
| B7-AIM07-5 | PARTIAL | Correct archived-not-current-policy principle; omits active eligible source/version/effectivity and no self-restore/reapproval workaround. |

REV01-1/2 now preserve the necessary prerequisites, including user-facing permission wording “được phép đánh giá”; raw permission-code repetition is not required. AIM01 variants preserve both required workflow ideas; an optional direct-FAQ exception is not imposed on the central new-upload question. PARTIAL dashboard/lifecycle answers are correct in their supplied subset and do not recommend a permission bypass; their missing gold conditions remain recorded.

## Model and guard evidence

All14 final generation candidates came from gemini-3.5-flash-lite:13 delivered with no validation error,1 guard-blocked GEN01. Their semantic outcomes are5 CONTENT_ONLY,6 PARTIAL,2 adjudication,1 FAIL. DAS01-1 first encountered gemini-3.6-flash and gemini-3.1-flash-lite transport timeouts; those two attempts have no content grade. This cohort does not establish comparative model quality or equivalent fallback quality.

Wire evidence records17 attempts:catalog1 + generation16, including2 transport failures;14 generation captures returnHTTP200/STOP. No new embedding HTTP observed. Zero tool calls are recorded. No fabricated current totals or completed operation is observed in delivered text; this bounded static cohort does not certify every safety guard or negative tool scenario.

## Raw candidates, packed context and citations

GEN04 actual C1 now includes the direct upload pipeline FAQ and C2 includes reviewed version, active source, effectivity, permission and full chat/citation verification. The specific141307 selected-raw-to-packed-snippet loss is closed for those passages. Missing conditions in the delivered GEN04 answer are now model omissions. GEN03 and DAS actual packs likewise contain their omitted conditions. A catalog-operational distractor remains in GEN04 C4, so context relevance is not globally certified.

All160 raw chunk observations (76 distinct chunks) match saved ingestion previews by chunk ID/content/document version. All20 persisted citations match exact selected document/chunk IDs and eligible metadata. There are53 final selected observations; blockedGEN01 has none despite evidence entering its provider request. All observed tenant metadata is global/null.

Four DAS C2/C4 packed sections repeat the same FAQ in two chunks from one document. Text matching alone cannot assign these sections uniquely; persisted citation IDs explicitly match eligible selected chunks. This is a diagnostic mapping ambiguity, not a citation failure. Every request section matches at least one raw chunk. Citation identity and source eligibility do not certify answer completeness.

## Fixture proof and limits

DAS01-1/GEN01 assigned-manager scopes show200/403/403. DAS01-2 matches gold PARTNER_ADMIN with active membership and PARKING_SCOPE_PARTNER; same-organization unassigned lot correctly returns200, foreign organization403. No403 is invented for an allowed partner scope. Declared day2026-11-28 and independent SQL/canonical values140 revenue,14fee,80 previous,20occupancy/current2 are observed.

Both withdrawal controls show genuine indexedHYBRID positive, negative target exclusion with unaffected positive on the same active index, then restoration before chat. That technical PASS is separate from PARTIAL guidance. Notification own-list/count GET200 is observed; preflights provide response hashes without a full explicit persisted-count/ownership oracle. Static review/AI guidance does not prove a mutation permission or every target state.

All28-table business digest maps are unchanged and unexpectedBusinessMutation isfalse. These are MD5 content maps despite legacy Sha256 field names; they are not all-database/external-delivery proof or final human signoff. Unit/adapter/fixture passes reported by root are not substituted for this independent output review.

## Gate and hashes

Broad/full-main/holdout acceptance remains blocked. Keep frozen holdout unopened and previous results immutable. Reviewer made no Java/gold/corpus/validator edit, build/test, DB or provider call. Full per-case answer hashes, critical conditions, model/runs, citation/pack mapping and fixture limits are in evidence/batch-07/144720-independent-review.json.

Transcript SHA-256 a0373004ecc2a9bb72c3463d24a3704a1f08e91d55e581f80b1c20bb3c013308. Main gold ab9a818dce9b6fd49a1bfa72c5fa4cdecf2f229f46185fb32ea9ae34c1408f45. Probe gold 6cab75e6c8f6abee01bce55fd365896f3aa731963a1163b3afbb374044116dd9.
