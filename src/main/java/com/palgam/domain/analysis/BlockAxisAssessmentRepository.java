package com.palgam.domain.analysis;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BlockAxisAssessmentRepository extends JpaRepository<BlockAxisAssessment, Long> {

    List<BlockAxisAssessment> findByBlockAnalysisIdOrderByAxisAsc(Long blockAnalysisId);

    List<BlockAxisAssessment> findByBlockAnalysisIdInOrderByAxisAsc(Collection<Long> blockAnalysisIds);
}
