-- One topic per aggregate keeps its events in order. Empty: the event type is the topic (older events).
ALTER TABLE outbox_event ADD COLUMN topic VARCHAR(128);
