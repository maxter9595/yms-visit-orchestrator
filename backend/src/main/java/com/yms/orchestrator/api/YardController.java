package com.yms.orchestrator.api;

import com.yms.orchestrator.config.YardProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public genplan configuration so the frontend can draw the yard map from
 * backend-provided coordinates instead of hardcoding them.
 */
@RestController
@RequestMapping("/api/yard")
public class YardController {

    private final YardProperties yardProperties;

    public YardController(YardProperties yardProperties) {
        this.yardProperties = yardProperties;
    }

    @GetMapping
    public YardProperties getYard() {
        return yardProperties;
    }
}
