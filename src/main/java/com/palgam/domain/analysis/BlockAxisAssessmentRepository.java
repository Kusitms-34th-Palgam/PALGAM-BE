package com.palgam.domain.analysis;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BlockAxisAssessmentRepository extends JpaRepository<BlockAxisAssessment, Long> {

    List<BlockAxisAssessment> findByBlockAnalysisIdOrderByAxisAsc(Long blockAnalysisId);

    List<BlockAxisAssessment> findByBlockAnalysisIdInOrderByAxisAsc(Collection<Long> blockAnalysisIds);

    /**
     * 최신 분석 전체에서 한 번이라도 판정된 축.
     *
     * <p>여기에 없는 축은 전 Block에서 근거를 확보하지 못한 축이다. 행 자체가 없는 축도
     * 같은 의미이므로, 호출 측에서 전체 축 목록과의 차집합으로 미측정 축을 구한다.
     */
    @Query("""
            select distinct a.axis from BlockAxisAssessment a
            where a.status <> :unassessed
              and a.blockAnalysis.version = (
                  select max(latest.version) from BlockAnalysis latest
                  where latest.block.id = a.blockAnalysis.block.id
              )
            """)
    List<AxisType> findAssessedAxesInLatestAnalyses(@Param("unassessed") AssessmentStatus unassessed);
}
