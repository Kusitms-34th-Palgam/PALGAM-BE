package com.palgam.domain.collection;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface BlockRepository extends JpaRepository<Block, Long> {

    /**
     * 정렬 기준은 아직 확정되지 않았다(docs/specs/blocks-api.md "확정 필요").
     * 다만 페이지가 겹치거나 빠지지 않으려면 결정적 순서가 필요하므로 {@code id} 내림차순을 쓴다.
     */
    Page<Block> findAllByOrderByIdDesc(Pageable pageable);

    /**
     * 연관성 유형별 Block 수. 해당 Block이 하나도 없는 유형은 행 자체가 나오지 않으므로
     * 0건 유형을 생략하지 않으려면 호출 측에서 채워야 한다.
     */
    @Query("""
            select new com.palgam.domain.collection.BlockRelationTypeCount(b.relationType, count(b))
            from Block b
            group by b.relationType
            """)
    List<BlockRelationTypeCount> countGroupByRelationType();
}
