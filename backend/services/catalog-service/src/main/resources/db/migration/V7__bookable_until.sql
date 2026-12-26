-- Booking closes some hours before a session starts, so the date filter must not show it any longer.
ALTER TABLE session_copy ADD COLUMN booking_closes_at TIMESTAMPTZ;
UPDATE session_copy SET booking_closes_at = start_at - interval '12 hours';
ALTER TABLE session_copy ALTER COLUMN booking_closes_at SET NOT NULL;

-- Staff may lower the largest group after a session was opened. The filter then needs to know how many places are taken.
ALTER TABLE session_copy ADD COLUMN reserved INTEGER NOT NULL DEFAULT 0;

-- The first API accepted any text here. It would not fit where booking-service keeps the policy.
UPDATE activity SET cancellation_policy_code = NULL WHERE cancellation_policy_code NOT IN ('FLEXIBLE', 'MODERATE', 'STRICT');

-- booking-service keeps a copy of public activities now. Those published before are announced once.
INSERT INTO outbox_event (id, aggregate_type, aggregate_id, event_type, payload, occurred_at, topic)
SELECT e.id, 'Activity', a.id::text, 'activity.updated.v1',
       jsonb_build_object('eventId', e.id, 'eventType', 'activity.updated.v1', 'schemaVersion', 1,
           'occurredAt', now(), 'aggregateId', a.id, 'aggregateVersion', a.version,
           'payload', jsonb_build_object('activityId', a.id, 'providerId', a.provider_id, 'status', a.status,
               'title', a.title, 'categoryId', a.category_id, 'destinationId', a.destination_id,
               'durationMinutes', a.duration_minutes, 'minParticipants', a.min_participants,
               'maxParticipants', a.max_participants, 'priceAmount', a.price_amount,
               'priceCurrency', a.price_currency, 'cancellationPolicy', a.cancellation_policy_code))::text,
       now(), 'catalog.activity.v1'
  FROM activity a
 CROSS JOIN LATERAL (SELECT gen_random_uuid() AS id WHERE a.id IS NOT NULL) e
 WHERE a.live_revision_id IS NOT NULL;
