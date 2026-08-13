package com.hana.omniconnect.marketnews.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.hana.omniconnect.config.MarketNewsCollectionProperties;

@Component
public class MarketNewsCollectionScheduler {

    private static final Logger log = LoggerFactory.getLogger(MarketNewsCollectionScheduler.class);

    private final MarketNewsCollectionService marketNewsCollectionService;
    private final MarketNewsCollectionProperties properties;
    private final TaskExecutor processingExecutor;

    public MarketNewsCollectionScheduler(
            MarketNewsCollectionService marketNewsCollectionService,
            MarketNewsCollectionProperties properties,
            @Qualifier("qwenProcessingExecutor") TaskExecutor processingExecutor) {
        this.marketNewsCollectionService = marketNewsCollectionService;
        this.properties = properties;
        this.processingExecutor = processingExecutor;
    }

    @Scheduled(
            fixedDelayString = "${omni-connect.market-news.scheduler.fixed-delay-ms:600000}",
            initialDelayString = "${omni-connect.market-news.scheduler.initial-delay-ms:60000}",
            scheduler = "marketNewsTaskScheduler")
    public void collectMarketNews() {
        if (!properties.enabled()) {
            return;
        }
        try {
            marketNewsCollectionService.collectConfiguredQueries();
        } catch (RuntimeException exception) {
            // 시장뉴스 수집 장애가 API 프로세스 전체로 전파되지 않게 격리한다.
            log.warn("Scheduled market news collection failed: {}", exception.toString());
        }
    }

    @Scheduled(
            fixedDelay = 5_000,
            initialDelay = 30_000,
            scheduler = "marketNewsTaskScheduler")
    public void processMarketNews() {
        if (!properties.enabled()) {
            return;
        }
        try {
            processingExecutor.execute(this::processSafely);
        } catch (TaskRejectedException exception) {
            log.debug("Qwen processing worker is busy");
        }
    }

    private void processSafely() {
        try {
            marketNewsCollectionService.processNextQueued();
        } catch (RuntimeException exception) {
            log.warn("Scheduled market news processing failed", exception);
        }
    }
}
