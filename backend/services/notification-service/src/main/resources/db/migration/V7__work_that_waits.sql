-- What every service counted last, and who was told today (ADR-0028).
CREATE TABLE waiting_work (
    service    VARCHAR(64) NOT NULL,
    work       VARCHAR(32) NOT NULL,
    waiting    INTEGER     NOT NULL CHECK (waiting >= 0),
    counted_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (service, work)
);

CREATE TABLE staff_digest (
    role    VARCHAR(32) PRIMARY KEY,
    sent_on DATE        NOT NULL
);
