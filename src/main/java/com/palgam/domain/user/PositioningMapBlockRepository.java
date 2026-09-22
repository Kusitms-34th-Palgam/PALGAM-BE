package com.palgam.domain.user;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PositioningMapBlockRepository extends JpaRepository<PositioningMapBlock, Long> {

    List<PositioningMapBlock> findByPositioningMapIdOrderByDisplayOrderAsc(Long positioningMapId);

    /**
     * 맵의 Block 배치를 지운다.
     *
     * <p>파생 삭제는 엔티티를 읽어 지연 삭제로 쌓기 때문에 부모보다 늦게 실행될 수 있다.
     * ERD가 FK 삭제 cascade를 정의하지 않았으므로 자식이 먼저 지워지는 순서를 애플리케이션이
     * 보장해야 한다. 그래서 즉시 실행되는 벌크 삭제를 쓴다.</p>
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from PositioningMapBlock pmb where pmb.positioningMap.id = :mapId")
    void deleteByPositioningMapId(@Param("mapId") Long mapId);

    /**
     * 목록 조회의 맵별·사업부별 Block 수.
     *
     * <p>맵마다 따로 세지 않고 한 번에 모아 센다. 총 개수는 사업부가 {@code NOT NULL}이므로
     * 이 집계의 합과 같다. 같은 것을 두 번 세지 않는다.</p>
     */
    @Query("""
            select new com.palgam.domain.user.PositioningMapDivisionCount(
                pmb.positioningMap.id, pmb.block.businessDivision, count(pmb))
            from PositioningMapBlock pmb
            where pmb.positioningMap.id in :mapIds
            group by pmb.positioningMap.id, pmb.block.businessDivision
            """)
    List<PositioningMapDivisionCount> countByPositioningMapIdsGroupedByDivision(
            @Param("mapIds") Collection<Long> mapIds);
}
