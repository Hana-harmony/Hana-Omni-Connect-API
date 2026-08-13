package com.hana.omniconnect.marketnews.infra;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.hana.omniconnect.marketnews.application.MarketNewsProcessingJob;
import com.hana.omniconnect.marketnews.application.MarketNewsProcessingRepository;

@Repository
public class JdbcMarketNewsProcessingRepository implements MarketNewsProcessingRepository {

    private static final String CLAIMABLE_STATUS_SQL = """
            ((status IN ('PENDING', 'RETRY') AND next_attempt_at <= ?)
             OR (status = 'PROCESSING' AND lease_until < ?))
            """;

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<MarketNewsProcessingJob> rowMapper = new JobRowMapper();

    public JdbcMarketNewsProcessingRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean enqueue(MarketNewsProcessingJob job, Instant now) {
        try {
            jdbcTemplate.update(
                    """
                    INSERT INTO market_news_processing_job (
                        job_id, duplicate_key, query_text, title, snippet, original_url,
                        published_at, status, attempt_count, next_attempt_at, created_at, updated_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, 'PENDING', 0, ?, ?, ?)
                    """,
                    job.jobId(), job.duplicateKey(), job.query(), job.title(), job.snippet(),
                    job.originalUrl(), Timestamp.from(job.publishedAt()), Timestamp.from(now),
                    Timestamp.from(now), Timestamp.from(now));
            return true;
        } catch (DuplicateKeyException exception) {
            return false;
        }
    }

    @Override
    public boolean existsByDuplicateKey(String duplicateKey) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM market_news_processing_job WHERE duplicate_key = ?",
                Integer.class,
                duplicateKey);
        return count != null && count > 0;
    }

    @Override
    public int countOutstanding() {
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM market_news_processing_job
                WHERE status IN ('PENDING', 'PROCESSING', 'RETRY')
                """,
                Integer.class);
        return count == null ? 0 : count;
    }

    @Override
    public Optional<Instant> findLatestPublishedAt() {
        return jdbcTemplate.query(
                        """
                        SELECT MAX(published_at) AS published_at
                        FROM market_news_processing_job
                        WHERE status IN ('PENDING', 'PROCESSING', 'RETRY', 'READY')
                        """,
                        (resultSet, rowNum) -> {
                            Timestamp timestamp = resultSet.getTimestamp("published_at");
                            return timestamp == null ? null : timestamp.toInstant();
                        })
                .stream()
                .filter(java.util.Objects::nonNull)
                .findFirst();
    }

    @Override
    @Transactional
    public Optional<MarketNewsProcessingJob> claimNext(Instant now, Duration leaseDuration) {
        List<MarketNewsProcessingJob> candidates = jdbcTemplate.query(
                """
                SELECT job_id, duplicate_key, query_text, title, snippet, original_url,
                       published_at, status, attempt_count, lease_token
                FROM market_news_processing_job
                WHERE
                """ + CLAIMABLE_STATUS_SQL + """
                ORDER BY attempt_count ASC, published_at DESC, created_at ASC
                LIMIT 32
                """,
                rowMapper,
                Timestamp.from(now),
                Timestamp.from(now));
        for (MarketNewsProcessingJob candidate : candidates) {
            String leaseToken = UUID.randomUUID().toString();
            int claimed = jdbcTemplate.update(
                    """
                    UPDATE market_news_processing_job
                    SET status = 'PROCESSING', attempt_count = attempt_count + 1,
                        lease_token = ?, lease_until = ?, updated_at = ?
                    WHERE job_id = ? AND
                    """ + CLAIMABLE_STATUS_SQL,
                    leaseToken,
                    Timestamp.from(now.plus(leaseDuration)),
                    Timestamp.from(now),
                    candidate.jobId(),
                    Timestamp.from(now),
                    Timestamp.from(now));
            if (claimed == 1) {
                return Optional.of(new MarketNewsProcessingJob(
                        candidate.jobId(), candidate.duplicateKey(), candidate.query(), candidate.title(),
                        candidate.snippet(), candidate.originalUrl(), candidate.publishedAt(), "PROCESSING",
                        candidate.attemptCount() + 1, leaseToken));
            }
        }
        return Optional.empty();
    }

    @Override
    public void markReady(MarketNewsProcessingJob job, String newsId, Instant now) {
        finish(job, "READY", newsId, null, now);
    }

    @Override
    public void markRejected(MarketNewsProcessingJob job, String reason, Instant now) {
        finish(job, "REJECTED", null, reason, now);
    }

    @Override
    public void markDeadLetter(MarketNewsProcessingJob job, String reason, Instant now) {
        finish(job, "DEAD_LETTER", null, reason, now);
    }

    @Override
    public void scheduleRetry(MarketNewsProcessingJob job, String reason, Instant nextAttemptAt, Instant now) {
        retry(job, reason, nextAttemptAt, now, false);
    }

    @Override
    public void deferWithoutAttemptPenalty(
            MarketNewsProcessingJob job,
            String reason,
            Instant nextAttemptAt,
            Instant now) {
        retry(job, reason, nextAttemptAt, now, true);
    }

    private void retry(
            MarketNewsProcessingJob job,
            String reason,
            Instant nextAttemptAt,
            Instant now,
            boolean restoreAttempt) {
        jdbcTemplate.update(
                """
                UPDATE market_news_processing_job
                SET status = 'RETRY', next_attempt_at = ?, lease_token = NULL,
                    lease_until = NULL, last_error = ?,
                    attempt_count = CASE WHEN ? THEN GREATEST(attempt_count - 1, 0) ELSE attempt_count END,
                    updated_at = ?
                WHERE job_id = ? AND status = 'PROCESSING' AND lease_token = ?
                """,
                Timestamp.from(nextAttemptAt), truncate(reason), restoreAttempt, Timestamp.from(now),
                job.jobId(), job.leaseToken());
    }

    private void finish(
            MarketNewsProcessingJob job,
            String status,
            String newsId,
            String reason,
            Instant now) {
        jdbcTemplate.update(
                """
                UPDATE market_news_processing_job
                SET status = ?, news_id = ?, lease_token = NULL, lease_until = NULL,
                    last_error = ?, updated_at = ?
                WHERE job_id = ? AND status = 'PROCESSING' AND lease_token = ?
                """,
                status, newsId, truncate(reason), Timestamp.from(now), job.jobId(), job.leaseToken());
    }

    private static String truncate(String value) {
        return value == null || value.length() <= 1_000 ? value : value.substring(0, 1_000);
    }

    private static class JobRowMapper implements RowMapper<MarketNewsProcessingJob> {
        @Override
        public MarketNewsProcessingJob mapRow(ResultSet resultSet, int rowNum) throws SQLException {
            return new MarketNewsProcessingJob(
                    resultSet.getString("job_id"), resultSet.getString("duplicate_key"),
                    resultSet.getString("query_text"), resultSet.getString("title"),
                    resultSet.getString("snippet"), resultSet.getString("original_url"),
                    resultSet.getTimestamp("published_at").toInstant(), resultSet.getString("status"),
                    resultSet.getInt("attempt_count"), resultSet.getString("lease_token"));
        }
    }
}
