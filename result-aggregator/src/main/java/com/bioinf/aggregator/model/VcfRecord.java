package com.bioinf.aggregator.model;

import com.bioinf.aggregator.listener.VcfRecordListener;
import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Entity
@Table(name = "vcf_records")
@EntityListeners(VcfRecordListener.class)
public class VcfRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "task_id", nullable = false)
    private UUID taskId;

    @Column(nullable = false, length = 50)
    private String chrom;

    @Column(nullable = false)
    private Long pos;

    @Column(name = "variant_id", length = 255)
    private String variantId;

    @Column(nullable = false, length = 500)
    private String ref;

    @Column(nullable = false, length = 500)
    private String alt;

    private Double qual;

    @Column(length = 100)
    private String filter;

    @Column(columnDefinition = "TEXT")
    private String info;

    @Column(length = 255)
    private String format;

    @Column(name = "sample_data", columnDefinition = "TEXT")
    private String sampleData;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
