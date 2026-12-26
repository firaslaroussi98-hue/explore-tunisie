-- notification-service now needs to know which person is behind a provider, also when the event is long gone.
-- Every provider is announced once more, with the same version, so nobody who knows it already sees a change.
INSERT INTO outbox_event (id, aggregate_type, aggregate_id, event_type, payload, occurred_at, topic)
SELECT e.id, 'Provider', p.id::text, 'provider.updated.v1',
       jsonb_build_object('eventId', e.id, 'eventType', 'provider.updated.v1', 'schemaVersion', 1,
           'occurredAt', now(), 'aggregateId', p.id, 'aggregateVersion', p.version,
           'payload', jsonb_build_object('providerId', p.id, 'userId', u.keycloak_user_id,
               'businessName', p.business_name, 'status', p.status))::text,
       now(), 'identity.provider.v1'
  FROM provider_profile p
  JOIN user_profile u ON u.id = p.user_profile_id
 CROSS JOIN LATERAL (SELECT gen_random_uuid() AS id WHERE p.id IS NOT NULL) e
 WHERE p.status <> 'APPLICANT';
