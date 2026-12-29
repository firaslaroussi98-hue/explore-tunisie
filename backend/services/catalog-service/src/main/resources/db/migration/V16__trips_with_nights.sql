-- Trips with nights (ADR-0030). Their programme, meals and pickup places are in the approved version, as JSON; the search needs only this.
ALTER TABLE activity ADD COLUMN nights INTEGER NOT NULL DEFAULT 0 CHECK (nights BETWEEN 0 AND 29);
CREATE INDEX idx_activity_nights ON activity (published_at DESC, id) WHERE nights > 0 AND status = 'PUBLISHED';

-- Nobody has sent a licence yet; identity-service announces it once it is checked.
ALTER TABLE provider_copy ADD COLUMN stays_allowed BOOLEAN NOT NULL DEFAULT false;
