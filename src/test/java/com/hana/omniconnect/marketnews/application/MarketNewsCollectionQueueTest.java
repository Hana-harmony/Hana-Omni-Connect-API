package com.hana.omniconnect.marketnews.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.hana.omniconnect.alert.domain.AlertSummaryLines;
import com.hana.omniconnect.config.MarketNewsCollectionProperties;
import com.hana.omniconnect.market.application.StockMasterRepository;
import com.hana.omniconnect.marketnews.domain.MarketNewsEvent;
import com.hana.omniconnect.provider.ai.HannahAiAnalysisClient;
import com.hana.omniconnect.provider.news.NaverNewsArticle;
import com.hana.omniconnect.provider.news.NaverNewsClient;
import com.hana.omniconnect.provider.news.OriginalArticleClient;

class MarketNewsCollectionQueueTest {

    private static final Instant NOW = Instant.parse("2026-07-06T00:00:00Z");
    private final NaverNewsClient naverNewsClient = mock(NaverNewsClient.class);
    private final OriginalArticleClient originalArticleClient = mock(OriginalArticleClient.class);
    private final MarketNewsEventRepository eventRepository = mock(MarketNewsEventRepository.class);
    private final MarketNewsProcessingRepository processingRepository = mock(MarketNewsProcessingRepository.class);
    private final HannahAiAnalysisClient hannahAiAnalysisClient = mock(HannahAiAnalysisClient.class);
    private final StockMasterRepository stockMasterRepository = mock(StockMasterRepository.class);
    private final MarketNewsCollectionService service = new MarketNewsCollectionService(
            naverNewsClient,
            originalArticleClient,
            eventRepository,
            processingRepository,
            new MarketNewsCollectionProperties(true, 600_000, 60_000, 5, List.of("한국 증시")),
            hannahAiAnalysisClient,
            stockMasterRepository,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void configuredCollectionQueuesCandidateWithoutDownloadingBodyOrCallingQwen() {
        NaverNewsArticle article = new NaverNewsArticle(
                "코스피, 외국인 순매수에 상승",
                "한국 증시에서 외국인이 대형주를 순매수해 지수가 상승했다.",
                "https://news.example.com/market-1",
                NOW.minusSeconds(60));
        when(naverNewsClient.search("한국 증시", 25)).thenReturn(List.of(article));
        when(processingRepository.enqueue(any(), any())).thenReturn(true);

        MarketNewsCollectionResult result = service.collectConfiguredQueries();

        assertThat(result.storedCount()).isEqualTo(1);
        assertThat(result.events()).isEmpty();
        verify(processingRepository).enqueue(any(), any());
        verify(originalArticleClient, never()).fetch(any());
        verify(hannahAiAnalysisClient, never()).analyze(any());
    }

    @Test
    void marksQueuedJobReadyWhenCompletedEventAlreadyExists() {
        MarketNewsProcessingJob job = new MarketNewsProcessingJob(
                "job-1", "duplicate-1", "한국 증시", "코스피 상승", "외국인 순매수",
                "https://news.example.com/market-1", NOW.minusSeconds(60),
                "PROCESSING", 2, "lease-token");
        MarketNewsEvent event = displayableEvent();
        when(processingRepository.claimNext(NOW, Duration.ofMinutes(45))).thenReturn(Optional.of(job));
        when(eventRepository.findByDuplicateKey(job.duplicateKey())).thenReturn(Optional.of(event));

        assertThat(service.processNextQueued()).contains(event);

        verify(processingRepository).markReady(job, event.newsId(), NOW);
        verify(originalArticleClient, never()).fetch(any());
        verify(hannahAiAnalysisClient, never()).analyze(any());
    }

    private MarketNewsEvent displayableEvent() {
        return new MarketNewsEvent(
                "market-news-1", "한국 증시", "코스피 상승", "KOSPI rises on foreign buying",
                "Foreign investors bought shares. Liquidity improved. The index may remain firm.",
                new AlertSummaryLines(
                        "Foreign investors bought large-cap shares.",
                        "Risk appetite improved during the session.",
                        "The index may remain supported in the near term."),
                "Foreign investors bought shares as risk appetite improved.",
                "한국 증시에서 외국인이 대형주를 순매수해 코스피가 상승했다. 거래대금도 늘었다. ".repeat(20),
                "Foreign investors purchased large-cap shares and lifted the KOSPI. Trading value also increased. "
                        .repeat(20),
                List.of(), "FULL_TEXT", "https://news.example.com/market-1",
                "https://news.example.com/market-1", "NEWS_PROVIDER", List.of(),
                "POSITIVE", "HIGH", "QWEN", "Qwen3-4B", "COMPLETED", "duplicate-1",
                NOW.minusSeconds(60), NOW);
    }
}
