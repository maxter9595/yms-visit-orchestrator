package com.yms.orchestrator.repository;

import com.yms.orchestrator.domain.Gate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface GateRepository extends JpaRepository<Gate, Long> {

    Optional<Gate> findByType(Gate.Type type);
}
