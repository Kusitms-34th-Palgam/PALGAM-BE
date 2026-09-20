package com.palgam.domain.trend;

import com.palgam.domain.collection.MegaTrendRowTotal;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MegaTrendRepository extends JpaRepository<MegaTrend, Long> {

    List<MegaTrend> findAllByOrderBySortOrderAsc();

    /**
     * 카테고리×채널 히트맵의 행 선정용. 연결된 distinct Block이 하나도 없는 MegaTrend는
     * 후보에서 빠진다(INNER JOIN) — 데이터가 전혀 없는 카테고리를 히트맵에 0으로 채워
     * 보여줄 이유가 없다. 동률이면 별도 기준 없이 DB가 정한 순서를 그대로 둔다.
     */
    @Query("""
            select new com.palgam.domain.collection.MegaTrendRowTotal(
                mt.id, mt.name, count(distinct bmt.block.id))
            from MegaTrend mt
            join BlockMegaTrend bmt on bmt.megaTrend = mt
            group by mt.id, mt.name
            order by count(distinct bmt.block.id) desc
            """)
    List<MegaTrendRowTotal> findTopByConnectedBlockCount(Pageable pageable);
}
