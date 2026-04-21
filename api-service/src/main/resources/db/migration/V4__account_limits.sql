-- Per-account transaction guards — defaults are generous for dev/demo
ALTER TABLE accounts
    ADD COLUMN daily_limit_paise  BIGINT NOT NULL DEFAULT 1000000,
    ADD COLUMN per_tx_limit_paise BIGINT NOT NULL DEFAULT 500000;
