package com.hana.omniconnect.marketnews.application;

import java.time.Instant;

public record MarketNewsProcessingJob(
        String jobId,
        String duplicateKey,
        String query,
        String title,
        String snippet,
        String originalUrl,
        Instant publishedAt,
        String status,
        int attemptCount,
        String leaseToken) {
}
