package com.yms.orchestrator.exception;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GateNotFoundExceptionTest {

    @Test
    void carriesMessage() {
        assertThatThrownBy(() -> {
            throw new GateNotFoundException("Gate missing");
        }).isInstanceOf(GateNotFoundException.class)
                .hasMessage("Gate missing");
    }
}
