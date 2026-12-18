-- Seed configurations before the first provider catalog sync on a fresh database.
-- Try the models that passed live generation before the older alternatives.
INSERT INTO ai.ai_model_configurations (
    provider,
    use_case,
    model_id,
    api_version,
    priority,
    rollout_percentage,
    status,
    free_tier_approved
)
SELECT 'GEMINI', 'SUPPORT_CHAT', seed.model_id, 'v1beta', seed.priority, 0, 'FALLBACK', true
FROM (VALUES
    ('gemini-3.1-flash-lite', 20),
    ('gemini-3.5-flash-lite', 30),
    ('gemini-3-flash-preview', 40),
    ('gemini-3.5-flash', 50),
    ('gemini-2.5-flash-lite', 60),
    ('gemini-2.5-flash', 70)
) AS seed(model_id, priority)
WHERE NOT EXISTS (
    SELECT 1
    FROM ai.ai_model_configurations AS existing
    WHERE existing.provider = 'GEMINI'
      AND existing.use_case = 'SUPPORT_CHAT'
      AND existing.model_id = seed.model_id
);
