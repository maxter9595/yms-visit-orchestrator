package com.yms.orchestrator.service;

import com.yms.orchestrator.api.dto.CreateVisitRequest;
import com.yms.orchestrator.api.dto.VisitResponse;
import com.yms.orchestrator.domain.Dock;
import com.yms.orchestrator.domain.Gate;
import com.yms.orchestrator.domain.OutboxEvent;
import com.yms.orchestrator.domain.Visit;
import com.yms.orchestrator.domain.VisitStatus;
import com.yms.orchestrator.domain.YardSlot;
import com.yms.orchestrator.exception.GateNotFoundException;
import com.yms.orchestrator.exception.InvalidSlotException;
import com.yms.orchestrator.exception.VisitNotFoundException;
import com.yms.orchestrator.exception.YardSlotNotFoundException;
import com.yms.orchestrator.event.VisitStatusChangedEvent;
import com.yms.orchestrator.integration.GateController;
import com.yms.orchestrator.repository.GateRepository;
import com.yms.orchestrator.repository.OutboxRepository;
import com.yms.orchestrator.repository.VisitRepository;
import com.yms.orchestrator.repository.YardSlotRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Orchestrates the visit lifecycle: FSM transitions, invariants, dock/slot
 * booking and transactional-outbox writes.
 *
 * <p>Every state change commits the status update and the outbox event in a
 * single transaction, guaranteeing that a {@code VisitStatusChanged} event is
 * eventually published to {@code tms.visit.events}.
 */
@Service
public class VisitService {

    private static final String AGGREGATE_TYPE = "Visit";
    private static final String EVENT_VISIT_STATUS_CHANGED = "VisitStatusChanged";

    private final VisitRepository visitRepository;
    private final YardSlotRepository yardSlotRepository;
    private final GateRepository gateRepository;
    private final OutboxRepository outboxRepository;
    private final VisitStateMachine stateMachine;
    private final DockAssignmentService dockAssignmentService;
    private final GateController gateController;
    private final ApplicationEventPublisher eventPublisher;

    private final Counter visitsTotal;
    private final Timer queueWaitTimer;
    private final Timer dockAssignmentTimer;

    public VisitService(VisitRepository visitRepository,
                        YardSlotRepository yardSlotRepository,
                        GateRepository gateRepository,
                        OutboxRepository outboxRepository,
                        VisitStateMachine stateMachine,
                        DockAssignmentService dockAssignmentService,
                        GateController gateController,
                        ApplicationEventPublisher eventPublisher,
                        MeterRegistry meterRegistry) {
        this.visitRepository = visitRepository;
        this.yardSlotRepository = yardSlotRepository;
        this.gateRepository = gateRepository;
        this.outboxRepository = outboxRepository;
        this.stateMachine = stateMachine;
        this.dockAssignmentService = dockAssignmentService;
        this.gateController = gateController;
        this.eventPublisher = eventPublisher;
        this.visitsTotal = meterRegistry.counter("visits_total");
        this.queueWaitTimer = meterRegistry.timer("visit_queue_wait_time");
        this.dockAssignmentTimer = meterRegistry.timer("dock_assignment_latency");
    }

    @Transactional
    public VisitResponse createVisit(CreateVisitRequest request) {
        Visit visit = new Visit();
        visit.setVehicleId(request.vehicleId());
        visit.setDriverName(request.driverName());
        visit.setStatus(VisitStatus.CREATED);
        if (request.slotId() != null) {
            yardSlotRepository.findById(request.slotId())
                    .orElseThrow(() -> new YardSlotNotFoundException(request.slotId()));
            visit.setSlotId(request.slotId());
        }
        visit = visitRepository.save(visit);
        visitsTotal.increment();
        writeOutbox(visit, null, VisitStatus.CREATED);
        eventPublisher.publishEvent(new VisitStatusChangedEvent(visit.getId(), VisitStatus.CREATED));
        return VisitResponse.from(visit);
    }

    @Transactional
    public VisitResponse schedule(Long visitId) {
        Visit visit = getVisit(visitId);
        if (visit.getSlotId() != null) {
            bookSlot(visit.getSlotId());
        }
        return applyTransition(visit, VisitStatus.SCHEDULED);
    }

    @Transactional
    public VisitResponse arrive(Long visitId) {
        Visit visit = getVisit(visitId);
        return applyTransition(visit, VisitStatus.QUEUED);
    }

    @Transactional
    public VisitResponse gateOpen(Long visitId) {
        Visit visit = getVisit(visitId);
        // Invariant: the gate may only be opened for a valid (booked) slot.
        validateSlotForGate(visit);
        Gate entryGate = gateRepository.findByType(Gate.Type.ENTRY)
                .orElseThrow(() -> new GateNotFoundException("No entry gate configured"));
        gateController.open(entryGate.getId());
        queueWaitTimer.record(Duration.between(visit.getUpdatedAt(), Instant.now()));
        return applyTransition(visit, VisitStatus.AT_GATE);
    }

