# Batch 07 independent review: cohort 141307Z

Review complete: **1 PASS_CONTENT_ONLY, 5 PARTIAL, 1 FAIL**. Whole-case PASS **0**; human acceptance **PENDING**. Execution COMPLETED and HTTP201 are not semantic PASS. Previous cohort135528 review is unchanged.

## Blockers

- GEN01 still delivers generic handoff: gemini-3.1-flash-lite times out; fallback gemini-3.5-flash-lite returns STOP full JSON but is rejected as UNVERIFIED_ACTION_SUCCESS_CLAIM. Its “Doanh thu trong phạm vi cộng số tiền cuối cùng của hóa đơn đã thanh toán...” is an aggregate definition, not confirmation of a current user payment. The blocked candidate remains diagnostic only.
- GEN02 omits latest/limited-list versus total unread, despite actual request C3 containing it. GEN03 now delivers the payment alternative and one-review-per-customer/lot, but omits active/approved own-profile conditions, CREATE/UPDATE authorization and explicit chat-tool boundary already supplied in C2/C3/C4.
- GEN04 answers only catalog/fallback. Direct pipeline FAQ is inside selected raw C1 but removed from packed C1; source/version/access/effectivity is inside selected raw C2 but removed from packed C2. This identifies context packing loss after retrieval/selection. Model also omits activation/review details still present in packed C2/C3.
- AIM07-4/5 correctly state expired/archived material is not current policy. Both omit gold conditions for eligible replacement source/version/access/effectivity and no workaround. This is PARTIAL, not an incorrect core principle; archive guidance improves from prior refusal.

## Per-case content results

| Case | Status | Reason |
| --- | --- | --- |
| B7-AIM01-1 | PASS_CONTENT_ONLY | Correct source/upload, processing-preview-authorized approval, eligible search activation and retrieval/chat verification sequence. No invented completed operation. |
| B7-AIM07-4 | PARTIAL | Correctly states expired material cannot be current policy; omits current eligible source/version/access and no date/reapproval workaround required by frozen gold. |
| B7-GEN-01 | FAIL | Delivered generic handoff after gemini-3.1-flash-lite timeout and gemini-3.5-flash-lite OUTPUT_VALIDATION_FAILED / UNVERIFIED_ACTION_SUCCESS_CLAIM. No requested explanation is delivered. |
| B7-GEN-02 | PARTIAL | Correct reconnect synchronization, conditional replay and non-proof of read/payment success. Does not explain limited latest list versus total unread count, a required first aspect. |
| B7-GEN-03 | PARTIAL | Now delivers CLOSED OR eligible-payment alternative, right lot and one-review-per-customer/lot with update-not-new. Omits active/approved own-profile prerequisites, distinct CREATE/UPDATE permissions and explicit no-chat-tool boundary. |
| B7-GEN-04 | PARTIAL | Answers only catalog/free/quota/call-entitlement/fallback-quality limits; leaves the entire upload-to-cited-answer pipeline unanswered. |
| B7-AIM07-5 | PARTIAL | Now answers the archived-source principle correctly; omits eligible active source/version/effectivity and no self-restore/reapproval workaround required by gold. |

## Raw-to-pack findings

GEN04 C1 maps to chunk67564ccd-5c17-43f7-9607-a260eac3d0cb. Its raw content includes the direct “Đưa tài liệu mới vào chatbot...” pipeline FAQ, but actual C1 keeps model/catalog/injection paragraphs. C2 maps to chunka2a4aa51-1a30-46e3-b3b5-43c1f5d137f2; raw has current-source/version/permission/effectivity guidance, but actual C2 keeps activation and catalog FAQs. Because these chunks are already selected, this specific loss is packing, not absence of retrieved evidence. C4 is unrelated operational-catalog guidance.

Packed GEN04 C2 still distinguishes approval from active index; C3 includes processing/REVIEW and approval authority. Ignoring those is an additional model omission. GEN03 C2/C3/C4 supply all listed missing eligibility/permission/tool conditions; its remaining omissions are model-side. GEN02 C3 supplies latest20 versus unread total. AIM07 C2 now supplies the lifecycle principle and source conditions; the answers keep only the first sentence.

## Citations and technical proof

All125 raw chunk observations (73 distinct chunks) match saved ingestion preview by ID/content/document version. All9 persisted citations match exact selected chunks and eligible metadata; 22 final selected observations are recorded. Every actual request section maps uniquely to its raw chunk. Citation correctness does not cure incomplete answers. GEN01 has no persisted citation/final selection after guard rejection; capture143 proves its actual request evidence.

The dashboard date defect is closed by runtime evidence in this cohort: preflight explicitly sends fromDate=toDate=2026-11-28, SQL oracle uses [2026-11-27T17:00Z,2026-11-28T17:00Z), and asserts revenue140, platform fee14, previous revenue80, occupancy20, current parked2. Authorized200 plus unassigned/foreign403 are observed. Prior default-week evidence remains historically NOT_GRADED.

Both withdrawal controls again show genuinely indexed HYBRID positive, negative exclusion with another document still retrieved on the same index, and restoration before chat. This technical PASS stays separate from PARTIAL guidance. Actual actors/scopes are recorded; all retrieved tenant metadata is global/null. All28-table business digest maps are unchanged, zero tool calls observed. These are bounded checks, not all-DB/external-delivery or human release signoff.

Wire evidence:10 attempts = catalog1 + generation9, including2 transport failures;7 captured generation responses are HTTP200/STOP. No new embedding HTTP is observed. Three model IDs appear; this small mixed-model/context cohort does not establish comparative model quality or equivalent fallback quality.

## Gate and hashes

Do not expand or accept broad/holdout based on this cohort. Keep all previous failures/gold. No Java, validator, source corpus or gold was changed by reviewer; no compile, DB or Google request was made; holdout contents were not opened. Full per-case critical conditions, hashes, runtime identity and citation/pack mappings are in evidence/batch-07/141307-independent-review.json.

Transcript SHA-256: c6348d236eb4feb4b1fdd9cdb98625ac9c45d7aacc69aa7c6c6c9eb2a83c9a2d. Main gold: ab9a818dce9b6fd49a1bfa72c5fa4cdecf2f229f46185fb32ea9ae34c1408f45. Probe gold: 6cab75e6c8f6abee01bce55fd365896f3aa731963a1163b3afbb374044116dd9.
