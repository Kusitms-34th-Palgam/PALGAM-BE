package com.palgam.domain.positioning;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 지표별 원시 관측 조회.
 *
 * <p>좌표가 만들어지지 않은 이유를 화면에 설명하려면 계산 결과만으로는 부족하다.
 * 어떤 회사의 어떤 지표가 어떤 상태였는지는 이 관측에만 남는다.</p>
 */
public interface CompetitiveObservationRepository extends JpaRepository<CompetitiveObservation, Long> {

    List<CompetitiveObservation> findByRunIdAndBlockId(Long runId, Long blockId);

    List<CompetitiveObservation> findByRunIdAndBlockIdAndMetric(Long runId, Long blockId, PositioningMetric metric);
}
