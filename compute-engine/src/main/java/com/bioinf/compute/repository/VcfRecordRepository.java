package com.bioinf.compute.repository;

import com.bioinf.compute.model.VcfRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface VcfRecordRepository extends JpaRepository<VcfRecord, Long> {
    long countByTaskId(UUID taskId);
}
