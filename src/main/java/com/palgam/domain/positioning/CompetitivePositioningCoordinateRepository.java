package com.palgam.domain.positioning;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 3C 좌표 조회.
 *
 * <p>조회는 항상 한 실행 안으로 한정한다. {@code formulaVersion}이 다른 좌표를
 * 같은 지도에서 비교할 수 없기 때문이다.</p>
 */
public interface CompetitivePositioningCoordinateRepository
        extends JpaRepository<CompetitivePositioningCoordinate, Long> {

    List<CompetitivePositioningCoordinate> findByRunIdAndBlockIdIn(Long runId, Collection<Long> blockIds);

    Optional<CompetitivePositioningCoordinate> findByRunIdAndBlockId(Long runId, Long blockId);

    List<CompetitivePositioningCoordinate> findByRunIdAndStatusIn(Long runId, Collection<CoordinateStatus> statuses);
}
