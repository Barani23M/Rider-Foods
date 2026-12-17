CREATE TABLE rider_availability (
    rider_id VARCHAR(36) NOT NULL,
    online BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT pk_rider_availability PRIMARY KEY (rider_id),
    CONSTRAINT fk_rider_availability_account FOREIGN KEY (rider_id) REFERENCES user_accounts (id)
);

CREATE TABLE delivery_jobs (
    id VARCHAR(80) NOT NULL,
    platform VARCHAR(24) NOT NULL,
    restaurant VARCHAR(120) NOT NULL,
    customer VARCHAR(80) NOT NULL,
    pickup_address VARCHAR(180) NOT NULL,
    drop_address VARCHAR(180) NOT NULL,
    items VARCHAR(500) NOT NULL,
    distance_km DOUBLE NOT NULL,
    estimated_minutes INT NOT NULL,
    payout INT NOT NULL,
    status VARCHAR(16) NOT NULL,
    received_at TIMESTAMP(6) NOT NULL,
    assigned_rider_id VARCHAR(36) NULL,
    completed_at TIMESTAMP(6) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_delivery_jobs PRIMARY KEY (id),
    CONSTRAINT fk_delivery_jobs_rider FOREIGN KEY (assigned_rider_id) REFERENCES user_accounts (id)
);

CREATE INDEX idx_delivery_jobs_status_received ON delivery_jobs (status, received_at);
CREATE INDEX idx_delivery_jobs_rider_status ON delivery_jobs (assigned_rider_id, status);

CREATE TABLE rider_job_declines (
    id VARCHAR(36) NOT NULL,
    job_id VARCHAR(80) NOT NULL,
    rider_id VARCHAR(36) NOT NULL,
    declined_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT pk_rider_job_declines PRIMARY KEY (id),
    CONSTRAINT uk_rider_job_declines_job_rider UNIQUE (job_id, rider_id),
    CONSTRAINT fk_rider_job_declines_job FOREIGN KEY (job_id) REFERENCES delivery_jobs (id),
    CONSTRAINT fk_rider_job_declines_rider FOREIGN KEY (rider_id) REFERENCES user_accounts (id)
);

CREATE TABLE marketplace_orders (
    id VARCHAR(80) NOT NULL,
    customer_name VARCHAR(80) NOT NULL,
    customer_phone VARCHAR(10) NOT NULL,
    restaurant VARCHAR(120) NOT NULL,
    items VARCHAR(500) NOT NULL,
    delivery_address VARCHAR(180) NOT NULL,
    total INT NOT NULL,
    status VARCHAR(24) NOT NULL,
    placed_at VARCHAR(40) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    rider_job_id VARCHAR(80) NULL,
    CONSTRAINT pk_marketplace_orders PRIMARY KEY (id),
    CONSTRAINT uk_marketplace_orders_rider_job UNIQUE (rider_job_id)
);

CREATE INDEX idx_marketplace_orders_customer_created ON marketplace_orders (customer_phone, created_at);

CREATE TABLE restaurant_availability (
    restaurant_id VARCHAR(64) NOT NULL,
    open BOOLEAN NOT NULL,
    CONSTRAINT pk_restaurant_availability PRIMARY KEY (restaurant_id)
);
