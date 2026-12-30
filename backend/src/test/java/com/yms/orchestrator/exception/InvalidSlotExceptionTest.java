package com.yms.orchestrator.exception;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InvalidSlotExceptionTest {

    @Test
    void carriesMessage() {
        assertThatThrownBy(() -> {
            throw new InvalidSlotException("No valid slot");
        }).isInstanceOf(InvalidSlotException.class)
                .hasMessage("No valid slot");
    }
}
