CREATE TABLE users (
    id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    email         VARCHAR(255) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- Scope accounts to the owning user
ALTER TABLE accounts ADD COLUMN user_id UUID REFERENCES users(id);
CREATE INDEX idx_accounts_user_id ON accounts(user_id);
