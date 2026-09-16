package com.palgam.domain.positioning;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 3C 좌표 실행 조회.
 *
 * <p>Spring은 이 테이블에 쓰지 않는다. 적재 주체는 Python 파이프라인이다.</p>
 */
public interface CompetitivePositioningRunRepository extends JpaRepository<CompetitivePositioningRun, Long> {

    Optional<CompetitivePositioningRun> findByRunKey(String runKey);

    /**
     * 가장 최근에 산출된 실행 한 건.
     *
     * <p>좌표는 실행 단위로만 비교 가능하다. 여러 실행의 좌표를 한 지도에 섞지
     * 않으려면 조회는 항상 한 실행을 먼저 고른 뒤 그 실행의 좌표만 읽는다.</p>
     */
    Optional<CompetitivePositioningRun> findFirstByOrderByGeneratedAtDescIdDesc();
}
