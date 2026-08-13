CREATE TABLE market_news_processing_job (
    job_id VARCHAR(64) PRIMARY KEY,
    duplicate_key VARCHAR(64) NOT NULL,
    query_text VARCHAR(200) NOT NULL,
    title VARCHAR(1000) NOT NULL,
    snippet TEXT,
    original_url VARCHAR(1000) NOT NULL,
    published_at TIMESTAMP NOT NULL,
    status VARCHAR(20) NOT NULL,
    attempt_count INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMP NOT NULL,
    lease_token VARCHAR(64),
    lease_until TIMESTAMP,
    news_id VARCHAR(80),
    last_error VARCHAR(1000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_market_news_processing_duplicate UNIQUE (duplicate_key),
    CONSTRAINT ck_market_news_processing_status
        CHECK (status IN ('PENDING', 'PROCESSING', 'RETRY', 'READY', 'REJECTED', 'DEAD_LETTER'))
);

CREATE INDEX idx_market_news_processing_claim
    ON market_news_processing_job (status, next_attempt_at, attempt_count, published_at DESC);
