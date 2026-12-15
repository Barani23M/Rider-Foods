CREATE TABLE user_accounts (
    id VARCHAR(36) NOT NULL,
    full_name VARCHAR(80) NOT NULL,
    phone VARCHAR(10) NOT NULL,
    account_role VARCHAR(16) NOT NULL,
    registration_status VARCHAR(32) NOT NULL,
    identity_status VARCHAR(24) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT pk_user_accounts PRIMARY KEY (id),
    CONSTRAINT uk_user_accounts_phone_role UNIQUE (phone, account_role)
);
