package com.yms.orchestrator.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Genplan geometry served at {@code GET /api/yard}. Defaults live in
 * {@code application.yml} under {@code yms.yard}.
 */
@ConfigurationProperties(prefix = "yms.yard")
public record YardProperties(
        Point gateEntry,
        Point gateExit,
        Rect yardZone,
        List<DockConfig> docks) {

    public record Point(int x, int y) {
    }

    public record Rect(int x, int y, int width, int height) {
    }

    public record DockConfig(int id, String name, int x, int y) {
    }
}
