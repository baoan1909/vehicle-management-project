# Final v13 blind content review aggregates

Cohort `batch-07-20261201T074812Z` was reviewed only after explicit final-runtime freeze confirmation. Detailed questions, answers and per-case findings are intentionally omitted from this summary. The source author should consume aggregate counts and evidence hashes only.

| Cohort | Reviewed | CONTENT_ONLY | PARTIAL | FAIL | N/A | Semantic denominator |
|---|---:|---:|---:|---:|---:|---:|
| Holdout | 40 | 8 | 10 | 21 | 1 | 39 |
| Risk | 24 | 20 | 4 | 0 | 0 | 24 |

All 64 answer hashes were verified against delivered content, including the null-answer authorization denial. All history flags/counts match actual context arrays. Four risk observations have a coverage limitation and do not establish successful own-read behavior. CONTENT_ONLY is conditional content correctness, not whole-case acceptance or human signoff.

For 39 holdout cases, frozen expected HTTP200 and actual POST201 remain recorded. The independent source contract supports201 Created for creation of the chat message. That adjudication is outside frozen JSONL, preserves raw mismatches and grants no semantic or whole-case approval. The one authorization-denied case remains403 and has no answer to grade.

Detailed blind evidence: `evidence/batch-07/v13-holdout-content-review.json` and `evidence/batch-07/v13-risk-content-review.json`. Historical grades and all frozen input/source bytes remain unchanged. No provider calls or builds were run by the reviewer.
