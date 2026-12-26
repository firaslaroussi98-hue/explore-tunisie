-- An upload link works for a few minutes after the file was accepted or removed. The temporary place is
-- emptied once more when the link has expired.
ALTER TABLE provider_document ADD COLUMN upload_removed BOOLEAN NOT NULL DEFAULT false;
DROP INDEX idx_provider_document_unfinished;
CREATE INDEX idx_provider_document_to_clean ON provider_document (created_at)
    WHERE status <> 'READY' OR NOT upload_removed;

-- The public page says since when somebody is a provider, not since when they had a draft.
ALTER TABLE provider_profile ADD COLUMN approved_at TIMESTAMPTZ;
UPDATE provider_profile p SET approved_at = coalesce(
    (SELECT max(a.decided_at) FROM provider_application a
     WHERE a.provider_profile_id = p.id AND a.status = 'APPROVED'), p.updated_at)
WHERE p.status <> 'APPLICANT';
ALTER TABLE provider_profile ADD CHECK (status = 'APPLICANT' OR approved_at IS NOT NULL);
