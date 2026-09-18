package com.palgam.domain.collection;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface BlockRepository extends JpaRepository<Block, Long> {

    /**
     * 최신 분석의 종합 점수 내림차순. 점수가 아직 없는 Block은 마지막에 두고, 같은 점수는
     * {@code id} 내림차순으로 고정해 페이지 경계가 흔들리지 않게 한다.
     */
    @Query(
            value = """
                    select b from Block b
                    left join BlockAnalysis ba on ba.block = b
                      and ba.version = (
                          select max(latest.version) from BlockAnalysis latest
                          where latest.block = b
                      )
                    order by
                      case when ba.overallScore is null then 1 else 0 end asc,
                      ba.overallScore desc,
                      b.id desc
                    """,
            countQuery = "select count(b) from Block b")
    Page<Block> findAllOrderByLatestOverallScoreDesc(Pageable pageable);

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

    /**
     * 대시보드 급상승 추이 집계용. {@code [start, end)} 구간에 생성된 Block 중 연관성
     * 유형이 있는 것만 대상이다. 기간(주/일) 버킷 나누기와 라벨 계산은 호출 측에서 한다.
     */
    @Query("""
            select new com.palgam.domain.collection.BlockRelationTypeCreatedAt(b.relationType, b.createdAt)
            from Block b
            where b.relationType is not null
              and b.createdAt >= :start and b.createdAt < :end
            """)
    List<BlockRelationTypeCreatedAt> findRelationTypeAndCreatedAtBetween(
            @Param("start") Instant start, @Param("end") Instant end);
}
