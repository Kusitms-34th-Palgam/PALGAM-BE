package com.palgam.domain.analysis;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BlockAnalysisRepository extends JpaRepository<BlockAnalysis, Long> {

    /** Block마다 최신 {@code version} 분석 한 건. 화면에 쓰는 현재 분석은 항상 이것이다. */
    @Query("""
            select ba from BlockAnalysis ba
            where ba.block.id in :blockIds
              and ba.version = (
                  select max(latest.version) from BlockAnalysis latest
                  where latest.block.id = ba.block.id
              )
            """)
    List<BlockAnalysis> findLatestByBlockIds(@Param("blockIds") Collection<Long> blockIds);

    @Query("""
            select ba from BlockAnalysis ba
            where ba.block.id = :blockId
              and ba.version = (
                  select max(latest.version) from BlockAnalysis latest
                  where latest.block.id = :blockId
              )
            """)
    Optional<BlockAnalysis> findLatestByBlockId(@Param("blockId") Long blockId);

    /** 최신 분석 중 점수가 산출된 Block 수. */
    @Query("""
            select count(ba) from BlockAnalysis ba
            where ba.overallScore is not null
              and ba.version = (
                  select max(latest.version) from BlockAnalysis latest
                  where latest.block.id = ba.block.id
              )
            """)
    long countLatestWithScore();

    /** 최신 분석 중 5축을 모두 측정한 Block 수. */
    @Query("""
            select count(ba) from BlockAnalysis ba
            where ba.overallScore is not null
              and ba.coverage is not null
              and ba.coverage >= 1
              and ba.version = (
                  select max(latest.version) from BlockAnalysis latest
                  where latest.block.id = ba.block.id
              )
            """)
    long countLatestWithFullCoverage();
}
