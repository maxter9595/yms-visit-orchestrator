package com.yms.orchestrator;

import com.yms.orchestrator.domain.Dock;
import com.yms.orchestrator.domain.Visit;
import com.yms.orchestrator.domain.VisitStatus;
import com.yms.orchestrator.exception.DockOccupiedException;
import com.yms.orchestrator.service.VisitService;
import jakarta.persistence.OptimisticLockException;
import org.hibernate.StaleStateException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the "no two trucks in one dock" invariant under concurrency.
 *
 * <p>{@link #assignSameDockConcurrentlyOnlyOneSucceeds} drives the real service
 * with two parallel assignments to the same dock and expects exactly one to
 * succeed while the other fails with a conflict. {@link #optimisticLockDetectsConcurrentModification}
 * deterministically demonstrates that {@code @Version} on {@link Dock} turns a
 * lost update into a detectable failure.
 */
class DockConcurrencyTest extends AbstractIntegrationTest {

    @Autowired
    VisitService visitService;

    @Autowired
    PlatformTransactionManager transactionManager;

    @Test
    void assignSameDockConcurrentlyOnlyOneSucceeds() throws Exception {
        Dock dock = createDock();
        Visit v1 = createVisitIn(VisitStatus.IN_YARD);
        Visit v2 = createVisitIn(VisitStatus.IN_YARD);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger conflict = new AtomicInteger();

        Future<?> f1 = pool.submit(() -> runAssign(start, success, conflict, v1.getId(), dock.getId()));
        Future<?> f2 = pool.submit(() -> runAssign(start, success, conflict, v2.getId(), dock.getId()));

        start.countDown();
        f1.get(30, TimeUnit.SECONDS);
        f2.get(30, TimeUnit.SECONDS);
        pool.shutdown();

        assertThat(success.get()).as("exactly one assignment must succeed").isEqualTo(1);
        assertThat(conflict.get()).as("exactly one assignment must fail with 409").isEqualTo(1);

        assertThat(dockRepository.findById(dock.getId()).orElseThrow().getStatus())
                .isEqualTo(Dock.Status.OCCUPIED);

        long assigned = visitRepository.findAll().stream()
                .filter(v -> dock.getId().equals(v.getDockId()))
                .count();
        assertThat(assigned).isEqualTo(1);
    }

    @Test
    void optimisticLockDetectsConcurrentModification() throws Exception {
        Dock dock = createDock();
        Long dockId = dock.getId();

        CountDownLatch loaded = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        ExecutorService pool = Executors.newFixedThreadPool(2);

        Runnable task = () -> {
            try {
                new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                    Dock d = dockRepository.findById(dockId).orElseThrow();
                    d.setStatus(Dock.Status.OCCUPIED);
                    dockRepository.save(d);
                    loaded.countDown();
                    try {
                        go.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });
            } catch (Throwable t) {
                failure.set(t);
            }
        };

        Future<?> f1 = pool.submit(task);
        Future<?> f2 = pool.submit(task);

        assertThat(loaded.await(10, TimeUnit.SECONDS)).isTrue();
        go.countDown();
        f1.get(30, TimeUnit.SECONDS);
        f2.get(30, TimeUnit.SECONDS);
        pool.shutdown();

        assertThat(failure.get())
                .as("one of the two transactions must fail with an optimistic lock error")
                .isNotNull();
        assertThat(isOptimisticLockFailure(failure.get()))
                .as("expected an optimistic-lock failure but got: %s", failure.get())
                .isTrue();
    }

    private void runAssign(CountDownLatch start, AtomicInteger success, AtomicInteger conflict,
                           Long visitId, Long dockId) {
        try {
            start.await();
            visitService.dockAssign(visitId, dockId);
            success.incrementAndGet();
        } catch (Exception e) {
            if (e instanceof DockOccupiedException || isOptimisticLockFailure(e)) {
                conflict.incrementAndGet();
            } else {
                throw new RuntimeException("Unexpected exception during dock assignment", e);
            }
        }
    }

    private static boolean isOptimisticLockFailure(Throwable t) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (c instanceof ObjectOptimisticLockingFailureException
                    || c instanceof OptimisticLockException
                    || c instanceof StaleStateException) {
                return true;
            }
        }
        return false;
    }
}
