package com.bioinf.aggregator.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.Contact;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Bioinformatics Result Aggregator API")
                        .version("1.0.0")
                        .description("RESTful API for querying and aggregating VCF variant data from bioinformatics analysis tasks")
                        .contact(new Contact()
                                .name("Bioinformatics Platform Team")
                                .email("platform@bioinf.example.com")));
    }
}
