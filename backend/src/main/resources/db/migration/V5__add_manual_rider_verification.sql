CREATE TABLE rider_verification_submissions (
    id VARCHAR(36) NOT NULL,
    rider_id VARCHAR(36) NOT NULL,
    document_type VARCHAR(16) NOT NULL,
    selfie_content_type VARCHAR(32) NOT NULL,
    document_content_type VARCHAR(32) NOT NULL,
    selfie_ciphertext MEDIUMBLOB NULL,
    document_ciphertext MEDIUMBLOB NULL,
    status VARCHAR(24) NOT NULL,
    consent_at TIMESTAMP(6) NOT NULL,
    consent_version VARCHAR(24) NOT NULL,
    submitted_at TIMESTAMP(6) NOT NULL,
    reviewed_at TIMESTAMP(6) NULL,
    reviewed_by VARCHAR(80) NULL,
    review_note VARCHAR(300) NULL,
    contact_confirmed BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT pk_rider_verification_submissions PRIMARY KEY (id),
    CONSTRAINT fk_rider_verification_submissions_rider FOREIGN KEY (rider_id) REFERENCES user_accounts (id)
);

CREATE INDEX idx_rider_verification_status_submitted
    ON rider_verification_submissions (status, submitted_at);
CREATE INDEX idx_rider_verification_rider_submitted
    ON rider_verification_submissions (rider_id, submitted_at);

CREATE TABLE manual_review_admin_sessions (
    id VARCHAR(36) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT pk_manual_review_admin_sessions PRIMARY KEY (id),
    CONSTRAINT uk_manual_review_admin_sessions_token UNIQUE (token_hash)
);

CREATE INDEX idx_manual_review_admin_sessions_expiry
    ON manual_review_admin_sessions (expires_at);
