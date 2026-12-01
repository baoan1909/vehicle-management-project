# Independent MAIN context fairness audit

Main has240 rows. Each of ACCENTED,UNACCENTED,TYPO,PARAPHRASE and SHORT has40 rows with empty context. CONTEXTUAL has40 rows:20 with one prior message (DAS/NOT) and20 empty (REV/AI). [Hashed metadata and assessments](evidence/batch-07/main-context-fairness-independent-audit.json) preserve the exact source revision.

Only REV01-6 and AIM10-6 lack a topic needed to justify their module-specific references. Both already expect CLARIFICATION: ask which action/object/function is involved without assuming reviews or AI documents. The other18 empty-context follow-up-labelled questions are self-contained; no missing-topic flag is assigned. Valid20 nonempty contexts remain preserved.

DAS02-4 and DAS06-4 are separate context-free PARAPHRASE oracles pending exact correction review. No dashboard topic may be inferred from their scenario IDs.

No context,question,gold or historical grade was changed. Empty context alone is not a defect; actual history testing requires genuine persisted conversation,not metadata labels. This is an oracle fairness/coverage audit,not product acceptance or a reason to inject expected answers or guessed history. No holdout was read.
