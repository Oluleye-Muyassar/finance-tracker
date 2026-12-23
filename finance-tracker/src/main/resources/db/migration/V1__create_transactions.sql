
CREATE TABLE transactions (
    id UUID PRIMARY KEY,
    owner_id VARCHAR(120) NOT NULL,
    amount NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    currency VARCHAR(3) NOT NULL,
    description VARCHAR(240) NOT NULL,
    occurred_on DATE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_transactions_owner_date
    ON transactions (owner_id, occurred_on DESC, id);
