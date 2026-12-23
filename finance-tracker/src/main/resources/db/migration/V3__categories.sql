CREATE TABLE categories (
    id UUID PRIMARY KEY,
    owner_id VARCHAR(120) NOT NULL,
    name VARCHAR(80) NOT NULL,

    CONSTRAINT uq_category_owner_name UNIQUE (owner_id, name)
);

ALTER TABLE transactions
    ADD COLUMN category_id UUID REFERENCES categories(id);

CREATE INDEX idx_transactions_owner_category
    ON transactions(owner_id, category_id);
