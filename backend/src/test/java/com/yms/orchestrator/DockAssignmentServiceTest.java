package com.yms.orchestrator;

import com.yms.orchestrator.domain.Dock;
import com.yms.orchestrator.exception.DockNotFoundException;
import com.yms.orchestrator.exception.DockOccupiedException;
import com.yms.orchestrator.repository.DockRepository;
import com.yms.orchestrator.service.DockAssignmentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test (Mockito) for the dock-occupancy invariant logic.
 */
@ExtendWith(MockitoExtension.class)
class DockAssignmentServiceTest {

    @Mock
    DockRepository dockRepository;

    @InjectMocks
    DockAssignmentService service;

    @Test
    void assignFreeDockMarksOccupied() {
        Dock dock = new Dock();
        dock.setId(1L);
        dock.setStatus(Dock.Status.FREE);
        when(dockRepository.findById(1L)).thenReturn(Optional.of(dock));
        when(dockRepository.saveAndFlush(dock)).thenReturn(dock);

        Dock result = service.assign(1L);

        assertThat(result.getStatus()).isEqualTo(Dock.Status.OCCUPIED);
        verify(dockRepository).saveAndFlush(dock);
    }

    @Test
    void assignOccupiedDockThrowsConflict() {
        Dock dock = new Dock();
        dock.setId(1L);
        dock.setStatus(Dock.Status.OCCUPIED);
        when(dockRepository.findById(1L)).thenReturn(Optional.of(dock));

        assertThatThrownBy(() -> service.assign(1L))
                .isInstanceOf(DockOccupiedException.class);
        verify(dockRepository, never()).saveAndFlush(any());
    }

    @Test
    void assignMissingDockThrowsNotFound() {
        when(dockRepository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.assign(42L))
                .isInstanceOf(DockNotFoundException.class);
    }
}
