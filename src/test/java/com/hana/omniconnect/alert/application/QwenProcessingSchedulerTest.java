package com.hana.omniconnect.alert.application;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.core.task.SyncTaskExecutor;

import com.hana.omniconnect.config.MarketNewsCollectionProperties;
import com.hana.omniconnect.marketnews.application.MarketNewsCollectionService;

class QwenProcessingSchedulerTest {

    @Test
    void processesNewsDisclosureAndMarketNewsInRoundRobinOrder() {
        NewsProcessingService newsService = mock(NewsProcessingService.class);
        DisclosureProcessingService disclosureService = mock(DisclosureProcessingService.class);
        MarketNewsCollectionService marketNewsService = mock(MarketNewsCollectionService.class);
        MarketNewsCollectionProperties marketNewsProperties = mock(MarketNewsCollectionProperties.class);
        when(marketNewsProperties.enabled()).thenReturn(true);
        QwenProcessingScheduler scheduler = new QwenProcessingScheduler(
                newsService,
                disclosureService,
                marketNewsService,
                marketNewsProperties,
                new SyncTaskExecutor());

        scheduler.processNextQueued();
        scheduler.processNextQueued();
        scheduler.processNextQueued();
        scheduler.processNextQueued();

        InOrder order = inOrder(newsService, disclosureService, marketNewsService);
        order.verify(newsService).processNext();
        order.verify(disclosureService).processNext();
        order.verify(marketNewsService).processNextQueued();
        order.verify(newsService).processNext();
    }

    @Test
    void skipsMarketNewsQueueWhenCollectionIsDisabled() {
        NewsProcessingService newsService = mock(NewsProcessingService.class);
        DisclosureProcessingService disclosureService = mock(DisclosureProcessingService.class);
        MarketNewsCollectionService marketNewsService = mock(MarketNewsCollectionService.class);
        MarketNewsCollectionProperties marketNewsProperties = mock(MarketNewsCollectionProperties.class);
        QwenProcessingScheduler scheduler = new QwenProcessingScheduler(
                newsService,
                disclosureService,
                marketNewsService,
                marketNewsProperties,
                new SyncTaskExecutor());

        scheduler.processNextQueued();
        scheduler.processNextQueued();
        scheduler.processNextQueued();

        verifyNoInteractions(marketNewsService);
    }
}
