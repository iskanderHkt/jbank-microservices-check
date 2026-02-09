--liquibase formatted sql
--changeset ademity:1.4.0-create-account-limits-table

CREATE TABLE account_limits
(
    id              UUID PRIMARY KEY        DEFAULT gen_random_uuid(),
    account_id      UUID           NOT NULL UNIQUE REFERENCES accounts (id) ON DELETE CASCADE,
    single_tx_limit DECIMAL(19, 2) NOT NULL DEFAULT 10000.00,
    daily_limit     DECIMAL(19, 2) NOT NULL DEFAULT 50000.00,
    currency        VARCHAR(3)     NOT NULL DEFAULT 'USD',
    created_at      TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP
);

CREATE INDEX idx_account_limits_account_id ON account_limits (account_id);