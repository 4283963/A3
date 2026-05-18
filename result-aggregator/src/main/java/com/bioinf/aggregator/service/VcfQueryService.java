package com.bioinf.aggregator.service;

import com.bioinf.aggregator.dto.VcfQueryRequest;
import com.bioinf.aggregator.model.VcfRecord;
import com.bioinf.aggregator.repository.VcfRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class VcfQueryService {

    private final VcfRecordRepository vcfRecordRepository;

    @Transactional(readOnly = true)
    public Page<VcfRecord> queryVcfRecords(VcfQueryRequest request) {
        Pageable pageable = PageRequest.of(
                request.getPage(),
                request.getSize(),
                Sort.by(Sort.Direction.ASC, "chrom", "pos")
        );

        List<UUID> taskUuids = request.getTaskIds() != null ?
                request.getTaskIds().stream().map(UUID::fromString).toList() : null;

        return vcfRecordRepository.findByFilters(
                taskUuids,
                request.getChrom(),
                request.getPosMin(),
                request.getPosMax(),
                request.getRef(),
                request.getAlt(),
                request.getQualMin(),
                request.getFilter(),
                request.getVariantType(),
                request.getCreatedAfter(),
                request.getCreatedBefore(),
                pageable
        );
    }

    @Transactional(readOnly = true)
    public Page<VcfRecord> getVcfRecordsByTaskId(String taskId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "pos"));
        return vcfRecordRepository.findByTaskId(UUID.fromString(taskId), pageable);
    }

    @Transactional(readOnly = true)
    public long countVcfRecords(String taskId) {
        return vcfRecordRepository.countByTaskId(UUID.fromString(taskId));
    }
}
