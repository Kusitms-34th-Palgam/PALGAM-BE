package com.palgam.api.block;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.palgam.TestcontainersConfiguration;
import com.palgam.domain.analysis.BlockAnalysis;
import com.palgam.domain.analysis.BlockAnalysisRepository;
import com.palgam.domain.analysis.AssessmentStatus;
import com.palgam.domain.analysis.AxisType;
import com.palgam.domain.analysis.BlockAxisAssessment;
import com.palgam.domain.analysis.BlockAxisAssessmentRepository;
import com.palgam.domain.collection.Block;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.collection.RelationType;
import com.palgam.domain.common.BusinessDivision;
import com.palgam.domain.user.User;
import com.palgam.domain.user.UserRepository;
import com.palgam.domain.user.RecentBlockView;
import com.palgam.domain.user.RecentBlockViewRepository;
import com.palgam.global.security.JwtProvider;
import java.math.BigDecimal;
import java.time.Instant;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class BlockControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BlockRepository blockRepository;

    @Autowired
    private BlockAnalysisRepository blockAnalysisRepository;

    @Autowired
    private BlockAxisAssessmentRepository blockAxisAssessmentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RecentBlockViewRepository recentBlockViewRepository;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String accessToken;
    private Long userId;

    @BeforeEach
    void seedUser() {
        User user = userRepository.save(new User(
                "block-test-" + System.nanoTime(), "블록 조회 테스트", null, BusinessDivision.LIVING_SOLUTION, "hash"));
        userId = user.getId();
        accessToken = jwtProvider.createAccessToken(userId);
    }

    @Test
    @Transactional
    @DisplayName("인증 없이 호출하면 401과 AUTH_002를 반환한다")
    void rejectsUnauthenticatedRequest() throws Exception {
        mockMvc.perform(get("/api/blocks"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
    }

    @Test
    @Transactional
    @DisplayName("size가 허용 범위를 벗어나면 400과 COMMON_001을 반환한다")
    void rejectsOutOfRangeSize() throws Exception {
        mockMvc.perform(get("/api/blocks").param("size", "101").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("COMMON_001"));
    }

    @Test
    @Transactional
    @DisplayName("분석이 없는 블록은 scoreStatus가 PENDING이고 점수가 null이다")
    void returnsPendingWhenAnalysisMissing() throws Exception {
        Block block = saveBlock("분석 전 블록");

        mockMvc.perform(get("/api/blocks").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].scoreStatus".formatted(block.getId()))
                        .value("PENDING"))
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].overallScore".formatted(block.getId()))
                        .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.nullValue())));
    }

    @Test
    @Transactional
    @DisplayName("최신 분석이 있어도 점수가 미산출이면 PENDING으로 반환한다")
    void returnsPendingWhenLatestAnalysisHasNoScore() throws Exception {
        Block block = saveBlock("점수 미산출 블록");
        saveAnalysis(block, 1, null, null);

        mockMvc.perform(get("/api/blocks").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].scoreStatus".formatted(block.getId()))
                        .value("PENDING"))
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].coverage".formatted(block.getId()))
                        .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.nullValue())));
    }

    @Test
    @Transactional
    @DisplayName("overallScore가 0.00이면 PENDING이 아니라 점수 있는 상태로 반환한다")
    void treatsZeroScoreAsMeasuredValue() throws Exception {
        Block block = saveBlock("제조사 주장만 확인된 블록");
        saveAnalysis(block, 1, new BigDecimal("0.00"), new BigDecimal("0.55"));

        mockMvc.perform(get("/api/blocks").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].scoreStatus".formatted(block.getId()))
                        .value("PARTIAL"))
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].overallScore".formatted(block.getId()))
                        .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.notNullValue())));
    }

    @Test
    @Transactional
    @DisplayName("coverage가 1.00이면 SCORED, 미만이면 PARTIAL로 구분한다")
    void separatesFullAndPartialCoverage() throws Exception {
        Block full = saveBlock("5축 모두 측정된 블록");
        saveAnalysis(full, 1, new BigDecimal("72.50"), BigDecimal.ONE);
        Block partial = saveBlock("일부 축만 측정된 블록");
        saveAnalysis(partial, 1, new BigDecimal("54.76"), new BigDecimal("0.70"));

        mockMvc.perform(get("/api/blocks").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].scoreStatus".formatted(full.getId()))
                        .value("SCORED"))
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].scoreStatus".formatted(partial.getId()))
                        .value("PARTIAL"));
    }

    @Test
    @Transactional
    @DisplayName("점수는 해당 블록의 최신 version 분석만 사용한다")
    void usesLatestAnalysisVersionOnly() throws Exception {
        Block block = saveBlock("여러 버전이 있는 블록");
        saveAnalysis(block, 1, new BigDecimal("10.00"), new BigDecimal("0.50"));
        saveAnalysis(block, 4, new BigDecimal("88.00"), BigDecimal.ONE);

        mockMvc.perform(get("/api/blocks").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].overallScore".formatted(block.getId()))
                        .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.comparesEqualTo(88.0))));
    }

    @Test
    @Transactional
    @DisplayName("totalCount는 페이지 건수가 아니라 전체 블록 수다")
    void totalCountCountsAllBlocks() throws Exception {
        saveBlock("첫 블록");
        saveBlock("둘째 블록");
        saveBlock("셋째 블록");

        mockMvc.perform(get("/api/blocks")
                        .param("size", "1")
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.totalCount")
                        .value(org.hamcrest.Matchers.greaterThanOrEqualTo(3)));
    }

    @Test
    @Transactional
    @DisplayName("목록은 최신 overallScore 내림차순이며 미산출 점수는 마지막에 둔다")
    void ordersByLatestOverallScoreDescendingWithPendingLast() throws Exception {
        Block highScore = saveBlock("높은 점수 블록");
        saveAnalysis(highScore, 1, new BigDecimal("88.00"), BigDecimal.ONE);
        Block lowScore = saveBlock("낮은 점수 블록");
        saveAnalysis(lowScore, 1, new BigDecimal("12.00"), BigDecimal.ONE);
        Block pending = saveBlock("분석 대기 블록");

        mockMvc.perform(get("/api/blocks")
                        .param("size", "3")
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].id").value(highScore.getId()))
                .andExpect(jsonPath("$.data.items[1].id").value(lowScore.getId()))
                .andExpect(jsonPath("$.data.items[2].id").value(pending.getId()));
    }

    @Test
    @Transactional
    @DisplayName("개수 조회는 0건 유형도 생략하지 않고 5개 유형을 모두 반환한다")
    void returnsEveryRelationTypeIncludingZero() throws Exception {
        mockMvc.perform(get("/api/blocks/counts").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.counts.length()").value(5))
                .andExpect(jsonPath("$.data.counts[*].relationType")
                        .value(org.hamcrest.Matchers.containsInAnyOrder(
                                "FUTURE", "INNOVATION", "STABLE", "EXPANSION", "UNCLASSIFIED")));
    }

    @Test
    @Transactional
    @DisplayName("연관성이 없는 블록은 UNCLASSIFIED로만 집계되고 counts 합은 totalCount와 같다")
    void countsUnclassifiedSeparatelyAndSumsToTotal() throws Exception {
        blockRepository.save(new Block(
                "미분류 블록",
                "조회 테스트 fixture",
                BusinessDivision.LIVING_SOLUTION,
                null,
                JsonNodeFactory.instance.arrayNode()));
        saveBlock("혁신 블록");

        String body = mockMvc.perform(get("/api/blocks/counts")
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.counts[?(@.relationType == 'UNCLASSIFIED')].count")
                        .value(org.hamcrest.Matchers.hasItem(
                                org.hamcrest.Matchers.greaterThanOrEqualTo(1))))
                .andReturn().getResponse().getContentAsString();

        com.fasterxml.jackson.databind.JsonNode data =
                new com.fasterxml.jackson.databind.ObjectMapper().readTree(body).get("data");
        long sum = 0;
        for (com.fasterxml.jackson.databind.JsonNode count : data.get("counts")) {
            sum += count.get("count").asLong();
        }
        org.assertj.core.api.Assertions.assertThat(sum).isEqualTo(data.get("totalCount").asLong());
    }

    @Test
    @Transactional
    @DisplayName("존재하지 않는 블록 상세를 요청하면 404와 BLOCK_001을 반환한다")
    void returnsNotFoundForUnknownBlock() throws Exception {
        mockMvc.perform(get("/api/blocks/{blockId}", 999_999_999L)
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("BLOCK_001"));
    }

    @Test
    @Transactional
    @DisplayName("Block 상세를 조회하면 최근 본 기록을 만들고 재조회 시 시각만 갱신한다")
    void recordsAndRefreshesRecentBlockView() throws Exception {
        Block block = saveBlock("최근 본 기록 블록");

        mockMvc.perform(get("/api/blocks/{blockId}", block.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk());

        Assertions.assertThat(recentBlockViewRepository.countByUserIdAndBlockId(userId(), block.getId())).isOne();
        RecentBlockView firstView = recentBlockViewRepository.findByUserIdAndBlockId(userId(), block.getId())
                .orElseThrow();
        firstView.markViewedAt(Instant.parse("2000-01-01T00:00:00Z"));
        recentBlockViewRepository.saveAndFlush(firstView);

        mockMvc.perform(get("/api/blocks/{blockId}", block.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk());

        RecentBlockView refreshedView = recentBlockViewRepository.findByUserIdAndBlockId(userId(), block.getId())
                .orElseThrow();
        Assertions.assertThat(recentBlockViewRepository.countByUserIdAndBlockId(userId(), block.getId())).isOne();
        Assertions.assertThat(refreshedView.getViewedAt()).isAfter(Instant.parse("2000-01-01T00:00:00Z"));
    }

    @Test
    @Transactional
    @DisplayName("상세 조회 기록은 사용자와 Block마다 독립적이다")
    void recordsRecentBlockViewsIndependently() throws Exception {
        Block firstBlock = saveBlock("첫 번째 최근 본 블록");
        Block secondBlock = saveBlock("두 번째 최근 본 블록");
        User otherUser = userRepository.save(new User(
                "other-block-test-" + System.nanoTime(), "다른 블록 조회 테스트", null,
                BusinessDivision.LIVING_SOLUTION, "hash"));

        mockMvc.perform(get("/api/blocks/{blockId}", firstBlock.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/blocks/{blockId}", secondBlock.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/blocks/{blockId}", firstBlock.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherUser.getId())))
                .andExpect(status().isOk());

        Assertions.assertThat(recentBlockViewRepository.countByUserIdAndBlockId(userId(), firstBlock.getId())).isOne();
        Assertions.assertThat(recentBlockViewRepository.countByUserIdAndBlockId(userId(), secondBlock.getId())).isOne();
        Assertions.assertThat(recentBlockViewRepository.countByUserIdAndBlockId(otherUser.getId(), firstBlock.getId()))
                .isOne();
        Assertions.assertThat(recentBlockViewRepository.count()).isEqualTo(3);
    }

    @Test
    @Transactional
    @DisplayName("목록·개수·없는 Block 상세 조회는 최근 본 기록을 남기지 않는다")
    void doesNotRecordRecentViewForNonDetailOrMissingBlock() throws Exception {
        Block block = saveBlock("조회 기록 비대상 블록");
        long before = recentBlockViewRepository.count();

        mockMvc.perform(get("/api/blocks").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/blocks/counts").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/blocks/{blockId}", 999_999_999L)
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isNotFound());

        Assertions.assertThat(recentBlockViewRepository.count()).isEqualTo(before);
        Assertions.assertThat(recentBlockViewRepository.countByUserIdAndBlockId(userId(), block.getId())).isZero();
    }

    @Test
    @Transactional
    @DisplayName("상세 스냅샷이 없는 블록은 PENDING과 null 섹션으로 200을 반환한다")
    void returnsPendingDetailWithoutSnapshot() throws Exception {
        Block block = saveBlock("분석도 댓글도 없는 블록");

        mockMvc.perform(get("/api/blocks/{blockId}", block.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value(block.getTitle()))
                .andExpect(jsonPath("$.data.overall.status").value("PENDING"))
                .andExpect(jsonPath("$.data.overall.score").doesNotExist())
                .andExpect(jsonPath("$.data.customerEvidence").doesNotExist())
                .andExpect(jsonPath("$.data.market").doesNotExist())
                .andExpect(jsonPath("$.data.lgOpportunity").doesNotExist());
    }

    @Test
    @Transactional
    @DisplayName("목록용 기존 분석은 상세 스냅샷이 없을 때 상세 계약으로 노출하지 않는다")
    void doesNotReuseLegacyAnalysisForDetail() throws Exception {
        Block block = saveBlock("분석이 있는 블록");
        saveAnalysis(block, 1, new BigDecimal("10.00"), new BigDecimal("0.50"));
        BlockAnalysis latest = blockAnalysisRepository.save(new BlockAnalysis(
                block,
                4,
                new BigDecimal("54.76"),
                new BigDecimal("0.70"),
                null,
                JsonNodeFactory.instance.arrayNode(),
                JsonNodeFactory.instance.arrayNode(),
                Instant.parse("2026-09-12T13:15:06Z")));
        blockAxisAssessmentRepository.save(new BlockAxisAssessment(
                latest, AxisType.PAIN, (short) 2, AssessmentStatus.SUPPORTED, "제3자 독립 출처 1곳"));
        blockAxisAssessmentRepository.save(new BlockAxisAssessment(
                latest, AxisType.COMMITMENT, null, AssessmentStatus.UNASSESSED, null));

        mockMvc.perform(get("/api/blocks/{blockId}", block.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overall.status").value("PENDING"))
                .andExpect(jsonPath("$.data.overall.score").doesNotExist())
                .andExpect(jsonPath("$.data.customerEvidence").doesNotExist());
    }

    @Test
    @Transactional
    @DisplayName("기존 분석 근거 JSON은 새 상세 응답에 섞이지 않는다")
    void doesNotExposeLegacyEvidenceInDetail() throws Exception {
        Block block = saveBlock("근거가 있는 블록");
        var whyTrending = JsonNodeFactory.instance.arrayNode();
        var entry = JsonNodeFactory.instance.objectNode();
        entry.put("text", "PAIN 2/4 · 제3자 독립 출처 1곳");
        entry.put("sourceUrl", "https://example.com/source-1");
        whyTrending.add(entry);

        blockAnalysisRepository.save(new BlockAnalysis(
                block, 1, new BigDecimal("54.76"), new BigDecimal("0.70"),
                null, whyTrending, JsonNodeFactory.instance.arrayNode(),
                Instant.parse("2026-09-12T13:15:06Z")));

        mockMvc.perform(get("/api/blocks/{blockId}", block.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overall.status").value("PENDING"))
                .andExpect(jsonPath("$.data.customerEvidence").doesNotExist());
    }

    @Test
    @Transactional
    @DisplayName("기존 5축 평가는 신규 고객 근거 축으로 전환되지 않는다")
    void doesNotMapLegacyAxesToCustomerEvidence() throws Exception {
        Block block = saveBlock("5축이 있는 블록");
        BlockAnalysis analysis = blockAnalysisRepository.save(new BlockAnalysis(
                block, 1, new BigDecimal("54.76"), new BigDecimal("0.70"),
                null, JsonNodeFactory.instance.arrayNode(), JsonNodeFactory.instance.arrayNode(),
                Instant.parse("2026-09-12T13:15:06Z")));
        for (AxisType axis : AxisType.values()) {
            blockAxisAssessmentRepository.save(new BlockAxisAssessment(
                    analysis, axis, null, AssessmentStatus.UNASSESSED, null));
        }

        mockMvc.perform(get("/api/blocks/{blockId}", block.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overall.status").value("PENDING"))
                .andExpect(jsonPath("$.data.customerEvidence").doesNotExist());
    }

    @Test
    @Transactional
    @DisplayName("최신 READY 상세 스냅샷의 단일 카드 응답은 0점·원문 URL·순서 있는 자식을 보존한다")
    void returnsLatestReadyDetailSnapshot() throws Exception {
        Block block = saveBlock("상세 스냅샷 블록");
        long older = insertSnapshot(block.getId(), 1, "READY", null, "12.34", "10.00", "10.00", "10.00", "10.00", "10.00");
        long latest = insertSnapshot(block.getId(), 2, "READY", null, "72.34", "0.00", "75.00", "70.00", "71.50", "71.50");
        insertAxis(latest, 2, "재구매", "68.00", "반복 구매 신호", "POSITIVE");
        insertAxis(latest, 1, "불편", "0.00", "실제 측정된 0", "NEUTRAL");
        jdbcTemplate.update("""
                insert into block_customer_evidence (snapshot_id, display_order, title, evidence_date, summary, url)
                values (?, 1, '근거 제목', date '2026-09-01', '원문 요약', 'https://example.com/evidence')
                """, latest);
        jdbcTemplate.update("""
                insert into block_market_series (snapshot_id, series_year, value, unit, display_order)
                values (?, 2025, 123.45, 'USD_MILLION', 1)
                """, latest);

        mockMvc.perform(get("/api/blocks/{blockId}", block.getId()).header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(block.getId()))
                .andExpect(jsonPath("$.data.name").value("상세 스냅샷 블록"))
                .andExpect(jsonPath("$.data.businessType").value("LIVING_SOLUTION"))
                .andExpect(jsonPath("$.data.overall.score").value(72.34))
                .andExpect(jsonPath("$.data.overall.status").value("READY"))
                .andExpect(jsonPath("$.data.customerEvidence.score").value(0.0))
                .andExpect(jsonPath("$.data.customerEvidence.axes[0].name").value("불편"))
                .andExpect(jsonPath("$.data.customerEvidence.axes[0].score").value(0.0))
                .andExpect(jsonPath("$.data.customerEvidence.evidence[0].url").value("https://example.com/evidence"))
                .andExpect(jsonPath("$.data.market.series[0].value").value(123.45))
                .andExpect(jsonPath("$.data.lgOpportunity.relatedProducts[0]").value("제품 A"));

        Assertions.assertThat(older).isPositive();
    }

    @Test
    @Transactional
    @DisplayName("PARTIAL과 NOT_COMPARABLE은 null 점수와 비교 불가 사유를 그대로 반환한다")
    void returnsPartialAndNotComparableWithoutCoercingNulls() throws Exception {
        Block partial = saveBlock("부분 상세");
        insertSnapshot(partial.getId(), 1, "PARTIAL", null, null, "55.00", null, null, null, null);
        Block notComparable = saveBlock("비교 불가 상세");
        insertSnapshot(notComparable.getId(), 1, "NOT_COMPARABLE", "경쟁군이 불완전함", null, "55.00", "60.00", null, null, null);

        mockMvc.perform(get("/api/blocks/{blockId}", partial.getId()).header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overall.status").value("PARTIAL"))
                .andExpect(jsonPath("$.data.overall.score").doesNotExist())
                .andExpect(jsonPath("$.data.market.score").doesNotExist());
        mockMvc.perform(get("/api/blocks/{blockId}", notComparable.getId()).header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overall.status").value("NOT_COMPARABLE"))
                .andExpect(jsonPath("$.data.overall.score").doesNotExist())
                .andExpect(jsonPath("$.data.lgOpportunity.score").doesNotExist())
                .andExpect(jsonPath("$.data.market.historicalCagr").doesNotExist())
                .andExpect(jsonPath("$.data.market.historicalCagrNote").value("비교 가능한 과거 데이터 없음"));
    }

    private String bearer() {
        return bearer(userId());
    }

    private String bearer(Long userId) {
        return "Bearer " + jwtProvider.createAccessToken(userId);
    }

    private Long userId() {
        return userId;
    }

    private Block saveBlock(String title) {
        return blockRepository.save(new Block(
                title,
                "조회 테스트 fixture",
                BusinessDivision.LIVING_SOLUTION,
                RelationType.INNOVATION,
                JsonNodeFactory.instance.arrayNode().add("키워드")));
    }

    private void saveAnalysis(Block block, int version, BigDecimal overallScore, BigDecimal coverage) {
        blockAnalysisRepository.save(new BlockAnalysis(
                block,
                version,
                overallScore,
                coverage,
                null,
                JsonNodeFactory.instance.arrayNode(),
                JsonNodeFactory.instance.arrayNode(),
                Instant.parse("2026-09-12T13:15:06Z")));
    }

    private long insertSnapshot(Long blockId, int version, String status, String statusReason, String overallScore,
                                String customerEvidenceScore, String marketScore, String fitScore,
                                String competitionGapScore, String lgOpportunityScore) {
        return jdbcTemplate.queryForObject("""
                insert into block_detail_snapshot (
                    block_id, version, formula_version, dataset_version, status, status_reason, overall_score,
                    overall_summary, customer_evidence_score, market_score, fit_score, competition_gap_score,
                    lg_opportunity_score, technology_fit_score, customer_channel_fit_score, portfolio_fit_score,
                    market_name, market_scope, current_size_year, current_size_value, current_size_unit,
                    historical_cagr_note, channels, related_products, related_technologies, internal_checks,
                    analyzed_at, created_at, updated_at
                ) values (?, ?, 'detail-v1', 'seed-v1', ?, ?, cast(? as numeric), '종합 판단',
                    cast(? as numeric), cast(? as numeric), cast(? as numeric), cast(? as numeric), cast(? as numeric),
                    80, 70, 65, '시장명', '시장 범위', 2025, 123.45, 'USD_MILLION',
                    '비교 가능한 과거 데이터 없음', cast('["온라인"]' as jsonb), cast('["제품 A"]' as jsonb),
                    cast('["기술 A"]' as jsonb), cast('{"competitorComparison":"checked"}' as jsonb),
                    now(), now(), now()) returning id
                """, Long.class, blockId, version, status, statusReason, overallScore, customerEvidenceScore,
                marketScore, fitScore, competitionGapScore, lgOpportunityScore);
    }

    private void insertAxis(long snapshotId, int displayOrder, String name, String score, String reason, String tone) {
        jdbcTemplate.update("""
                insert into block_customer_evidence_axis (snapshot_id, display_order, name, score, reason, tone)
                values (?, ?, ?, cast(? as numeric), ?, ?)
                """, snapshotId, displayOrder, name, score, reason, tone);
    }
}