    @Transactional
    public VisitResponse enter(Long visitId) {
        Visit visit = getVisit(visitId);
        return applyTransition(visit, VisitStatus.IN_YARD);
    }

    @Transactional
    public VisitResponse dockAssign(Long visitId, Long dockId) {
        Visit visit = getVisit(visitId);
        Instant enteredYardAt = visit.getUpdatedAt();
        // May throw DockOccupiedException / ObjectOptimisticLockingFailureException (both -> 409).
        Dock dock = dockAssignmentService.assign(dockId);
        visit.setDockId(dock.getId());
        dockAssignmentTimer.record(Duration.between(enteredYardAt, Instant.now()));
        return applyTransition(visit, VisitStatus.AT_DOCK);
    }

    @Transactional
    public VisitResponse loadingStart(Long visitId) {
        Visit visit = getVisit(visitId);
        return applyTransition(visit, VisitStatus.LOADING);
    }

    @Transactional
    public VisitResponse depart(Long visitId) {
        Visit visit = getVisit(visitId);
        // Invariant: a visit may only depart from LOADING (i.e. after it is closed).
        // The FSM validates LOADING -> DEPARTED; any other source throws.
        stateMachine.validateTransition(visit.getStatus(), VisitStatus.DEPARTED);
        if (visit.getDockId() != null) {
            dockAssignmentService.release(visit.getDockId());
        }
        if (visit.getSlotId() != null) {
            releaseSlot(visit.getSlotId());
        }
        Gate exitGate = gateRepository.findByType(Gate.Type.EXIT)
                .orElseThrow(() -> new GateNotFoundException("No exit gate configured"));
        gateController.open(exitGate.getId());
        return applyTransition(visit, VisitStatus.DEPARTED);
    }

    /**
     * Used by the inbound TMS "trip rejected" event.
     */
    @Transactional
    public VisitResponse reject(Long visitId) {
        Visit visit = getVisit(visitId);
        return applyTransition(visit, VisitStatus.REJECTED);
    }

    @Transactional(readOnly = true)
    public VisitResponse get(Long visitId) {
        return VisitResponse.from(getVisit(visitId));
    }

    @Transactional(readOnly = true)
    public List<VisitResponse> findAll() {
        return visitRepository.findAllByOrderByIdDesc().stream()
                .map(VisitResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<VisitResponse> findByStatus(VisitStatus status) {
        return visitRepository.findByStatusOrderByIdDesc(status).stream()
                .map(VisitResponse::from)
                .toList();
    }

    private Visit getVisit(Long visitId) {
        return visitRepository.findById(visitId)
                .orElseThrow(() -> new VisitNotFoundException(visitId));
    }

    private VisitResponse applyTransition(Visit visit, VisitStatus to) {
        VisitStatus from = visit.getStatus();
        stateMachine.validateTransition(from, to);
        visit.setStatus(to);
        visit.setUpdatedAt(Instant.now());
        visitRepository.save(visit);
        writeOutbox(visit, from, to);
        eventPublisher.publishEvent(new VisitStatusChangedEvent(visit.getId(), to));
        return VisitResponse.from(visit);
    }

    private void bookSlot(Long slotId) {
        YardSlot slot = yardSlotRepository.findById(slotId)
                .orElseThrow(() -> new YardSlotNotFoundException(slotId));
        if (slot.getStatus() != YardSlot.Status.FREE) {
            throw new InvalidSlotException("Yard slot " + slotId + " is not free");
        }
        slot.setStatus(YardSlot.Status.BOOKED);
        yardSlotRepository.save(slot);
    }

    private void releaseSlot(Long slotId) {
        yardSlotRepository.findById(slotId).ifPresent(slot -> {
            slot.setStatus(YardSlot.Status.FREE);
            yardSlotRepository.save(slot);
        });
    }

    private void validateSlotForGate(Visit visit) {
        if (visit.getSlotId() == null) {
            throw new InvalidSlotException("Cannot open gate: visit has no booked yard slot");
        }
        YardSlot slot = yardSlotRepository.findById(visit.getSlotId())
                .orElseThrow(() -> new YardSlotNotFoundException(visit.getSlotId()));
        if (slot.getStatus() != YardSlot.Status.BOOKED) {
            throw new InvalidSlotException("Cannot open gate: yard slot is not booked");
        }
    }

    private void writeOutbox(Visit visit, VisitStatus from, VisitStatus to) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("visitId", visit.getId());
        payload.put("vehicleId", visit.getVehicleId());
        payload.put("from", from == null ? null : from.name());
        payload.put("to", to.name());
        payload.put("timestamp", Instant.now().toString());
        outboxRepository.save(OutboxEvent.of(
                AGGREGATE_TYPE,
                String.valueOf(visit.getId()),
                EVENT_VISIT_STATUS_CHANGED,
                payload));
    }

}
