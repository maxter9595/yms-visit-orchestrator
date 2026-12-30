package com.yms.orchestrator.exception;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class YardSlotNotFoundExceptionTest {

    @Test
    void formatsMessageWithId() {
        assertThatThrownBy(() -> {
            throw new YardSlotNotFoundException(42L);
        }).isInstanceOf(YardSlotNotFoundException.class)
                .hasMessage("Yard slot not found: 42");
    }
}
