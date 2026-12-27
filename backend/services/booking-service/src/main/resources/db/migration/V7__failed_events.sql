-- Events that this service could not handle, with everything that is needed to handle them again.
CREATE TABLE failed_event (
    id        UUID PRIMARY KEY,
    topic     VARCHAR(255) NOT NULL,
    event_key TEXT,
    payload   TEXT         NOT NULL,
    error     VARCHAR(1000) NOT NULL,
    attempts  INTEGER      NOT NULL DEFAULT 1,
    status    VARCHAR(16)  NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'HANDLED', 'GIVEN_UP')),
    failed_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    closed_at TIMESTAMPTZ,
    CONSTRAINT closed_when_decided CHECK ((status = 'OPEN') = (closed_at IS NULL))
);

CREATE INDEX idx_failed_event_open ON failed_event (failed_at) WHERE status = 'OPEN';
