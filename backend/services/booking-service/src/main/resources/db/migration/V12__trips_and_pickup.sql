-- Trips with nights, more time before the start, and pickup (ADR-0030).
ALTER TABLE activity_copy
    ADD COLUMN nights       INTEGER NOT NULL DEFAULT 0,
    -- Empty for the usual time.
    ADD COLUMN notice_hours INTEGER,
    ADD COLUMN pickup       JSONB   NOT NULL DEFAULT '[]';
ALTER TABLE provider_copy ADD COLUMN stays_allowed BOOLEAN NOT NULL DEFAULT false;

ALTER TABLE booking
    ADD COLUMN pickup_place          VARCHAR(120),
    ADD COLUMN pickup_minutes_before INTEGER,
    -- Erased with the name and the phone.
    ADD COLUMN pickup_address        VARCHAR(300),
    ADD CONSTRAINT booking_pickup CHECK ((pickup_place IS NULL) = (pickup_minutes_before IS NULL)
        AND (pickup_address IS NULL OR pickup_place IS NOT NULL));

DROP TRIGGER booking_history ON booking;
CREATE TRIGGER booking_history AFTER UPDATE OR DELETE ON booking
    FOR EACH ROW EXECUTE FUNCTION keep_history('id', 'contact_name', 'contact_phone', 'pickup_address');
