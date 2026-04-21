-- Enable UUID generation
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- Accounts: no stored balance — always computed from ledger_entries
CREATE TABLE accounts (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_name  VARCHAR(255)     NOT NULL,
    currency    VARCHAR(3)       NOT NULL DEFAULT 'INR',
    status      VARCHAR(20)      NOT NULL DEFAULT 'ACTIVE'
                                 CHECK (status IN ('ACTIVE', 'SUSPENDED', 'CLOSED')),
    version     BIGINT           NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ      NOT NULL DEFAULT NOW()
);

-- Transfers: tracks Saga state
CREATE TABLE transfers (
    id                      UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    idempotency_key         VARCHAR(255) UNIQUE NOT NULL,
    source_account_id       UUID         NOT NULL REFERENCES accounts(id),
    destination_account_id  UUID         NOT NULL REFERENCES accounts(id),
    amount                  BIGINT       NOT NULL CHECK (amount > 0),
    currency                VARCHAR(3)   NOT NULL DEFAULT 'INR',
    status                  VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                                         CHECK (status IN ('PENDING','PROCESSING','COMPLETED','FAILED','REVERSED')),
    failure_reason          TEXT,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- Ledger entries: double-entry bookkeeping (immutable audit trail)
-- Every transfer creates exactly 2 rows: 1 DEBIT + 1 CREDIT
CREATE TABLE ledger_entries (
    id           UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id   UUID        NOT NULL REFERENCES accounts(id),
    transfer_id  UUID        NOT NULL REFERENCES transfers(id),
    entry_type   VARCHAR(10) NOT NULL CHECK (entry_type IN ('DEBIT', 'CREDIT')),
    amount       BIGINT      NOT NULL CHECK (amount > 0),
    currency     VARCHAR(3)  NOT NULL,
    description  TEXT,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Audit log: immutable record of every state change
CREATE TABLE audit_log (
    id           UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    entity_type  VARCHAR(50) NOT NULL,
    entity_id    UUID        NOT NULL,
    action       VARCHAR(50) NOT NULL,
    actor        VARCHAR(255) NOT NULL DEFAULT 'system',
    before_value JSONB,
    after_value  JSONB,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Indexes for query performance
CREATE INDEX idx_ledger_account_id   ON ledger_entries(account_id);
CREATE INDEX idx_ledger_transfer_id  ON ledger_entries(transfer_id);
CREATE INDEX idx_ledger_created_at   ON ledger_entries(account_id, created_at DESC);
CREATE INDEX idx_transfers_source    ON transfers(source_account_id);
CREATE INDEX idx_transfers_dest      ON transfers(destination_account_id);
CREATE INDEX idx_transfers_status    ON transfers(status);
CREATE INDEX idx_audit_entity        ON audit_log(entity_type, entity_id);

-- Trigger: auto-update transfers.updated_at
CREATE OR REPLACE FUNCTION update_updated_at()
RETURNS TRIGGER AS $$
BEGIN NEW.updated_at = NOW(); RETURN NEW; END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER transfers_updated_at
    BEFORE UPDATE ON transfers
    FOR EACH ROW EXECUTE FUNCTION update_updated_at();
