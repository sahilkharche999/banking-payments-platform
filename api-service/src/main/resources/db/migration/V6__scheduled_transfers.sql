CREATE TABLE scheduled_transfers (
    id                     UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    source_account_id      UUID        NOT NULL REFERENCES accounts(id),
    destination_account_id UUID        NOT NULL REFERENCES accounts(id),
    amount_paise           BIGINT      NOT NULL CHECK (amount_paise > 0),
    currency               VARCHAR(3)  NOT NULL DEFAULT 'INR',
    cron_expression        VARCHAR(100) NOT NULL,
    next_run_at            TIMESTAMPTZ NOT NULL,
    status                 VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
                                       CHECK (status IN ('ACTIVE','PAUSED','CANCELLED')),
    created_at             TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_scheduled_transfers_due ON scheduled_transfers(status, next_run_at)
    WHERE status = 'ACTIVE';
