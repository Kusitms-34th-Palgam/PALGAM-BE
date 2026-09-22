package com.palgam.domain.collection;

import com.palgam.domain.analysis.BlockCustomerEvidence;
import com.palgam.domain.analysis.BlockDetailSnapshot;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BlockMegaTrendRepository extends JpaRepository<BlockMegaTrend, Long> {

    @Query("""
            select bmt from BlockMegaTrend bmt
            join fetch bmt.megaTrend
            where bmt.block.id in :blockIds
            order by bmt.displayOrder asc
            """)
    List<BlockMegaTrend> findWithMegaTrendByBlockIds(@Param("blockIds") Collection<Long> blockIds);

    /**
     * 카테고리×채널 히트맵 셀. 같은 (megaTrend, channel) 조합이라도 Block은 distinct로
     * 센다 — 한 Block이 같은 Channel에 근거를 여러 개 남겼어도 그 셀에서는 한 번만 센다.
     * 반대로 한 Block이 서로 다른 Channel에 근거가 있으면 같은 행(megaTrend) 안에서
     * 그 채널들의 셀 각각에 중복으로 잡힌다 — rowTotal과 셀 합이 다를 수 있는 이유다.
     * 최신 상세 스냅샷의 고객 근거를 기준으로 집계한다.
     */
    @Query("""
            select new com.palgam.domain.collection.HeatmapCellRow(
                bmt.megaTrend.id, c.id, count(distinct bmt.block.id))
            from BlockMegaTrend bmt
            join BlockDetailSnapshot s on s.block = bmt.block
              and s.version = (
                  select max(latest.version) from BlockDetailSnapshot latest
                  where latest.block = bmt.block
              )
            join BlockCustomerEvidence bce on bce.snapshot = s
            join Channel c on (c.code = bce.channel or c.name = bce.channel)
            where bmt.megaTrend.id in :megaTrendIds and c.id in :channelIds
            group by bmt.megaTrend.id, c.id
            """)
    List<HeatmapCellRow> findCellCounts(@Param("megaTrendIds") Collection<Long> megaTrendIds,
                                        @Param("channelIds") Collection<Long> channelIds);
}
