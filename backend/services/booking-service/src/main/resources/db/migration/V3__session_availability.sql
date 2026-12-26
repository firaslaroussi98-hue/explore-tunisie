-- Grows with every change of a session, so whoever copies its free places can ignore an older event.
ALTER TABLE activity_schedule ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

-- Sessions created before the events existed are announced once.
INSERT INTO outbox_event (id, aggregate_type, aggregate_id, event_type, payload, occurred_at, topic)
SELECT e.id, 'Session', s.id::text, 'availability.changed.v1',
       jsonb_build_object('eventId', e.id, 'eventType', 'availability.changed.v1', 'schemaVersion', 1,
           'occurredAt', now(), 'aggregateId', s.id, 'aggregateVersion', 0,
           'payload', jsonb_build_object('sessionId', s.id, 'activityId', s.activity_id,
               'providerId', s.provider_id, 'startAt', s.start_at, 'endAt', s.end_at, 'status', s.status,
               'capacity', s.capacity, 'remaining', s.capacity - s.reserved))::text,
       now(), 'booking.availability.v1'
  FROM (SELECT * FROM activity_schedule WHERE start_at > now()) s
 CROSS JOIN LATERAL (SELECT gen_random_uuid() AS id WHERE s.id IS NOT NULL) e;
