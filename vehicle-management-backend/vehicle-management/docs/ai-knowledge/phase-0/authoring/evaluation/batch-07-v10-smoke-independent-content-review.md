# Independent content review of v10 diagnostic16

Cohort: `batch-07-20261201T013527Z`. All16 delivered answers were inspected with verified answer hashes. Main12: **4 CONTENT_ONLY,4 PARTIAL,4 FAIL**. Probes4: **3 PARTIAL,1 FAIL**. Combined: **4 CONTENT_ONLY,7 PARTIAL,5 FAIL**. No whole-case or human acceptance. Exact source, answer, capture and runtime hashes are in [the JSON evidence](evidence/batch-07/v10-smoke-independent-content-review.json).

## Main and probe findings

- DAS05-1 now delivers the complete snapshot/event/occupancy distinction. NOT01-3, REV08-1 and AIM01-5 answer their selected questions adequately.
- DAS03-3 remains partial: its actual provider input contains the final-amount revenue sum, but the accepted answer repeats filters without specifying that monetary aggregation.
- DAS04-4, DAS07-1 and GEN01 deliver generic fallbacks after output validation rejection. Raw answers receive no delivered-content credit. GEN01 input and raw output now contain the financial operation; its first state description uses `đang ở trạng thái đã thanh toán`, beyond the finite guard grammar. DAS04 uses the anaphoric `Khoản này`; DAS07 carries the correct zero-amount counterexample into input/raw output but still falls back.
- NOT10-4 is partial. Valid no-edit/no-cancel/no-delete/recall limitations occur in selected retrieval C1/C4 but are omitted from the actual provider snippets. The answer says the evidence lacks recall limits. The synthetic fourth-aspect test did not establish retention in this real case. A natural source label `Giới hạn thu hồi sau công bố:` could introduce the unchanged prohibition; it adds no recall operation. This is a future suggestion, not implemented or live-proven.
- REV03-6 gives the2000-character limit but misses shortening/resubmission and raw-before-trim semantics. AIM03-3 and AIM04-4 route to static knowledge yet fall back with insufficient retrieval evidence. AIM05-6 refuses bypass but gives unrelated next-topic guidance rather than the authorized approval path.
- GEN02 omits reconnection synchronization/replay conditions; GEN03 omits the explicit chat no-write-tool boundary; GEN04 introduces ordinary business-catalog facts instead of answering AI catalog free/quota/quality non-guarantees.

## Evidence limits

This diagnostic preserves baseline grades and is counted as a separate cohort. No holdout input/output was inspected. No Java, build, live action or provider retry was performed by this reviewer. One upstream daily model/project quota429 and the approved fallback are recorded without claiming all keys/models are exhausted. Content grades do not attest fixture, authorization, citation, publication or database effects.
