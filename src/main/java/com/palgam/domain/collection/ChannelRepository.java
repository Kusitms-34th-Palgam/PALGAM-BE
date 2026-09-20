package com.palgam.domain.collection;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ChannelRepository extends JpaRepository<Channel, Long> {

    /**
     * 카테고리×채널 히트맵의 열 선정용. 근거가 하나도 없는 Channel은 후보에서 빠진다
     * (INNER JOIN). 동률이면 별도 기준 없이 DB가 정한 순서를 그대로 둔다.
     */
    @Query("""
            select new com.palgam.domain.collection.ChannelColumnTotal(
                c.id, c.name, count(distinct be.block.id))
            from Channel c
            join BlockEvidence be on be.channel = c
            group by c.id, c.name
            order by count(distinct be.block.id) desc
            """)
    List<ChannelColumnTotal> findTopByEvidenceBlockCount(Pageable pageable);
}
