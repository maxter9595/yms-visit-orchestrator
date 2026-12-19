package com.yms.orchestrator.service;

import com.yms.orchestrator.domain.VisitStatus;
import com.yms.orchestrator.exception.IllegalStateTransitionException;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * Visit FSM. A transition is only valid if the (from, to) pair is present in
 * the {@link #TRANSITIONS} map. Terminal states have no outgoing edges.
 */
@Component
public class VisitStateMachine {

    private static final Map<VisitStatus, Set<VisitStatus>> TRANSITIONS =
            new EnumMap<>(VisitStatus.class);

    static {
        TRANSITIONS.put(VisitStatus.CREATED, Set.of(VisitStatus.SCHEDULED, VisitStatus.REJECTED, VisitStatus.EXPIRED));
        TRANSITIONS.put(VisitStatus.SCHEDULED, Set.of(VisitStatus.QUEUED, VisitStatus.REJECTED, VisitStatus.EXPIRED));
        TRANSITIONS.put(VisitStatus.QUEUED, Set.of(VisitStatus.AT_GATE, VisitStatus.REJECTED, VisitStatus.EXPIRED));
        TRANSITIONS.put(VisitStatus.AT_GATE, Set.of(VisitStatus.IN_YARD));
        TRANSITIONS.put(VisitStatus.IN_YARD, Set.of(VisitStatus.AT_DOCK));
        TRANSITIONS.put(VisitStatus.AT_DOCK, Set.of(VisitStatus.LOADING));
        TRANSITIONS.put(VisitStatus.LOADING, Set.of(VisitStatus.DEPARTED));
        // DEPARTED, REJECTED, EXPIRED are terminal -> no outgoing edges.
    }

    public boolean canTransition(VisitStatus from, VisitStatus to) {
        Set<VisitStatus> allowed = TRANSITIONS.get(from);
        return allowed != null && allowed.contains(to);
    }

    public void validateTransition(VisitStatus from, VisitStatus to) {
        if (!canTransition(from, to)) {
            throw new IllegalStateTransitionException(
                    "Illegal visit transition: " + from + " -> " + to);
        }
    }
}
