package com.bioinf.aggregator.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

@Data
@Configuration
@ConfigurationProperties(prefix = "app.gene-regions")
public class GeneRegionConfig {

    private List<GeneRegion> regions = new ArrayList<>();

    @Data
    public static class GeneRegion {
        private String name;
        private String chrom;
        private long startPos;
        private long endPos;
        private String description;
    }
}
