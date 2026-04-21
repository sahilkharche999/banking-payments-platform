CREATE TABLE webhook_registrations (
    id         UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID         NOT NULL REFERENCES users(id),
    url        VARCHAR(2048) NOT NULL,
    secret     VARCHAR(255),
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE webhook_deliveries (
    id            UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    webhook_id    UUID        NOT NULL REFERENCES webhook_registrations(id),
    transfer_id   UUID        REFERENCES transfers(id),
    event         VARCHAR(50) NOT NULL,
    payload       JSONB       NOT NULL,
    status        VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                              CHECK (status IN ('PENDING','DELIVERED','FAILED')),
    attempts      INT         NOT NULL DEFAULT 0,
    next_retry_at TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_webhook_registrations_user ON webhook_registrations(user_id) WHERE active = TRUE;
CREATE INDEX idx_webhook_deliveries_retry   ON webhook_deliveries(status, next_retry_at)
    WHERE status IN ('PENDING','FAILED');
