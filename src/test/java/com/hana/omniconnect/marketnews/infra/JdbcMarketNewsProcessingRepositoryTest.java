package com.hana.omniconnect.marketnews.infra;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import com.hana.omniconnect.marketnews.application.MarketNewsProcessingJob;
import com.hana.omniconnect.marketnews.application.MarketNewsProcessingRepository;

@SpringBootTest(properties = {
        "omni-connect.alert.dedupe.mode=in-memory",
        "omni-connect.market.exchange-rate-cache.mode=in-memory",
        "omni-connect.market.foreign-ownership-cache.mode=in-memory"
})
class JdbcMarketNewsProcessingRepositoryTest {

    private static final Instant NOW = Instant.parse("2026-07-22T10:00:00Z");

    @Autowired
    private MarketNewsProcessingRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void deleteJobs() {
        jdbcTemplate.update("DELETE FROM market_news_processing_job");
    }

    @Test
    void enqueuesIdempotentlyAndRestoresAttemptAfterInfrastructureDeferral() {
        MarketNewsProcessingJob pending = new MarketNewsProcessingJob(
                "job-1", "duplicate-1", "한국 증시", "코스피 상승", "외국인 순매수",
                "https://news.example.com/market-1", NOW.minusSeconds(60), "PENDING", 0, null);

        assertThat(repository.enqueue(pending, NOW)).isTrue();
        assertThat(repository.enqueue(pending, NOW.plusSeconds(1))).isFalse();
        assertThat(repository.existsByDuplicateKey("duplicate-1")).isTrue();
        assertThat(repository.countOutstanding()).isEqualTo(1);
        assertThat(repository.findLatestPublishedAt()).contains(NOW.minusSeconds(60));

        MarketNewsProcessingJob claimed = repository.claimNext(NOW, Duration.ofMinutes(45)).orElseThrow();
        assertThat(claimed.attemptCount()).isEqualTo(1);
        repository.deferWithoutAttemptPenalty(
                claimed, "Qwen timeout", NOW.plus(Duration.ofMinutes(10)), NOW);

        MarketNewsProcessingJob reclaimed = repository
                .claimNext(NOW.plus(Duration.ofMinutes(10)), Duration.ofMinutes(45))
                .orElseThrow();
        assertThat(reclaimed.attemptCount()).isEqualTo(1);
    }
}
