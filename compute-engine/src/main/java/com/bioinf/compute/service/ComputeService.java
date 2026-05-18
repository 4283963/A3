package com.bioinf.compute.service;

import com.bioinf.compute.model.Variant;
import com.bioinf.compute.model.VcfRecord;
import com.bioinf.compute.repository.VcfRecordRepository;
import com.bioinf.compute.util.FastqParser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ComputeService {

    private final SmithWatermanAligner aligner;
    private final VcfRecordRepository vcfRecordRepository;
    private final JdbcTemplate jdbcTemplate;

    @Value("${app.reference-genome:ATCGATCGATCGATCGATCGATCGATCGATCG}")
    private String referenceGenome;

    @Transactional
    public void processTask(String taskId, String filePath) throws IOException {
        log.info("Processing task: {}", taskId);

        updateTaskStatus(taskId, "PROCESSING", null);

        try {
            List<String> reads = FastqParser.parseReads(filePath);
            log.info("Parsed {} reads for task {}", reads.size(), taskId);

            List<Variant> variants = aligner.processReads(referenceGenome, reads);
            log.info("Found {} variants for task {}", variants.size(), taskId);

            List<VcfRecord> vcfRecords = convertToVcfRecords(taskId, variants);
            vcfRecordRepository.saveAll(vcfRecords);
            log.info("Saved {} VCF records for task {}", vcfRecords.size(), taskId);

            updateTaskStatus(taskId, "COMPLETED", null);

        } catch (Exception e) {
            log.error("Error processing task {}: {}", taskId, e.getMessage(), e);
            updateTaskStatus(taskId, "FAILED", e.getMessage());
            throw e;
        }
    }

    private List<VcfRecord> convertToVcfRecords(String taskId, List<Variant> variants) {
        List<VcfRecord> records = new ArrayList<>();
        UUID taskUuid = UUID.fromString(taskId);

        for (Variant variant : variants) {
            VcfRecord record = new VcfRecord();
            record.setTaskId(taskUuid);
            record.setChrom("chr1");
            record.setPos((long) variant.getPos());
            record.setRef(variant.getRef().isEmpty() ? "N" : variant.getRef());
            record.setAlt(variant.getAlt().isEmpty() ? "N" : variant.getAlt());
            record.setQual((double) variant.getQuality());
            record.setFilter("PASS");
            record.setInfo("TYPE=" + variant.getType());
            records.add(record);
        }

        return records;
    }

    private void updateTaskStatus(String taskId, String status, String errorMessage) {
        String sql;
        if ("PROCESSING".equals(status)) {
            sql = "UPDATE tasks SET status = ?, started_at = CURRENT_TIMESTAMP WHERE id = ?::uuid";
            jdbcTemplate.update(sql, status, taskId);
        } else if ("COMPLETED".equals(status) || "FAILED".equals(status)) {
            sql = "UPDATE tasks SET status = ?, completed_at = CURRENT_TIMESTAMP, error_message = ? WHERE id = ?::uuid";
            jdbcTemplate.update(sql, status, errorMessage, taskId);
        }
    }
}
