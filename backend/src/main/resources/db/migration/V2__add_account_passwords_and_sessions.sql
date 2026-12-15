ALTER TABLE user_accounts
    ADD COLUMN password_hash VARCHAR(60) NULL;

CREATE TABLE account_sessions (
    id VARCHAR(36) NOT NULL,
    account_id VARCHAR(36) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT pk_account_sessions PRIMARY KEY (id),
    CONSTRAINT uk_account_sessions_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_account_sessions_user_account FOREIGN KEY (account_id) REFERENCES user_accounts (id)
);

CREATE INDEX idx_account_sessions_expiry ON account_sessions (expires_at);
