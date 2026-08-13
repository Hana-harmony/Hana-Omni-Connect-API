package com.hana.omniconnect.marketnews.application;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

public interface MarketNewsProcessingRepository {

    boolean enqueue(MarketNewsProcessingJob job, Instant now);

    boolean existsByDuplicateKey(String duplicateKey);

    int countOutstanding();

    Optional<Instant> findLatestPublishedAt();

    Optional<MarketNewsProcessingJob> claimNext(Instant now, Duration leaseDuration);

    void markReady(MarketNewsProcessingJob job, String newsId, Instant now);

    void markRejected(MarketNewsProcessingJob job, String reason, Instant now);

    void markDeadLetter(MarketNewsProcessingJob job, String reason, Instant now);

    void scheduleRetry(MarketNewsProcessingJob job, String reason, Instant nextAttemptAt, Instant now);

    void deferWithoutAttemptPenalty(
            MarketNewsProcessingJob job,
            String reason,
            Instant nextAttemptAt,
            Instant now);
}
