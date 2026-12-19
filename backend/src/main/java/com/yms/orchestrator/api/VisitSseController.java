package com.yms.orchestrator.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yms.orchestrator.event.VisitStatusChangedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Server-Sent Events endpoint: {@code GET /api/visits/stream}. Each status change
 * is broadcast to all active emitters as JSON {@code {visitId, status}}.
 */
@RestController
@RequestMapping("/api/visits")
public class VisitSseController {

    private static final Logger log = LoggerFactory.getLogger(VisitSseController.class);
    private static final long TIMEOUT_MS = 30 * 60 * 1000L;

    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();
    private final ObjectMapper objectMapper;

    public VisitSseController(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @GetMapping("/stream")
    public SseEmitter stream() {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(e -> emitters.remove(emitter));
        return emitter;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onVisitStatusChanged(VisitStatusChangedEvent event) {
        String json;
        try {
            json = objectMapper.writeValueAsString(Map.of(
                    "visitId", event.visitId(),
                    "status", event.status().name()));
        } catch (Exception e) {
            log.warn("Failed to serialize SSE payload", e);
            return;
        }

        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name("visit-status").data(json));
            } catch (IOException | IllegalStateException e) {
                emitters.remove(emitter);
            }
        }
    }
}
