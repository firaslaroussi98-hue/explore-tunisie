-- Whose account is closed. identity-service decides; this is a copy. Nobody writes to them any more (ADR-0026).
CREATE TABLE account_closure (
    user_id UUID PRIMARY KEY,
    closed  BOOLEAN NOT NULL,
    version BIGINT  NOT NULL
);
