package com.yms.orchestrator.repository;

import com.yms.orchestrator.domain.Dock;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DockRepository extends JpaRepository<Dock, Long> {
}
