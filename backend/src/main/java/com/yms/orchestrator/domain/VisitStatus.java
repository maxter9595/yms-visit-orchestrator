package com.yms.orchestrator.domain;

/**
 * Lifecycle of a transport visit on the distribution center.
 *
 * <pre>
 * CREATED -> SCHEDULED -> QUEUED -> AT_GATE -> IN_YARD -> AT_DOCK -> LOADING -> DEPARTED
 *      \            \          \
 *       +-> REJECTED +-> REJECTED/EXPIRED
 * </pre>
 */
public enum VisitStatus {
    CREATED,
    SCHEDULED,
    QUEUED,
    AT_GATE,
    IN_YARD,
    AT_DOCK,
    LOADING,
    DEPARTED,
    REJECTED,
    EXPIRED;

    public boolean isTerminal() {
        return this == DEPARTED || this == REJECTED || this == EXPIRED;
    }
}
