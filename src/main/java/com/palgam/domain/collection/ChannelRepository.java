package com.palgam.domain.collection;

import com.palgam.domain.analysis.BlockCustomerEvidence;
import com.palgam.domain.analysis.BlockDetailSnapshot;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ChannelRepository extends JpaRepository<Channel, Long> {

    /**
     * 카테고리×채널 히트맵의 열 선정용. 근거가 하나도 없는 Channel은 후보에서 빠진다
     * (INNER JOIN). 최신 상세 스냅샷의 고객 근거에 연결된 distinct Block 수 기준이다.
     * 동률이면 별도 기준 없이 DB가 정한 순서를 그대로 둔다.
     */
    @Query("""
            select new com.palgam.domain.collection.ChannelColumnTotal(
                c.id, c.name, count(distinct s.block.id))
            from Channel c
            join BlockCustomerEvidence bce on (bce.channel = c.code or bce.channel = c.name)
            join BlockDetailSnapshot s on bce.snapshot = s
              and s.version = (
                  select max(latest.version) from BlockDetailSnapshot latest
                  where latest.block = s.block
              )
            group by c.id, c.name
            order by count(distinct s.block.id) desc
            """)
    List<ChannelColumnTotal> findTopByEvidenceBlockCount(Pageable pageable);
}
