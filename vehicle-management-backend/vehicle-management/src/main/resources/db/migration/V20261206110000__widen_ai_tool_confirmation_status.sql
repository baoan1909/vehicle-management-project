-- AWAITING_CONFIRMATION is a valid 21-character status; keep the existing
-- confirmation lifecycle and CHECK constraint while allowing it to persist.
ALTER TABLE ai.ai_tool_calls
    ALTER COLUMN status TYPE character varying(32);
