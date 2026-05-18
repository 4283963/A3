package com.bioinf.aggregator.service;

import com.bioinf.aggregator.config.GeneRegionConfig;
import com.bioinf.aggregator.repository.VcfRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class VariantHeatmapService {

    private final VcfRecordRepository vcfRecordRepository;
    private final GeneRegionConfig geneRegionConfig;
    private final JdbcTemplate jdbcTemplate;
    private final VariantMetricsService metricsService;

    private final Map<String, RegionStats> regionStatsCache = new ConcurrentHashMap<>();
    private volatile LocalDateTime lastUpdateTime;

    @Data
    public static class RegionStats {
        private String geneName;
        private String chrom;
        private long startPos;
        private long endPos;
        private long variantCount;
        private long snpCount;
        private long indelCount;
        private double frequency;
        private double avgQuality;
        private Map<String, Long> variantTypeDistribution;
        private List<PositionBucket> positionDistribution;
    }

    @Data
    @AllArgsConstructor
    public static class PositionBucket {
        private long startPos;
        private long endPos;
        private long count;
    }

    @Scheduled(fixedDelayString = "${app.heatmap.update-interval:30000}")
    public void updateHeatmapStats() {
        log.info("Updating variant heatmap statistics...");
        
        try {
            for (GeneRegionConfig.GeneRegion region : geneRegionConfig.getRegions()) {
                RegionStats stats = calculateRegionStats(region);
                regionStatsCache.put(region.getName(), stats);
            }
            lastUpdateTime = LocalDateTime.now();
            log.info("Heatmap statistics updated successfully for {} regions", regionStatsCache.size());
        } catch (Exception e) {
            log.error("Failed to update heatmap statistics: {}", e.getMessage(), e);
        }
    }

    private RegionStats calculateRegionStats(GeneRegionConfig.GeneRegion region) {
        String sql = """
            SELECT 
                COUNT(*) as total,
                COUNT(CASE WHEN info LIKE '%SNP%' THEN 1 END) as snp_count,
                COUNT(CASE WHEN info LIKE '%INS%' OR info LIKE '%DEL%' THEN 1 END) as indel_count,
                COALESCE(AVG(qual), 0) as avg_qual
            FROM vcf_records 
            WHERE chrom = ? AND pos >= ? AND pos <= ?
            """;

        Map<String, Object> result = jdbcTemplate.queryForMap(sql, 
                region.getChrom(), region.getStartPos(), region.getEndPos());

        RegionStats stats = new RegionStats();
        stats.setGeneName(region.getName());
        stats.setChrom(region.getChrom());
        stats.setStartPos(region.getStartPos());
        stats.setEndPos(region.getEndPos());
        stats.setVariantCount(((Number) result.get("total")).longValue());
        stats.setSnpCount(((Number) result.get("snp_count")).longValue());
        stats.setIndelCount(((Number) result.get("indel_count")).longValue());
        stats.setAvgQuality(((Number) result.get("avg_qual")).doubleValue());

        long regionLength = region.getEndPos() - region.getStartPos() + 1;
        stats.setFrequency((double) stats.getVariantCount() / regionLength * 1000);

        stats.setVariantTypeDistribution(calculateVariantTypeDistribution(region));
        stats.setPositionDistribution(calculatePositionDistribution(region));

        return stats;
    }

    private Map<String, Long> calculateVariantTypeDistribution(GeneRegionConfig.GeneRegion region) {
        String sql = """
            SELECT 
                CASE 
                    WHEN info LIKE '%SNP%' THEN 'SNP'
                    WHEN info LIKE '%INS%' THEN 'INS'
                    WHEN info LIKE '%DEL%' THEN 'DEL'
                    WHEN info LIKE '%MNP%' THEN 'MNP'
                    ELSE 'OTHER'
                END as type,
                COUNT(*) as count
            FROM vcf_records 
            WHERE chrom = ? AND pos >= ? AND pos <= ?
            GROUP BY type
            """;

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql,
                region.getChrom(), region.getStartPos(), region.getEndPos());

        return rows.stream()
                .collect(Collectors.toMap(
                        row -> (String) row.get("type"),
                        row -> ((Number) row.get("count")).longValue()
                ));
    }

    private List<PositionBucket> calculatePositionDistribution(GeneRegionConfig.GeneRegion region) {
        int bucketCount = 20;
        long bucketSize = (region.getEndPos() - region.getStartPos() + 1) / bucketCount;
        List<PositionBucket> buckets = new ArrayList<>();

        for (int i = 0; i < bucketCount; i++) {
            long bucketStart = region.getStartPos() + (i * bucketSize);
            long bucketEnd = (i == bucketCount - 1) ? region.getEndPos() : bucketStart + bucketSize - 1;

            String sql = """
                SELECT COUNT(*) as count 
                FROM vcf_records 
                WHERE chrom = ? AND pos >= ? AND pos <= ?
                """;

            Long count = jdbcTemplate.queryForObject(sql, Long.class,
                    region.getChrom(), bucketStart, bucketEnd);

            buckets.add(new PositionBucket(bucketStart, bucketEnd, count != null ? count : 0));
        }

        return buckets;
    }

    public RegionStats getRegionStats(String geneName) {
        RegionStats stats = regionStatsCache.get(geneName);
        if (stats == null) {
            GeneRegionConfig.GeneRegion region = geneRegionConfig.getRegions().stream()
                    .filter(r -> r.getName().equals(geneName))
                    .findFirst()
                    .orElseThrow(() -> new RuntimeException("Gene region not found: " + geneName));
            stats = calculateRegionStats(region);
            regionStatsCache.put(geneName, stats);
        }
        return stats;
    }

    public List<RegionStats> getAllRegionStats() {
        if (regionStatsCache.isEmpty()) {
            updateHeatmapStats();
        }
        return new ArrayList<>(regionStatsCache.values());
    }

    public Map<String, Object> getHeatmapSummary() {
        Map<String, Object> summary = new HashMap<>();
        summary.put("lastUpdate", lastUpdateTime);
        summary.put("totalRegions", regionStatsCache.size());
        summary.put("totalVariants", metricsService.getTotalVariantsProcessed().get());
        summary.put("totalTasks", metricsService.getTotalTasksProcessed().get());
        summary.put("regions", getAllRegionStats());
        return summary;
    }

    public List<RegionStats> getTopHotspots(int limit) {
        return getAllRegionStats().stream()
                .sorted((a, b) -> Double.compare(b.getFrequency(), a.getFrequency()))
                .limit(limit)
                .collect(Collectors.toList());
    }

    public void refreshStats() {
        updateHeatmapStats();
    }
}
