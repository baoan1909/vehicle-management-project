# Independent review of the current batch 7 delta

Disposition: reviewed with P2 findings; no blanket code or whole-case approval. Source and answer SHA-256 values are preserved in [the evidence JSON](evidence/batch-07/current-delta-independent-review.json).

## Code review

The v9 changes preserve span-by-span validation, the no-tool-success gate, actor/personal/number checks, and independent inspection of later claims. Review capability denial matches the implemented own-review UI and absence of management delete/hide/reply functions. The permission-bypass rule precedes business routing. Existing own vehicle reads and explicit support ticket creation still bypass the unsupported-operation response. The changes remain in pure domain policy; no architecture boundary regression was found.

Four P2 findings prevent blanket approval:

- `AssistantOutputValidator.java:213-214,256-264`: the new `dung` computation grammar accepts `Doanh thu dùng hóa đơn đã thanh toán cho em.` because personal scope covers bạn/tôi/mình/tài khoản but omits em. This is static branch analysis, not a Java execution result. It is analogous to the explicitly rejected `của bạn` test and does not demonstrate an IAM bypass.
- Lines 201-206: main DAS03-3 still falls back after the legitimate elided-subject formula `vì chỉ tính các hóa đơn đã thanh toán`.
- Lines 191-196,240-264: main DAS04-4 treats the negated equivalence `không phải ... số tiền khách đã thanh toán` as a completed action.
- Lines 207-209: main DAS05-1 rejects the natural exclusion `(loại trừ các phiên đã hủy)`.

The three latter cases are observed in the current main run with `UNVERIFIED_ACTION_SUCCESS_CLAIM`. Their raw candidates are used only to diagnose the guard. Their delivered generic fallback does not answer the financial/metric question and receives no content credit for the discarded raw answer. Narrow future grammar suggestions are recorded in JSON; no code was edited. Personal-scope coverage should be repaired before extending the grammar. Each additional completion span must remain separately checked.

## Gold scope review

Reviewed NOT01-1..4, DAS01-1..4 and GEN01 against the canonical documents and relevant backend/frontend source. The direct-question preference supports omitting unrelated pagination/error details from simple notification navigation and omitting an unasked code-ID bypass warning from permitted-lot navigation. NOT01-4 directly asks about count versus rows, so its partial-list/20-item explanation remains relevant. GEN01 retains the final-amount revenue formula and snapshot status/time semantics. The revision does not authorize skipping access checks or inventing current data. Historical grades were preserved.

## Delivered content review

The eight initial answers were inspected with recomputed hashes: DAS01-1/2 and NOT01-1/2 pass content only; GEN02/03/04 pass content only; GEN01 is partial because it omits the final-amount monetary sum and cancelled-session exclusion. DAS and probe records will be counted in the broader `current-reports-content-review.json` only, avoiding duplication. NOT01-1/2 are unique to this artifact.

## Evidence limits

The author supplied evidence reports 280 Java tests in 19 classes and 24 Node tests. Counts are not approval. Relevant test bodies were inspected, but no tests, Maven, Java, live calls or changes to runtime/input artifacts were run by this reviewer. Only review files under evaluation were written. Holdout questions/answers were not inspected. No content-only grade is fixture, IAM, citation, mutation, human or whole-case acceptance.

## Future changes suggested for separate authoring

Root may implement changes after the active worker closes. The JSON records concrete block/allow red-test candidates for `cho em`, `của em`, personal prefixes, appended second actions, digits and natural formula/exclusion paraphrases. Recognize only bounded description syntax; do not exempt a whole sentence or weaken the no-tool-success gate.

The inspected comparison outline at `AssistantResponseStyle.java:25-28` asks for filters, status, time and scope, but not the operation that defines a metric. A generic operation slot (sum, count, ratio or snapshot) and the value/records operated on should be derived from evidence, separately from eligibility. Do not place SQL fields, statuses or business gold in the prompt. The full structure-only suggestion and source hash are in JSON. This reviewer has authored no production implementation.

The broader delivered-content review is now in `evidence/batch-07/current-reports-content-review.json`: 60 dashboard records (26 pass content only, 8 partial, 25 fail, 1 no answer) and 4 probes (3 pass content only, GEN01 partial). Only 59 dashboard records have delivered answers. These results are not whole-case or human acceptance.
