package com.yms.orchestrator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class YmsOrchestratorApplication {

    public static void main(String[] args) {
        SpringApplication.run(YmsOrchestratorApplication.class, args);
    }
}
