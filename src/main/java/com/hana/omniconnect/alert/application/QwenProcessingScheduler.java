package com.hana.omniconnect.alert.application;

import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.hana.omniconnect.config.MarketNewsCollectionProperties;
import com.hana.omniconnect.marketnews.application.MarketNewsCollectionService;

@Component
public class QwenProcessingScheduler {

    private static final Logger log = LoggerFactory.getLogger(QwenProcessingScheduler.class);
    private static final int QUEUE_COUNT = 3;

    private final NewsProcessingService newsProcessingService;
    private final DisclosureProcessingService disclosureProcessingService;
    private final MarketNewsCollectionService marketNewsCollectionService;
    private final MarketNewsCollectionProperties marketNewsProperties;
    private final TaskExecutor processingExecutor;
    private final AtomicInteger nextQueueIndex = new AtomicInteger();

    public QwenProcessingScheduler(
            NewsProcessingService newsProcessingService,
            DisclosureProcessingService disclosureProcessingService,
            MarketNewsCollectionService marketNewsCollectionService,
            MarketNewsCollectionProperties marketNewsProperties,
            @Qualifier("qwenProcessingExecutor") TaskExecutor processingExecutor) {
        this.newsProcessingService = newsProcessingService;
        this.disclosureProcessingService = disclosureProcessingService;
        this.marketNewsCollectionService = marketNewsCollectionService;
        this.marketNewsProperties = marketNewsProperties;
        this.processingExecutor = processingExecutor;
    }

    @Scheduled(fixedDelay = 5_000, initialDelay = 30_000, scheduler = "newsTaskScheduler")
    public void processNextQueued() {
        try {
            processingExecutor.execute(this::processNextRoundRobin);
        } catch (TaskRejectedException exception) {
            // 단일 Qwen 슬롯이 사용 중이면 다음 스케줄에서 같은 순서를 재시도한다.
            log.debug("Qwen processing worker is busy");
        }
    }

    private void processNextRoundRobin() {
        int queueIndex = nextQueueIndex.getAndUpdate(current -> (current + 1) % QUEUE_COUNT);
        try {
            switch (queueIndex) {
                case 0 -> newsProcessingService.processNext();
                case 1 -> disclosureProcessingService.processNext();
                case 2 -> processMarketNews();
                default -> throw new IllegalStateException("Unsupported Qwen queue index: " + queueIndex);
            }
        } catch (RuntimeException exception) {
            // 한 큐의 장애가 다음 큐의 처리 순서를 막지 않게 격리한다.
            log.warn("Qwen queued processing failed: queueIndex={}", queueIndex, exception);
        }
    }

    private void processMarketNews() {
        if (marketNewsProperties.enabled()) {
            marketNewsCollectionService.processNextQueued();
        }
    }
}
