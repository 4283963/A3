package com.bioinf.aggregator.config;

import com.bioinf.aggregator.service.VariantMetricsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class MetricsInitializer {

    private final VariantMetricsService variantMetricsService;

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        variantMetricsService.initializeMetrics();
        log.info("Prometheus metrics initialized successfully");
    }
}
