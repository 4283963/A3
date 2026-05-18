package com.bioinf.aggregator.controller;

import com.bioinf.aggregator.dto.VcfQueryRequest;
import com.bioinf.aggregator.model.VcfRecord;
import com.bioinf.aggregator.service.AggregationService;
import com.bioinf.aggregator.service.VcfQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/vcf")
@RequiredArgsConstructor
public class VcfController {

    private final VcfQueryService vcfQueryService;
    private final AggregationService aggregationService;

    @GetMapping
    @Operation(summary = "Query VCF records with multi-dimensional filters")
    public ResponseEntity<Page<VcfRecord>> queryVcfRecords(
            @ModelAttribute VcfQueryRequest request) {
        Page<VcfRecord> records = vcfQueryService.queryVcfRecords(request);
        return ResponseEntity.ok(records);
    }

    @PostMapping("/query")
    @Operation(summary = "Query VCF records using POST for complex filters")
    public ResponseEntity<Page<VcfRecord>> queryVcfRecordsPost(
            @RequestBody VcfQueryRequest request) {
        Page<VcfRecord> records = vcfQueryService.queryVcfRecords(request);
        return ResponseEntity.ok(records);
    }

    @GetMapping("/task/{taskId}")
    @Operation(summary = "Get VCF records for a specific task")
    public ResponseEntity<Page<VcfRecord>> getVcfByTask(
            @Parameter(description = "Task UUID") @PathVariable String taskId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        Page<VcfRecord> records = vcfQueryService.getVcfRecordsByTaskId(taskId, page, size);
        return ResponseEntity.ok(records);
    }

    @GetMapping("/task/{taskId}/count")
    @Operation(summary = "Count VCF records for a specific task")
    public ResponseEntity<Long> countVcfByTask(
            @Parameter(description = "Task UUID") @PathVariable String taskId) {
        long count = vcfQueryService.countVcfRecords(taskId);
        return ResponseEntity.ok(count);
    }

    @PostMapping("/merge")
    @Operation(summary = "Merge VCF records from multiple tasks (vertical aggregation)")
    public ResponseEntity<List<VcfRecord>> mergeVcfRecords(
            @Parameter(description = "List of task UUIDs") @RequestBody List<String> taskIds) {
        List<UUID> uuids = taskIds.stream().map(UUID::fromString).toList();
        List<VcfRecord> merged = aggregationService.mergeVcfRecords(uuids);
        return ResponseEntity.ok(merged);
    }

    @GetMapping("/export/{taskId}")
    @Operation(summary = "Export VCF records in VCF format")
    public ResponseEntity<String> exportVcf(
            @Parameter(description = "Task UUID") @PathVariable String taskId) {
        Page<VcfRecord> records = vcfQueryService.getVcfRecordsByTaskId(taskId, 0, 10000);
        StringBuilder vcfContent = new StringBuilder();
        
        vcfContent.append("##fileformat=VCFv4.2\n");
        vcfContent.append("##FORMAT=<ID=GT,Number=1,Type=String,Description=\"Genotype\">\n");
        vcfContent.append("#CHROM\tPOS\tID\tREF\tALT\tQUAL\tFILTER\tINFO\tFORMAT\tSAMPLE\n");
        
        for (VcfRecord record : records) {
            vcfContent.append(String.format("%s\t%d\t%s\t%s\t%s\t%.1f\t%s\t%s\t%s\t%s\n",
                    record.getChrom(),
                    record.getPos(),
                    record.getVariantId() != null ? record.getVariantId() : ".",
                    record.getRef(),
                    record.getAlt(),
                    record.getQual() != null ? record.getQual() : 0.0,
                    record.getFilter() != null ? record.getFilter() : "PASS",
                    record.getInfo() != null ? record.getInfo() : ".",
                    record.getFormat() != null ? record.getFormat() : "GT",
                    record.getSampleData() != null ? record.getSampleData() : "0/1"
            ));
        }
        
        return ResponseEntity.ok()
                .header("Content-Type", "text/vcf")
                .header("Content-Disposition", "attachment; filename=" + taskId + ".vcf")
                .body(vcfContent.toString());
    }
}
