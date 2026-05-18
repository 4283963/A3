package com.bioinf.aggregator.repository;

import com.bioinf.aggregator.model.VcfRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface VcfRecordRepository extends JpaRepository<VcfRecord, Long> {

    Page<VcfRecord> findByTaskId(UUID taskId, Pageable pageable);

    List<VcfRecord> findByTaskId(UUID taskId);

    long countByTaskId(UUID taskId);

    @Query("SELECT v FROM VcfRecord v WHERE " +
           "(:taskIds IS NULL OR v.taskId IN :taskIds) AND " +
           "(:chrom IS NULL OR v.chrom = :chrom) AND " +
           "(:posMin IS NULL OR v.pos >= :posMin) AND " +
           "(:posMax IS NULL OR v.pos <= :posMax) AND " +
           "(:ref IS NULL OR v.ref LIKE %:ref%) AND " +
           "(:alt IS NULL OR v.alt LIKE %:alt%) AND " +
           "(:qualMin IS NULL OR v.qual >= :qualMin) AND " +
           "(:filter IS NULL OR v.filter = :filter) AND " +
           "(:variantType IS NULL OR v.info LIKE %:variantType%) AND " +
           "(:createdAfter IS NULL OR v.createdAt >= :createdAfter) AND " +
           "(:createdBefore IS NULL OR v.createdAt <= :createdBefore)")
    Page<VcfRecord> findByFilters(
            @Param("taskIds") List<UUID> taskIds,
            @Param("chrom") String chrom,
            @Param("posMin") Long posMin,
            @Param("posMax") Long posMax,
            @Param("ref") String ref,
            @Param("alt") String alt,
            @Param("qualMin") Double qualMin,
            @Param("filter") String filter,
            @Param("variantType") String variantType,
            @Param("createdAfter") LocalDateTime createdAfter,
            @Param("createdBefore") LocalDateTime createdBefore,
            Pageable pageable);

    @Query("SELECT COUNT(v) FROM VcfRecord v WHERE v.taskId = :taskId AND v.info LIKE %SNP%")
    long countSnpsByTaskId(@Param("taskId") UUID taskId);

    @Query("SELECT COUNT(v) FROM VcfRecord v WHERE v.taskId = :taskId AND (v.info LIKE %INS% OR v.info LIKE %DEL%)")
    long countIndelsByTaskId(@Param("taskId") UUID taskId);

    @Query("SELECT AVG(v.qual) FROM VcfRecord v WHERE v.taskId = :taskId")
    Double calculateAverageQuality(@Param("taskId") UUID taskId);
}
