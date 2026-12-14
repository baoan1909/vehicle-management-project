-- COP-45: the consolidated seed marks PRICE_RULE_SETUP as DRAFT while its
-- current version 2 already has published_at. Repair only that inconsistent
-- parent metadata, retaining all versions, content, audiences and progress.
-- An append-only correction also fixes fresh installs without changing any
-- previously applied Flyway checksum. INACTIVE/ARCHIVED guides stay unchanged.
UPDATE notification.user_guides guide
SET status = 'PUBLISHED',
    lock_version = guide.lock_version + 1,
    updated_at = now()
WHERE guide.code = 'PRICE_RULE_SETUP'
  AND guide.status = 'DRAFT'
  AND EXISTS (
      SELECT 1
      FROM notification.user_guide_versions version
      WHERE version.guide_id = guide.guide_id
        AND version.version_number = guide.current_version
        AND version.published_at IS NOT NULL
  );
