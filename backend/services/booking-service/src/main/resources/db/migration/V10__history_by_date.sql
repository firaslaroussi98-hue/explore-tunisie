-- With millions of versions, the page of one old week took seconds: it was looked for from the newest one backwards.
CREATE INDEX idx_record_history_time ON record_history (valid_to, id);
