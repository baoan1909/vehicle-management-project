# Independent static review of v11

No P1/P2 was found in the reviewed v11 delta by static inspection. This is not semantic, runtime, human or whole-case approval. Exact source hashes and limits are in [the evidence JSON](evidence/batch-07/v11-independent-review.json).

## Guard safety

The added `đang ở trạng thái`, fixed anaphoric payment non-equivalence and bounded metric-description grammar retain personal/actor/digit/prior-claim gates and independent checking of later spans. The literal-zero counterexample is recognized only by two exact anchored halves. They contain no actor, personal, identifier or variable-amount slots. The special branch correctly avoids interpreting `minh` in `chứng minh` as an assistant actor; other generic branches retain that gate. No code fabricates tool success. Four new positive and six negative assertions were inspected; this reviewer ran no Java.

## Search and cache

AI upload and retry expansion is restricted to AI_ADMIN and used only for lexical retrieval. The original embedding/vector, tool arguments, tenant and scopes remain unchanged. The bound remains one original search plus up to three facet searches, with no extra embedding/provider call. Default retrieval-policyv8 separates cache entries through existing policy/threshold/index/scope/tenant checks. This delta does not lower thresholds or source guards.

## Broadcast source

`Giới hạn thu hồi thông báo sau công bố:` is a source-faithful label for the existing no-edit/no-cancel/no-delete rule and its display-order exception. It creates no recall capability. Authoring and canonical lines match actual BroadcastAnnouncementPolicy. The new test loads the real canonical document and checks that prohibition text survives the pack under existing budgets. It is stronger than keyword-only synthetic coverage, while still not reproducing future ingestion chunks or actual provider input.

## Evidence limits

Baseline and v10-smoke grades, main and probe inputs remain preserved. Main SHA:80fb2aa8c934e111dcc25a1cffe62684875fc0d1f692599ce943d3769fd06bf5. Probe SHA:6c29abea4855d94abed9d59ade99a80f17cb5b80508413bc598ba93bc098cb61. No holdout question/answer, environment, key, build or live service was accessed by this reviewer. Parent regression02 was active; its result is not independently claimed here.
