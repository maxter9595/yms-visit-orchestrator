package com.yms.orchestrator.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GateTest {

    @Test
    void gettersAndSettersReflectAssignedValues() {
        Gate gate = new Gate();
        gate.setId(2L);
        gate.setName("Gate A");
        gate.setType(Gate.Type.ENTRY);
        gate.setStatus(Gate.Status.OPEN);

        assertThat(gate.getId()).isEqualTo(2L);
        assertThat(gate.getName()).isEqualTo("Gate A");
        assertThat(gate.getType()).isEqualTo(Gate.Type.ENTRY);
        assertThat(gate.getStatus()).isEqualTo(Gate.Status.OPEN);
    }

    @Test
    void statusEnumHasOpenClosed() {
        assertThat(Gate.Status.values()).containsExactly(Gate.Status.OPEN, Gate.Status.CLOSED);
    }

    @Test
    void typeEnumHasEntryExit() {
        assertThat(Gate.Type.values()).containsExactly(Gate.Type.ENTRY, Gate.Type.EXIT);
    }
}
