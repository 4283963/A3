package com.bioinf.aggregator.model;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Entity
@Table(name = "task_results")
public class TaskResult {
    @Id
    @Column(name = "task_id")
    private UUID taskId;

    @Column(name = "total_variants", nullable = false)
    private Integer totalVariants = 0;

    @Column(name = "snp_count", nullable = false)
    private Integer snpCount = 0;

    @Column(name = "indel_count", nullable = false)
    private Integer indelCount = 0;

    @Column(name = "quality_score")
    private Double qualityScore;

    @Column(name = "aggregated_at", nullable = false)
    private LocalDateTime aggregatedAt;

    @PrePersist
    protected void onCreate() {
        aggregatedAt = LocalDateTime.now();
    }
}
