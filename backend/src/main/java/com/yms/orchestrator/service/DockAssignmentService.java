package com.yms.orchestrator.service;

import com.yms.orchestrator.domain.Dock;
import com.yms.orchestrator.exception.DockNotFoundException;
import com.yms.orchestrator.exception.DockOccupiedException;
import com.yms.orchestrator.repository.DockRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Guards dock occupancy. Uses optimistic locking ({@code @Version} on
 * {@link Dock}) plus an explicit {@code OCCUPIED} check: two concurrent
 * assignments to the same dock cannot both succeed.
 */
@Service
public class DockAssignmentService {

    private final DockRepository dockRepository;

    public DockAssignmentService(DockRepository dockRepository) {
        this.dockRepository = dockRepository;
    }

    @Transactional
    public Dock assign(Long dockId) {
        Dock dock = dockRepository.findById(dockId)
                .orElseThrow(() -> new DockNotFoundException(dockId));
        if (dock.getStatus() == Dock.Status.OCCUPIED) {
            throw new DockOccupiedException("Dock " + dockId + " is already occupied");
        }
        dock.setStatus(Dock.Status.OCCUPIED);
        // saveAndFlush forces the optimistic-lock check inside this transaction,
        // so a concurrent write surfaces as ObjectOptimisticLockingFailureException.
        return dockRepository.saveAndFlush(dock);
    }

    @Transactional
    public Dock release(Long dockId) {
        Dock dock = dockRepository.findById(dockId)
                .orElseThrow(() -> new DockNotFoundException(dockId));
        dock.setStatus(Dock.Status.FREE);
        return dockRepository.saveAndFlush(dock);
    }
}
