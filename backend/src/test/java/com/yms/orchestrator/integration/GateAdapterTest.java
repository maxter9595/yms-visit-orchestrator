package com.yms.orchestrator.integration;

import com.yms.orchestrator.domain.Gate;
import com.yms.orchestrator.exception.GateNotFoundException;
import com.yms.orchestrator.repository.GateRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GateAdapterTest {

    @Mock
    GateRepository gateRepository;

    @InjectMocks
    GateAdapter gateAdapter;

    @Test
    void openSetsStatusOpenAndSaves() {
        Gate gate = new Gate();
        gate.setStatus(Gate.Status.CLOSED);
        when(gateRepository.findById(1L)).thenReturn(Optional.of(gate));

        gateAdapter.open(1L);

        assertThat(gate.getStatus()).isEqualTo(Gate.Status.OPEN);
        verify(gateRepository).save(gate);
    }

    @Test
    void closeSetsStatusClosedAndSaves() {
        Gate gate = new Gate();
        gate.setStatus(Gate.Status.OPEN);
        when(gateRepository.findById(2L)).thenReturn(Optional.of(gate));

        gateAdapter.close(2L);

        assertThat(gate.getStatus()).isEqualTo(Gate.Status.CLOSED);
        verify(gateRepository).save(gate);
    }

    @Test
    void openThrowsWhenGateMissing() {
        when(gateRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> gateAdapter.open(99L))
                .isInstanceOf(GateNotFoundException.class)
                .hasMessageContaining("Gate not found: 99");
    }
}
