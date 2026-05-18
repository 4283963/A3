package com.bioinf.aggregator.listener;

import com.bioinf.aggregator.model.VcfRecord;
import com.bioinf.aggregator.service.VariantMetricsService;
import jakarta.persistence.PostPersist;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class VcfRecordListener {

    private static VariantMetricsService metricsService;

    @Autowired
    public void setMetricsService(@Lazy VariantMetricsService metricsService) {
        VcfRecordListener.metricsService = metricsService;
    }

    @PostPersist
    public void postPersist(VcfRecord record) {
        if (metricsService != null) {
            try {
                metricsService.recordVariant(record);
            } catch (Exception e) {
                log.warn("Failed to record variant metrics: {}", e.getMessage());
            }
        }
    }
}
