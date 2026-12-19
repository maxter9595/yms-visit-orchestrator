package com.yms.orchestrator.integration;

import com.yms.orchestrator.domain.Gate;
import com.yms.orchestrator.exception.GateNotFoundException;
import com.yms.orchestrator.repository.GateRepository;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.stereotype.Component;

/**
 * Mock gate controller: the gate state is stored in the DB. The {@link Retry}
 * annotation models transient failures of a real controller.
 */
@Component
public class GateAdapter implements GateController {

    private final GateRepository gateRepository;

    public GateAdapter(GateRepository gateRepository) {
        this.gateRepository = gateRepository;
    }

    @Override
    @Retry(name = "gate")
    public void open(Long gateId) {
        Gate gate = gateRepository.findById(gateId)
                .orElseThrow(() -> new GateNotFoundException("Gate not found: " + gateId));
        gate.setStatus(Gate.Status.OPEN);
        gateRepository.save(gate);
    }

    @Override
    @Retry(name = "gate")
    public void close(Long gateId) {
        Gate gate = gateRepository.findById(gateId)
                .orElseThrow(() -> new GateNotFoundException("Gate not found: " + gateId));
        gate.setStatus(Gate.Status.CLOSED);
        gateRepository.save(gate);
    }
}
