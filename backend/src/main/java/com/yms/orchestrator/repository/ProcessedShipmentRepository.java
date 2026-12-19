package com.yms.orchestrator.repository;

import com.yms.orchestrator.domain.ProcessedShipment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedShipmentRepository extends JpaRepository<ProcessedShipment, Long> {

    boolean existsByShipmentId(String shipmentId);
}
