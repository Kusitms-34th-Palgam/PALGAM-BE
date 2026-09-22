package com.palgam.domain.collection;

import com.palgam.domain.analysis.BlockDetailSnapshot;
import com.palgam.domain.common.BusinessDivision;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public interface BlockRepository extends JpaRepository<Block, Long> {

    /**
     * 최신 상세 스냅샷의 종합 점수 내림차순. 목록이 표시하는 점수와 정렬 기준을 같은 행으로
     * 맞추기 위해 상세({@code block_detail_snapshot})의 Block별 최대 {@code version}만 본다.
     * 점수가 없는 Block은 마지막에 두고, 같은 점수는 {@code id} 내림차순으로 고정해 페이지
     * 경계가 흔들리지 않게 한다. {@code keyword}로 title 부분 일치(대소문자 무시) 필터링도
     * 겸한다 — 빈 문자열이면 모든 title이 {@code %%}에 걸려 사실상 필터가 없는 것과 같다
     * (호출 측에서 null을 빈 문자열로 정규화해서 넘긴다). null을 그대로 바인딩하면
     * PostgreSQL이 {@code concat()} 안에서 파라미터 타입을 추론하지 못해 에러가 나서
     * 이 방식을 쓴다.
     */
    @Query(
            value = """
                    select b from Block b
                    left join BlockDetailSnapshot snapshot on snapshot.block = b
                      and snapshot.version = (
                          select max(latest.version) from BlockDetailSnapshot latest
                          where latest.block = b
                      )
                    where lower(b.title) like lower(concat('%', :keyword, '%'))
                    order by
                      case when snapshot.overallScore is null then 1 else 0 end asc,
                      snapshot.overallScore desc,
                      b.id desc
                    """,
            countQuery = """
                    select count(b) from Block b
                    where lower(b.title) like lower(concat('%', :keyword, '%'))
                    """)
    Page<Block> findAllOrderByLatestOverallScoreDesc(@Param("keyword") String keyword, Pageable pageable);

    /**
     * 사업부별 Block 수. 해당 Block이 하나도 없는 사업부는 행 자체가 나오지 않으므로
     * 0건 사업부를 생략하지 않으려면 호출 측에서 채워야 한다.
     */
    @Query("""
            select new com.palgam.domain.collection.BlockBusinessDivisionCount(b.businessDivision, count(b))
            from Block b
            group by b.businessDivision
            """)
    List<BlockBusinessDivisionCount> countGroupByBusinessDivision();

    /**
     * 대시보드 급상승 추이 집계용. {@code [start, end)} 구간에 생성된 Block 전부가 대상이다
     * — {@code businessDivision}은 NOT NULL이라 미분류 Block이 없다.
     * 기간(주/일) 버킷 나누기와 라벨 계산은 호출 측에서 한다.
     */
    @Query("""
            select new com.palgam.domain.collection.BlockBusinessDivisionCreatedAt(b.businessDivision, b.createdAt)
            from Block b
            where b.createdAt >= :start and b.createdAt < :end
            """)
    List<BlockBusinessDivisionCreatedAt> findBusinessDivisionAndCreatedAtBetween(
            @Param("start") Instant start, @Param("end") Instant end);

    /**
     * 대시보드 주목할 시드 순위용. 최신 상세 스냅샷에 {@code overallScore}가 있는 Block만 대상이다
     * (미산출 Block은 순위에 아예 안 넣는다 — "높은 점수 상위 4개"에 점수 없는 게 낄 수 없다).
     * {@code businessDivision}이 {@code null}이면 전체 사업부를 대상으로 한다.
     */
    @Query("""
            select new com.palgam.domain.collection.BlockTopSignalRow(b.id, b.title, b.businessDivision, s.overallScore)
            from Block b
            join BlockDetailSnapshot s on s.block = b
              and s.version = (
                  select max(latest.version) from BlockDetailSnapshot latest where latest.block = b
              )
            where s.overallScore is not null
              and (:businessDivision is null or b.businessDivision = :businessDivision)
            order by s.overallScore desc, b.id desc
            """)
    List<BlockTopSignalRow> findTopByLatestOverallScore(
            @Param("businessDivision") BusinessDivision businessDivision, Pageable pageable);

    /**
     * 주어진 Block들에 대해, 어떤 시점({@code asOf}) 기준으로 "그때까지의 최신" 스냅샷의
     * {@code overallScore}. 그 시점보다 나중에 생긴 스냅샷은 무시한다 — 7일 전 대비 증감
     * 계산에 쓴다. 그 시점 이전에 스냅샷 이력이 없는 Block은 결과에서 빠진다(호출 측에서
     * null로 취급).
     */
    @Query("""
            select new com.palgam.domain.collection.BlockScoreAsOf(s.block.id, s.overallScore)
            from BlockDetailSnapshot s
            where s.block.id in :blockIds
              and s.analyzedAt <= :asOf
              and s.version = (
                  select max(latest.version) from BlockDetailSnapshot latest
                  where latest.block.id = s.block.id and latest.analyzedAt <= :asOf
              )
            """)
    List<BlockScoreAsOf> findLatestScoreAsOf(@Param("blockIds") List<Long> blockIds, @Param("asOf") Instant asOf);

    /**
     * 대시보드 주요 키워드 순위용. 전체 Block.keywords(JSONB 문자열 배열)를 펼쳐서
     * 키워드별 등장 횟수를 센다. 동률이면 가나다(코드포인트) 오름차순으로 고정해
     * 순위가 흔들리지 않게 한다.
     *
     * <p>{@code COLLATE "C"}를 명시한다 — DB 기본 collation(예: {@code en_US.utf8})에
     * 맡기면 코드포인트 순서를 보장 못 한다. UTF-8 DB에서 {@code C} collation은
     * 바이트 순서로 비교하며, 이는 코드포인트 순서와 같다.
     */
    @Query(value = """
            select kw as name, count(*) as count
            from block b, jsonb_array_elements_text(b.keywords) as kw
            group by kw
            order by count(*) desc, kw COLLATE "C" asc
            limit :limit
            """, nativeQuery = true)
    List<KeywordCount> findTopKeywords(@Param("limit") int limit);

    /** 대시보드 요약용. {@code since} 이후(포함) 생성된 Block 수. */
    long countByCreatedAtGreaterThanEqual(Instant since);

    /**
     * 대시보드 요약용. {@code [start, end)} 구간에 생성된 Block 수 — 지난주 신규 시드 수
     * 계산에 쓴다. {@code findBusinessDivisionAndCreatedAtBetween}과 같은 경계 규칙이다.
     */
    @Query("select count(b) from Block b where b.createdAt >= :start and b.createdAt < :end")
    long countCreatedBetween(@Param("start") Instant start, @Param("end") Instant end);

    /** 대시보드 요약용. 최신 상세 스냅샷의 {@code overallScore}가 {@code threshold} 이상인 Block 수(지금 시점). */
    @Query("""
            select count(b) from Block b
            join BlockDetailSnapshot s on s.block = b
              and s.version = (select max(latest.version) from BlockDetailSnapshot latest where latest.block = b)
            where s.overallScore >= :threshold
            """)
    long countByLatestOverallScoreGreaterThanEqual(@Param("threshold") BigDecimal threshold);

    /**
     * 대시보드 요약용. {@code asOf} 시점까지의 최신 상세 스냅샷의 {@code overallScore}가
     * {@code threshold} 이상인 Block 수 — 전주 대비 증감 계산의 기준값(지난주 스냅샷)이다.
     */
    @Query("""
            select count(b) from Block b
            join BlockDetailSnapshot s on s.block = b
              and s.analyzedAt <= :asOf
              and s.version = (
                  select max(latest.version) from BlockDetailSnapshot latest
                  where latest.block = b and latest.analyzedAt <= :asOf
              )
            where s.overallScore >= :threshold
            """)
    long countByScoreAsOfGreaterThanEqual(@Param("threshold") BigDecimal threshold, @Param("asOf") Instant asOf);

    /**
     * 대시보드 요약용. {@code laterAsOf} 시점 기준 최신 {@code overallScore}가
     * {@code earlierAsOf} 시점 기준 최신 {@code overallScore}보다 큰 Block 수(급상승).
     * {@code laterAsOf}에 지금 시각을 넘기면 "지금 기준"이 된다. 두 시점 중 하나라도
     * 그 이전 스냅샷 이력이 없는 Block(신규 Block)은 비교 대상이 없어 자동으로 빠진다.
     */
    @Query("""
            select count(b) from Block b
            join BlockDetailSnapshot laterSnapshot on laterSnapshot.block = b
              and laterSnapshot.analyzedAt <= :laterAsOf
              and laterSnapshot.version = (
                  select max(l.version) from BlockDetailSnapshot l where l.block = b and l.analyzedAt <= :laterAsOf
              )
            join BlockDetailSnapshot earlierSnapshot on earlierSnapshot.block = b
              and earlierSnapshot.analyzedAt <= :earlierAsOf
              and earlierSnapshot.version = (
                  select max(l.version) from BlockDetailSnapshot l where l.block = b and l.analyzedAt <= :earlierAsOf
              )
            where laterSnapshot.overallScore > earlierSnapshot.overallScore
            """)
    long countRisingBetween(@Param("earlierAsOf") Instant earlierAsOf, @Param("laterAsOf") Instant laterAsOf);

    /** 대시보드 요약 점수 분포용. 최신 상세 스냅샷에 {@code overallScore}가 있는 Block 전부의 점수. */
    @Query("""
            select s.overallScore from Block b
            join BlockDetailSnapshot s on s.block = b
              and s.version = (select max(latest.version) from BlockDetailSnapshot latest where latest.block = b)
            where s.overallScore is not null
            """)
    List<BigDecimal> findAllLatestOverallScores();

    /**
     * 대시보드 요약 주간 동향 요약(AI)의 입력용. 최신 {@code overallScore}가
     * {@code threshold} 이상인 고득점 Block을 점수 내림차순으로 상위 N개 가져온다.
     */
    @Query("""
            select b from Block b
            join BlockDetailSnapshot s on s.block = b
              and s.version = (select max(latest.version) from BlockDetailSnapshot latest where latest.block = b)
            where s.overallScore >= :threshold
            order by s.overallScore desc, b.id desc
            """)
    List<Block> findTopByLatestOverallScoreGreaterThanEqual(
            @Param("threshold") BigDecimal threshold, Pageable pageable);
}
