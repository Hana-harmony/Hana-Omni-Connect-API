ALTER TABLE news_processing_job
    DROP CONSTRAINT IF EXISTS ck_news_processing_status;

ALTER TABLE news_processing_job
    ADD CONSTRAINT ck_news_processing_status
        CHECK (status IN ('PENDING', 'PROCESSING', 'RETRY', 'READY', 'REJECTED', 'DEAD_LETTER'));

ALTER TABLE disclosure_processing_job
    DROP CONSTRAINT IF EXISTS ck_disclosure_processing_status;

ALTER TABLE disclosure_processing_job
    ADD CONSTRAINT ck_disclosure_processing_status
        CHECK (status IN ('PENDING', 'PROCESSING', 'RETRY', 'READY', 'REJECTED', 'DEAD_LETTER'));

UPDATE news_processing_job
SET status = 'DEAD_LETTER',
    lease_token = NULL,
    lease_until = NULL,
    updated_at = CURRENT_TIMESTAMP
WHERE status = 'RETRY'
  AND attempt_count >= 5
  AND LOWER(COALESCE(last_error, '')) NOT LIKE '%circuit%'
  AND LOWER(COALESCE(last_error, '')) NOT LIKE '%timeout%'
  AND LOWER(COALESCE(last_error, '')) NOT LIKE '%connection%'
  AND LOWER(COALESCE(last_error, '')) NOT LIKE '%503%'
  AND LOWER(COALESCE(last_error, '')) NOT LIKE '%502%'
  AND LOWER(COALESCE(last_error, '')) NOT LIKE '%429%'
  AND LOWER(COALESCE(last_error, '')) NOT LIKE '%unavailable%';

UPDATE disclosure_processing_job
SET status = 'DEAD_LETTER',
    lease_token = NULL,
    lease_until = NULL,
    updated_at = CURRENT_TIMESTAMP
WHERE status = 'RETRY'
  AND attempt_count >= 5
  AND LOWER(COALESCE(last_error, '')) NOT LIKE '%circuit%'
  AND LOWER(COALESCE(last_error, '')) NOT LIKE '%timeout%'
  AND LOWER(COALESCE(last_error, '')) NOT LIKE '%connection%'
  AND LOWER(COALESCE(last_error, '')) NOT LIKE '%503%'
  AND LOWER(COALESCE(last_error, '')) NOT LIKE '%502%'
  AND LOWER(COALESCE(last_error, '')) NOT LIKE '%429%'
  AND LOWER(COALESCE(last_error, '')) NOT LIKE '%unavailable%';
