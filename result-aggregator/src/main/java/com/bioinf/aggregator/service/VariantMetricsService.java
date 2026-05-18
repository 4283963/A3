package com.bioinf.aggregator.service;

import com.bioinf.aggregator.config.GeneRegionConfig;
import com.bioinf.aggregator.model.VcfRecord;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
@RequiredArgsConstructor
public class VariantMetricsService {

    private final MeterRegistry meterRegistry;
    private final GeneRegionConfig geneRegionConfig;

    private final Map<String, Counter> geneRegionCounters = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> geneRegionGauges = new ConcurrentHashMap<>();
    private final Map<String, Counter> variantTypeCounters = new ConcurrentHashMap<>();
    private final Map<String, Counter> chromosomeCounters = new ConcurrentHashMap<>();

    @Getter
    private final AtomicLong totalVariantsProcessed = new AtomicLong(0);
    @Getter
    private final AtomicLong totalTasksProcessed = new AtomicLong(0);

    private Counter totalVariantsCounter;
    private Counter totalTasksCounter;

    public void initializeMetrics() {
        totalVariantsCounter = Counter.builder("bioinf_variants_total")
                .description("Total number of variants processed")
                .register(meterRegistry);

        totalTasksCounter = Counter.builder("bioinf_tasks_total")
                .description("Total number of tasks processed")
                .register(meterRegistry);

        for (GeneRegionConfig.GeneRegion region : geneRegionConfig.getRegions()) {
            String regionName = region.getName();
            
            Counter regionCounter = Counter.builder("bioinf_gene_region_variants_total")
                    .description("Total variants in gene region")
                    .tags(Tags.of("gene", regionName, "chromosome", region.getChrom()))
                    .register(meterRegistry);
            geneRegionCounters.put(regionName, regionCounter);

            AtomicLong gaugeValue = new AtomicLong(0);
            Gauge.builder("bioinf_gene_region_variants_current", gaugeValue, AtomicLong::get)
                    .description("Current variant count in gene region")
                    .tags(Tags.of("gene", regionName, "chromosome", region.getChrom()))
                    .register(meterRegistry);
            geneRegionGauges.put(regionName, gaugeValue);

            log.info("Initialized metrics for gene region: {}", regionName);
        }

        log.info("Variant metrics service initialized");
    }

    public void recordVariant(VcfRecord variant) {
        totalVariantsCounter.increment();
        totalVariantsProcessed.increment();

        for (GeneRegionConfig.GeneRegion region : geneRegionConfig.getRegions()) {
            if (isInRegion(variant, region)) {
                Counter counter = geneRegionCounters.get(region.getName());
                if (counter != null) {
                    counter.increment();
                }
                AtomicLong gauge = geneRegionGauges.get(region.getName());
                if (gauge != null) {
                    gauge.incrementAndGet();
                }
            }
        }

        String variantType = extractVariantType(variant);
        variantTypeCounters.computeIfAbsent(variantType, this::createVariantTypeCounter)
                .increment();

        String chrom = variant.getChrom();
        chromosomeCounters.computeIfAbsent(chrom, this::createChromosomeCounter)
                .increment();
    }

    public void recordVariants(List<VcfRecord> variants) {
        variants.forEach(this::recordVariant);
    }

    public void recordTaskProcessed() {
        totalTasksCounter.increment();
        totalTasksProcessed.increment();
    }

    public long getRegionVariantCount(String regionName) {
        AtomicLong gauge = geneRegionGauges.get(regionName);
        return gauge != null ? gauge.get() : 0;
    }

    public void resetRegionMetrics(String regionName) {
        AtomicLong gauge = geneRegionGauges.get(regionName);
        if (gauge != null) {
            gauge.set(0);
        }
    }

    public void resetAllMetrics() {
        geneRegionGauges.values().forEach(gauge -> gauge.set(0));
        totalVariantsProcessed.set(0);
        totalTasksProcessed.set(0);
    }

    private boolean isInRegion(VcfRecord variant, GeneRegionConfig.GeneRegion region) {
        return variant.getChrom().equals(region.getChrom()) &&
               variant.getPos() >= region.getStartPos() &&
               variant.getPos() <= region.getEndPos();
    }

    private String extractVariantType(VcfRecord variant) {
        String info = variant.getInfo();
        if (info != null && info.contains("TYPE=")) {
            int start = info.indexOf("TYPE=") + 5;
            int end = info.indexOf(";", start);
            if (end == -1) end = info.length();
            return info.substring(start, end);
        }
        
        String ref = variant.getRef();
        String alt = variant.getAlt();
        if (ref.length() == 1 && alt.length() == 1) {
            return "SNP";
        } else if (ref.length() > alt.length()) {
            return "DEL";
        } else if (ref.length() < alt.length()) {
            return "INS";
        } else {
            return "MNP";
        }
    }

    private Counter createVariantTypeCounter(String type) {
        return Counter.builder("bioinf_variant_type_total")
                .description("Variants by type")
                .tags(Tags.of("type", type))
                .register(meterRegistry);
    }

    private Counter createChromosomeCounter(String chrom) {
        return Counter.builder("bioinf_chromosome_variants_total")
                .description("Variants by chromosome")
                .tags(Tags.of("chromosome", chrom))
                .register(meterRegistry);
    }
}
