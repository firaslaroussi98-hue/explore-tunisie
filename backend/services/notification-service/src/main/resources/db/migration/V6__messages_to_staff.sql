-- Emails to the team when something needs a person. They are never shown on the site.
ALTER TABLE notification DROP CONSTRAINT notification_audience_check;
ALTER TABLE notification ADD CONSTRAINT notification_audience_check CHECK (audience IN ('TRAVELER', 'PROVIDER', 'STAFF'));

-- A hundred failures in an hour are one email with the number 100.
CREATE TABLE staff_alert (
    problem VARCHAR(32) PRIMARY KEY,
    waiting INTEGER     NOT NULL CHECK (waiting >= 0),
    told_at TIMESTAMPTZ
);
