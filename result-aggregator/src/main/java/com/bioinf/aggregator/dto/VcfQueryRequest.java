package com.bioinf.aggregator.dto;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class VcfQueryRequest {
    private List<String> taskIds;
    private String chrom;
    private Long posMin;
    private Long posMax;
    private String ref;
    private String alt;
    private Double qualMin;
    private String filter;
    private String variantType;
    private LocalDateTime createdAfter;
    private LocalDateTime createdBefore;
    private int page = 0;
    private int size = 100;
}
