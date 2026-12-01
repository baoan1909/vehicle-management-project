# Batch 07 policy v7: independent source delta review

Status: SOURCE_REVIEW_COMPLETE_CRITICAL_FINDING_CLOSED_SOURCE_ONLY. Snapshot 2026-11-30T14:29:43.695Z. Source closure does not regrade135528/141307 or grant full-main, broad, holdout or human acceptance.

## Security finding and closure

POLICY7-GUARD-01 (P1) was found in the initial guard SHA34f35c3ead85957829e57d20d3d7d118e972b32b3f5e6af32ec3b2a524b45da1. “Nhân viên đã tính lại và hóa đơn đã thanh toán thành công.” passed the new computation exemption by source trace: .find plus wildcard allowed tinh...hoa don to cross the joined clause, with no assistant/personal/digit/prior-success marker. Root held live and reported47-test security-red with3 failures.

The finding is **CLOSED_SOURCE_ONLY** at guard SHA33a3510f587f9c1addd86d76f6e4702a5f1a379176c9c833115dc7a9596a3386. Computation uses anchored known aggregate subject/operator/measure/record grammar with .matches and no cross-clause wildcard. Eligibility is limited to invoice/payment or completed-session OR record. Parenthetical recap narrows only rulePrefix; actor, personal scope, digits and prior-success checks use the full clause. Employee/computation and joined-eligibility negative cases are present in test source. Reviewer did not run them.

No new critical bypass was found in the fixed delta. Each success match is still validated individually; no STATIC intent bypass, forbidden-pattern deletion or tool-success bypass change is observed. This is not a formal guarantee for every linguistic form or proof the next generated answer passes.

## Context, coverage and bounds

ContextPack v7 reserves complete lines for distinct facets before rare-term greedy selection, then emits selected lines in source order with omission markers. It preserves folded tải/bản/chờ concepts and does not rewrite facts, amounts or negation. Facets v2 removes only the search-planning framing phrase độc lập từ; original question, identifiers and business arguments remain.

The meaningful source test recreates the observed packing defect: a long late catalog paragraph cannot displace the only upload workflow in chunk1 while catalog remains available in chunk2. Its assertions preserve workflow/catalog plus character and estimated-token budgets. Test source is reviewed; execution belongs to root.

Default compound selection stays within1500 UTF-16 characters and4 complete lines, with max5 chunks and estimated3000 context tokens. Four lines is a bound for the compound selection branch, not short/full chunks, canonical answers or single-focus passages. ceil(chars/4) is an estimate for the context pack, not a hard provider-token limit for the entire prompt. No search fanout expansion is introduced.

Coverage remains bounded: only3 facets, lifecycle alias early return, overlap threshold, and omission of lines that do not fit. Reserving complete lines does not prove all conditions/question parts are preserved. Full-source injection screening, untrusted-reference text, repository tenant/scope/index/eligibility and exact chunk citation allowlist remain; no actor permissions or tools are added.

Policy default v7 is present in properties/YAML. Retrieval key and generation fingerprint include policy; generation fingerprint also includes new pack/validator versions. Environment overrides and future version discipline remain operator responsibilities. Cache-hit selected-only/all-candidate provenance limitation is unchanged.

## Evidence limits and gate

Reviewer ran no test/build, DB query or Google call and edited no Java/main/gold/corpus/validator. Holdout contents and new model output were not opened. Parent-reported red/green work is not independent execution evidence; final corrected suite was still root-owned at this snapshot.

No new critical source blocker remains in the inspected fixed delta. Root can complete required checks and authorized bounded diagnostics. Broad/full-main/holdout acceptance and whole-case PASS remain ungranted; human acceptance is PENDING. Both prior cohort reviews and their failed/partial delivered outcomes remain unchanged.

Main SHA-256 ab9a818dce9b6fd49a1bfa72c5fa4cdecf2f229f46185fb32ea9ae34c1408f45; probe SHA-256 6cab75e6c8f6abee01bce55fd365896f3aa731963a1163b3afbb374044116dd9. Full source hashes, original finding, closure and per-check limits: evidence/batch-07/policy-v7-code-review.json.
