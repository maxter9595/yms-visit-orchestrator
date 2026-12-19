package com.yms.orchestrator;

import com.yms.orchestrator.domain.VisitStatus;
import com.yms.orchestrator.exception.IllegalStateTransitionException;
import com.yms.orchestrator.service.VisitStateMachine;
import org.junit.jupiter.api.Test;

import static com.yms.orchestrator.domain.VisitStatus.AT_DOCK;
import static com.yms.orchestrator.domain.VisitStatus.AT_GATE;
import static com.yms.orchestrator.domain.VisitStatus.CREATED;
import static com.yms.orchestrator.domain.VisitStatus.DEPARTED;
import static com.yms.orchestrator.domain.VisitStatus.EXPIRED;
import static com.yms.orchestrator.domain.VisitStatus.IN_YARD;
import static com.yms.orchestrator.domain.VisitStatus.LOADING;
import static com.yms.orchestrator.domain.VisitStatus.QUEUED;
import static com.yms.orchestrator.domain.VisitStatus.REJECTED;
import static com.yms.orchestrator.domain.VisitStatus.SCHEDULED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VisitStateMachineTest {

    private final VisitStateMachine stateMachine = new VisitStateMachine();

    @Test
    void allowsHappyPathTransitions() {
        assertThat(stateMachine.canTransition(CREATED, SCHEDULED)).isTrue();
        assertThat(stateMachine.canTransition(SCHEDULED, QUEUED)).isTrue();
        assertThat(stateMachine.canTransition(QUEUED, AT_GATE)).isTrue();
        assertThat(stateMachine.canTransition(AT_GATE, IN_YARD)).isTrue();
        assertThat(stateMachine.canTransition(IN_YARD, AT_DOCK)).isTrue();
        assertThat(stateMachine.canTransition(AT_DOCK, LOADING)).isTrue();
        assertThat(stateMachine.canTransition(LOADING, DEPARTED)).isTrue();
    }

    @Test
    void allowsRejectAndExpireBranches() {
        assertThat(stateMachine.canTransition(CREATED, REJECTED)).isTrue();
        assertThat(stateMachine.canTransition(CREATED, EXPIRED)).isTrue();
        assertThat(stateMachine.canTransition(SCHEDULED, REJECTED)).isTrue();
        assertThat(stateMachine.canTransition(SCHEDULED, EXPIRED)).isTrue();
        assertThat(stateMachine.canTransition(QUEUED, REJECTED)).isTrue();
        assertThat(stateMachine.canTransition(QUEUED, EXPIRED)).isTrue();
    }

    @Test
    void forbidsDepartingWithoutClosingVisit() {
        // Invariant: "нельзя выехать без закрытия визита" — depart only from LOADING.
        assertThat(stateMachine.canTransition(AT_DOCK, DEPARTED)).isFalse();
        assertThat(stateMachine.canTransition(IN_YARD, DEPARTED)).isFalse();
        assertThat(stateMachine.canTransition(CREATED, DEPARTED)).isFalse();
        assertThat(stateMachine.canTransition(SCHEDULED, DEPARTED)).isFalse();

        assertThatThrownBy(() -> stateMachine.validateTransition(AT_DOCK, DEPARTED))
                .isInstanceOf(IllegalStateTransitionException.class)
                .hasMessageContaining("AT_DOCK -> DEPARTED");
    }

    @Test
    void forbidsSkippingStates() {
        assertThat(stateMachine.canTransition(CREATED, QUEUED)).isFalse();
        assertThat(stateMachine.canTransition(CREATED, AT_GATE)).isFalse();
        assertThat(stateMachine.canTransition(SCHEDULED, AT_DOCK)).isFalse();
        assertThat(stateMachine.canTransition(QUEUED, LOADING)).isFalse();
        assertThat(stateMachine.canTransition(IN_YARD, DEPARTED)).isFalse();
    }

    @Test
    void terminalStatesHaveNoOutgoingTransitions() {
        for (VisitStatus terminal : new VisitStatus[]{DEPARTED, REJECTED, EXPIRED}) {
            for (VisitStatus target : VisitStatus.values()) {
                assertThat(stateMachine.canTransition(terminal, target))
                        .as("%s -> %s must be forbidden", terminal, target)
                        .isFalse();
            }
        }
    }
}
