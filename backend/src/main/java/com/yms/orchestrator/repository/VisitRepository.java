package com.yms.orchestrator.repository;

import com.yms.orchestrator.domain.Visit;
import com.yms.orchestrator.domain.VisitStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VisitRepository extends JpaRepository<Visit, Long> {

    List<Visit> findAllByOrderByIdDesc();

    List<Visit> findByStatusOrderByIdDesc(VisitStatus status);
}
