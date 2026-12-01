# Independent static review of final v12

No open P1/P2 was found in the final reviewed v12 delta by static inspection. The query-planning P2 found during review is preserved as resolved. Exact hashes, source refs and limitations are in [the evidence JSON](evidence/batch-07/v12-independent-review.json).

## Query-planning recheck

The initial change filled all three search slots with upload variants and lost explicit index/catalog aspects. Final KnowledgeQueryFacets.java:17-31 caches requested aspects and suppresses full upload expansion only for nonempty mixed workflow aspects. The reported upload+index+catalog case keeps its requested facets, while a simple job question mentioning chờ duyệt retains its retry query. The original query-slot regression and intermediate overbroad suppressor are resolved in the inspected final source. Final facets SHA is1cb9f48566124b336653694947010ed928be21f9dec875e7f966e1fa23ed644c.

## Guard and source assessment

Generic document-state rules match original accented text, preserving bản versus bạn/ASCIIban. Per-span actor/personal/digit/prior-claim gates remain, and subsequent completion spans are checked independently. Standalone aggregation requires operator, quantity and invoice set; bare completion cannot match. The zero counterexample keeps two anchored impersonal literal-zero halves. No tool success is fabricated. Six positive and eight negative assertions were inspected, not executed by this reviewer. The corrected ASCII-entity negative keeps accented đã; it does not claim new ASCII completion detection.

AI short queries remain restricted to AI_ADMIN; vectors/scopes/thresholds and the max-three facet bound are unchanged. Cache defaultv9 retains existing separation. The reports FAQ's final-amount sum, paid-state/time and no-extra-type/direct-refund-subtraction statements match InvoiceRepository.java:49. Prior invented deposit/unsettled exclusions remain unsupported.

## Limits

No Java/build/provider action or holdout question/answer was accessed. Parent Maven32683 was active; its result is not independently claimed. Baseline, v10 and v11 grades remain preserved; main/probe inputs are unchanged. This review does not grant semantic, new-runtime, human or whole-case approval.

## History metadata correction

The later harness-only change at lines482-494 was independently inspected: the persistence loop is unchanged; the flag/count now reflect actual context iterations and empty context is labelled NO_PRECEDING_MESSAGES. No case-ID/topic inference was added. Harness SHA is cb797b16b764cd4def6c39fb47fe89c0c14b6cda255222c1299aa14265d9d740. The pre-change857-test suite is not claimed as execution proof of this later metadata correction; its new runtime fingerprint will be checked separately.
