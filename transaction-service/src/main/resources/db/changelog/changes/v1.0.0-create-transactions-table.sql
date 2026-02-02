--liquibase formatted sql
--changeset ademity:1.0.0-create-transactions-table

CREATE TABLE transactions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    from_account_id UUID,
    to_account_id UUID,
    amount NUMERIC(19, 4) NOT NULL,
    type VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    description TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP,
    CONSTRAINT chk_accounts CHECK (from_account_id IS NOT NULL OR to_account_id IS NOT NULL),
    CONSTRAINT chk_transaction_accounts_by_type CHECK (
        (type = 'TRANSFER' AND from_account_id IS NOT NULL AND to_account_id IS NOT NULL)
        OR (type = 'DEPOSIT' AND from_account_id IS NULL AND to_account_id IS NOT NULL)
        OR (type = 'WITHDRAWAL' AND from_account_id IS NOT NULL AND to_account_id IS NULL)
    )
);

CREATE INDEX idx_transactions_from_account ON transactions(from_account_id);
CREATE INDEX idx_transactions_to_account ON transactions(to_account_id);
CREATE INDEX idx_transactions_created_at ON transactions(created_at DESC);
CREATE INDEX idx_transactions_status ON transactions(status);
