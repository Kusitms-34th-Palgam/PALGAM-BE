package com.palgam.domain.user;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PositioningMapRepository extends JpaRepository<PositioningMap, Long> {

    /**
     * 소유자 확인까지 한 번에 한다.
     *
     * <p>타인 맵과 없는 맵을 같은 404로 응답해야 하므로, 조회 단계에서 소유자를 걸러
     * 존재 여부 자체를 구분하지 않는다.</p>
     */
    Optional<PositioningMap> findByIdAndUserId(Long id, Long userId);

    List<PositioningMap> findByUserIdOrderByUpdatedAtDescIdDesc(Long userId);
}
