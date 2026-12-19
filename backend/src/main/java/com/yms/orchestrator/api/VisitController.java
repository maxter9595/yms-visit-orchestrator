package com.yms.orchestrator.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yms.orchestrator.api.dto.AssignDockRequest;
import com.yms.orchestrator.api.dto.CreateVisitRequest;
import com.yms.orchestrator.api.dto.VisitResponse;
import com.yms.orchestrator.domain.VisitStatus;
import com.yms.orchestrator.service.IdempotencyService;
import com.yms.orchestrator.service.VisitService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/visits")
@Tag(name = "Visits", description = "Transport visit lifecycle API")
public class VisitController {

    private final VisitService visitService;
    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;

    public VisitController(VisitService visitService,
                           IdempotencyService idempotencyService,
                           ObjectMapper objectMapper) {
        this.visitService = visitService;
        this.idempotencyService = idempotencyService;
        this.objectMapper = objectMapper;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','OPERATOR')")
    @Operation(summary = "Create visit", description = "Requires Idempotency-Key header")
    @ApiResponse(responseCode = "201", description = "Visit created")
    @ApiResponse(responseCode = "400", description = "Missing Idempotency-Key")
    @ApiResponse(responseCode = "409", description = "Duplicate Idempotency-Key")
    public ResponseEntity<?> create(@RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                                    @Valid @RequestBody CreateVisitRequest request) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(new ApiError(400, "Idempotency-Key header is required", Instant.now()));
        }
        String stored = idempotencyService.claim(idempotencyKey);
        if (stored != null) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(new ApiError(409, "Idempotency-Key already used", Instant.now()));
        }
        try {
            VisitResponse response = visitService.createVisit(request);
            idempotencyService.complete(idempotencyKey, objectMapper.writeValueAsString(response));
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (JsonProcessingException e) {
            idempotencyService.release(idempotencyKey);
            throw new IllegalStateException("Failed to serialize visit response", e);
        } catch (RuntimeException e) {
            idempotencyService.release(idempotencyKey);
            throw e;
        }
    }

    @PostMapping("/{id}/schedule")
    @PreAuthorize("hasAnyRole('ADMIN','OPERATOR')")
    @Operation(summary = "Schedule visit")
    public VisitResponse schedule(@PathVariable Long id) {
        return visitService.schedule(id);
    }

    @PostMapping("/{id}/arrive")
    @PreAuthorize("hasAnyRole('ADMIN','OPERATOR')")
    @Operation(summary = "Mark arrival (queue)")
    public VisitResponse arrive(@PathVariable Long id) {
        return visitService.arrive(id);
    }

    @PostMapping("/{id}/gate/open")
    @PreAuthorize("hasRole('OPERATOR')")
    @Operation(summary = "Open entry gate")
    public VisitResponse gateOpen(@PathVariable Long id) {
        return visitService.gateOpen(id);
    }

    @PostMapping("/{id}/enter")
    @PreAuthorize("hasRole('OPERATOR')")
    @Operation(summary = "Enter yard")
    public VisitResponse enter(@PathVariable Long id) {
        return visitService.enter(id);
    }

    @PostMapping("/{id}/dock/assign")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Assign dock")
    public VisitResponse dockAssign(@PathVariable Long id, @Valid @RequestBody AssignDockRequest request) {
        return visitService.dockAssign(id, request.dockId());
    }

    @PostMapping("/{id}/loading/start")
    @PreAuthorize("hasRole('OPERATOR')")
    @Operation(summary = "Start loading/unloading")
    public VisitResponse loadingStart(@PathVariable Long id) {
        return visitService.loadingStart(id);
    }

    @PostMapping("/{id}/depart")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Depart")
    public VisitResponse depart(@PathVariable Long id) {
        return visitService.depart(id);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','OPERATOR','VIEWER')")
    @Operation(summary = "Get visit by id")
    public VisitResponse get(@PathVariable Long id) {
        return visitService.get(id);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','OPERATOR','VIEWER')")
    @Operation(summary = "List visits", description = "Optional status filter")
    public List<VisitResponse> list(@RequestParam(required = false) VisitStatus status) {
        return status == null ? visitService.findAll() : visitService.findByStatus(status);
    }
}
