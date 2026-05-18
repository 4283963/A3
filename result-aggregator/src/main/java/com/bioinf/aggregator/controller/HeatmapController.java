package com.bioinf.aggregator.controller;

import com.bioinf.aggregator.config.GeneRegionConfig;
import com.bioinf.aggregator.service.VariantHeatmapService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/heatmap")
@RequiredArgsConstructor
public class HeatmapController {

    private final VariantHeatmapService heatmapService;
    private final GeneRegionConfig geneRegionConfig;

    @GetMapping
    @Operation(summary = "Get heatmap summary for all monitored gene regions")
    public ResponseEntity<Map<String, Object>> getHeatmapSummary() {
        return ResponseEntity.ok(heatmapService.getHeatmapSummary());
    }

    @GetMapping("/regions")
    @Operation(summary = "Get list of all monitored gene regions")
    public ResponseEntity<List<GeneRegionConfig.GeneRegion>> getMonitoredRegions() {
        return ResponseEntity.ok(geneRegionConfig.getRegions());
    }

    @GetMapping("/region/{geneName}")
    @Operation(summary = "Get detailed statistics for a specific gene region")
    public ResponseEntity<VariantHeatmapService.RegionStats> getRegionStats(
            @Parameter(description = "Gene name (e.g., BRCA1)") @PathVariable String geneName) {
        return ResponseEntity.ok(heatmapService.getRegionStats(geneName));
    }

    @GetMapping("/hotspots")
    @Operation(summary = "Get top hotspot regions sorted by variant frequency")
    public ResponseEntity<List<VariantHeatmapService.RegionStats>> getTopHotspots(
            @Parameter(description = "Maximum number of hotspots to return") 
            @RequestParam(defaultValue = "10") int limit) {
        return ResponseEntity.ok(heatmapService.getTopHotspots(limit));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Manually trigger heatmap statistics refresh")
    public ResponseEntity<Map<String, Object>> refreshStats() {
        heatmapService.refreshStats();
        return ResponseEntity.ok(Map.of(
                "status", "success",
                "message", "Heatmap statistics refreshed",
                "data", heatmapService.getHeatmapSummary()
        ));
    }

    @GetMapping("/compare")
    @Operation(summary = "Compare variant statistics between multiple gene regions")
    public ResponseEntity<Map<String, Object>> compareRegions(
            @Parameter(description = "List of gene names to compare") 
            @RequestParam List<String> genes) {
        Map<String, VariantHeatmapService.RegionStats> comparison = new java.util.HashMap<>();
        for (String gene : genes) {
            try {
                comparison.put(gene, heatmapService.getRegionStats(gene));
            } catch (Exception e) {
                comparison.put(gene, null);
            }
        }
        return ResponseEntity.ok(Map.of(
                "compared_genes", genes,
                "results", comparison
        ));
    }
}
