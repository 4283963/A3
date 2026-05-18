package com.bioinf.aggregator.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TaskResultSummary {
    private Integer totalVariants;
    private Integer snpCount;
    private Integer indelCount;
    private Double qualityScore;
}
