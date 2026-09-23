package com.palgam.api.block;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.palgam.TestcontainersConfiguration;
import com.palgam.domain.collection.Block;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.common.BusinessDivision;
import com.palgam.domain.user.User;
import com.palgam.domain.user.UserRepository;
import com.palgam.domain.user.RecentBlockView;
import com.palgam.domain.user.RecentBlockViewRepository;
import com.palgam.global.security.JwtProvider;
import java.math.BigDecimal;
import java.sql.Timestamp;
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
    private UserRepository userRepository;

    @Autowired
    private RecentBlockViewRepository recentBlockViewRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private JwtProvider jwtProvider;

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
    @DisplayName("keyword로 검색하면 title에 그 문자열을 포함한 블록만 반환한다")
    void filtersByKeywordInTitle() throws Exception {
        Block matching = saveBlock("로봇청소기 신제품");
        saveBlock("전자동 커피머신");

        mockMvc.perform(get("/api/blocks")
                        .param("keyword", "로봇청소기")
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[*].id")
                        .value(org.hamcrest.Matchers.hasItem(matching.getId().intValue())))
                .andExpect(jsonPath("$.data.items[*].title")
                        .value(org.hamcrest.Matchers.everyItem(
                                org.hamcrest.Matchers.containsString("로봇청소기"))));
    }

    @Test
    @Transactional
    @DisplayName("목록 항목은 사업부를 반환하고 relationType을 노출하지 않는다")
    void listItemsExposeBusinessDivisionAndNotRelationType() throws Exception {
        Block block = saveBlock("사업부 계약 블록");

        mockMvc.perform(get("/api/blocks")
                        .param("keyword", "사업부 계약")
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].businessDivision".formatted(block.getId()))
                        .value(org.hamcrest.Matchers.hasItem("LIVING_SOLUTION")))
                .andExpect(jsonPath("$.data.items[*].relationType")
                        .value(org.hamcrest.Matchers.empty()));
    }

    @Test
    @Transactional
    @DisplayName("keyword는 대소문자를 구분하지 않는다")
    void keywordSearchIsCaseInsensitive() throws Exception {
        Block block = saveBlock("Roborock Saros Z70");

        mockMvc.perform(get("/api/blocks")
                        .param("keyword", "roborock")
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[*].id")
                        .value(org.hamcrest.Matchers.hasItem(block.getId().intValue())));
    }

    @Test
    @Transactional
    @DisplayName("keyword가 빈 문자열이면 전체 목록을 반환한다")
    void blankKeywordReturnsFullList() throws Exception {
        saveBlock("빈 키워드 테스트 블록");

        mockMvc.perform(get("/api/blocks")
                        .param("keyword", "")
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount")
                        .value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));
    }

    @Test
    @Transactional
    @DisplayName("상세 스냅샷이 없는 블록은 scoreStatus가 PENDING이고 점수가 null이다")
    void returnsPendingWhenSnapshotMissing() throws Exception {
        Block block = saveBlock("상세 적재 전 블록");

        mockMvc.perform(get("/api/blocks").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].scoreStatus".formatted(block.getId()))
                        .value("PENDING"))
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].overallScore".formatted(block.getId()))
                        .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.nullValue())));
    }

    @Test
    @Transactional
    @DisplayName("PARTIAL 상세에 점수가 없으면 PENDING으로 반환한다")
    void returnsPendingWhenLatestSnapshotIsPartial() throws Exception {
        Block block = saveBlock("부분 상세 블록");
        insertUnscoredSnapshot(block, 1, "PARTIAL", "상세 평가 진행 중");

        mockMvc.perform(get("/api/blocks").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].scoreStatus".formatted(block.getId()))
                        .value("PENDING"))
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].overallScore".formatted(block.getId()))
                        .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.nullValue())))
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].coverage".formatted(block.getId()))
                        .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.nullValue())));
    }

    @Test
    @Transactional
    @DisplayName("PARTIAL 상세에 점수가 있으면 PARTIAL 상태와 해당 overallScore를 반환한다")
    void returnsPartialScoreWhenPresent() throws Exception {
        Block block = saveBlock("부분 점수 있는 블록");
        insertPartialSnapshotWithScore(block, 1, "42.00", "2026-09-18T00:00:00Z");

        mockMvc.perform(get("/api/blocks").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].scoreStatus".formatted(block.getId()))
                        .value("PARTIAL"))
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].overallScore".formatted(block.getId()))
                        .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.comparesEqualTo(42.0))))
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].coverage".formatted(block.getId()))
                        .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.nullValue())));
    }

    @Test
    @Transactional
    @DisplayName("READY overallScore가 0.00이면 SCORED와 coverage 1.00으로 반환한다")
    void treatsZeroScoreAsMeasuredValue() throws Exception {
        Block block = saveBlock("제조사 주장만 확인된 블록");
        insertReadySnapshot(block, 1, "0.00", "2026-09-18T00:00:00Z");

        mockMvc.perform(get("/api/blocks").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].scoreStatus".formatted(block.getId()))
                        .value("SCORED"))
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].overallScore".formatted(block.getId()))
                        .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.comparesEqualTo(0.0))))
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].coverage".formatted(block.getId()))
                        .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.comparesEqualTo(1.0))));
    }

    @Test
    @Transactional
    @DisplayName("NOT_COMPARABLE 상세는 목록 점수와 coverage를 null로 반환한다")
    void returnsPendingWhenLatestSnapshotIsNotComparable() throws Exception {
        Block block = saveBlock("비교 불가 상세 블록");
        insertUnscoredSnapshot(block, 1, "NOT_COMPARABLE", "경쟁 비교 근거 부족");

        mockMvc.perform(get("/api/blocks").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].scoreStatus".formatted(block.getId()))
                        .value("PENDING"))
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].overallScore".formatted(block.getId()))
                        .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.nullValue())))
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].coverage".formatted(block.getId()))
                        .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.nullValue())));
    }

    @Test
    @Transactional
    @DisplayName("목록과 상세는 해당 블록의 최신 상세 version 점수를 함께 사용한다")
    void usesLatestSnapshotVersionForListAndDetail() throws Exception {
        Block block = saveBlock("여러 상세 버전이 있는 블록");
        insertReadySnapshot(block, 1, "10.00", "2026-09-17T00:00:00Z");
        insertReadySnapshot(block, 4, "88.00", "2026-09-18T00:00:00Z");

        mockMvc.perform(get("/api/blocks").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].overallScore".formatted(block.getId()))
                        .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.comparesEqualTo(88.0))))
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].analyzedAt".formatted(block.getId()))
                        .value(org.hamcrest.Matchers.hasItem("2026-09-18T00:00:00Z")));
        mockMvc.perform(get("/api/blocks/{blockId}", block.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overall.score").value(88.0));
    }

    @Test
    @Transactional
    @DisplayName("목록과 상세는 legacy 분석이 아니라 최신 상세 스냅샷 Overall을 반환한다")
    void listAndDetailUseSnapshotInsteadOfLegacyAnalysis() throws Exception {
        Block roborock = saveBlock("Roborock Saros Z70");
        insertReadySnapshot(roborock, 1, "37.78", "2026-09-18T00:00:00Z");
        Block philips = saveBlock("Philips Hue");
        insertReadySnapshot(philips, 1, "83.89", "2026-09-18T00:00:00Z");
        Block dyson = saveBlock("Dyson 360 Vis Nav");
        insertReadySnapshot(dyson, 1, "49.58", "2026-09-18T00:00:00Z");

        mockMvc.perform(get("/api/blocks").param("size", "100")
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].overallScore".formatted(roborock.getId()))
                        .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.comparesEqualTo(37.78))))
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].overallScore".formatted(philips.getId()))
                        .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.comparesEqualTo(83.89))))
                .andExpect(jsonPath("$.data.items[?(@.id == %d)].overallScore".formatted(dyson.getId()))
                        .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.comparesEqualTo(49.58))))
                .andExpect(jsonPath("$.data.assessmentNotice").value(org.hamcrest.Matchers.nullValue()));

        assertDetailScore(roborock, 37.78);
        assertDetailScore(philips, 83.89);
        assertDetailScore(dyson, 49.58);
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
        insertReadySnapshot(highScore, 1, "88.00", "2026-09-18T00:00:00Z");
        Block equalHighScore = saveBlock("동점 높은 점수 블록");
        insertReadySnapshot(equalHighScore, 1, "88.00", "2026-09-18T00:00:00Z");
        Block lowScore = saveBlock("낮은 점수 블록");
        insertReadySnapshot(lowScore, 1, "12.00", "2026-09-18T00:00:00Z");
        Block pending = saveBlock("분석 대기 블록");

        mockMvc.perform(get("/api/blocks")
                        .param("size", "4")
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].id").value(equalHighScore.getId()))
                .andExpect(jsonPath("$.data.items[1].id").value(highScore.getId()))
                .andExpect(jsonPath("$.data.items[2].id").value(lowScore.getId()))
                .andExpect(jsonPath("$.data.items[3].id").value(pending.getId()));
    }

    @Test
    @Transactional
    @DisplayName("개수 조회는 0건 사업부도 생략하지 않고 4개 사업부를 모두 반환한다")
    void returnsEveryBusinessDivisionIncludingZero() throws Exception {
        mockMvc.perform(get("/api/blocks/counts").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.counts.length()").value(4))
                .andExpect(jsonPath("$.data.counts[*].businessDivision")
                        .value(org.hamcrest.Matchers.containsInAnyOrder(
                                "LIVING_SOLUTION", "KITCHEN_SOLUTION", "BUILTIN_COOKING", "COMPONENT_SOLUTION")))
                .andExpect(jsonPath("$.data.counts[*].relationType")
                        .value(org.hamcrest.Matchers.empty()));
    }

    @Test
    @Transactional
    @DisplayName("사업부별로 집계되고 counts 합은 totalCount와 같다")
    void countsByBusinessDivisionAndSumsToTotal() throws Exception {
        blockRepository.save(new Block(
                "키친 블록",
                "조회 테스트 fixture",
                BusinessDivision.KITCHEN_SOLUTION,
                JsonNodeFactory.instance.arrayNode()));
        saveBlock("리빙 블록");

        String body = mockMvc.perform(get("/api/blocks/counts")
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.counts[?(@.businessDivision == 'KITCHEN_SOLUTION')].count")
                        .value(org.hamcrest.Matchers.hasItem(
                                org.hamcrest.Matchers.greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.data.counts[?(@.businessDivision == 'LIVING_SOLUTION')].count")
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
                JsonNodeFactory.instance.arrayNode().add("키워드")));
    }

    private void insertReadySnapshot(Block block, int version, String overallScore, String analyzedAt) {
        Timestamp timestamp = Timestamp.from(Instant.parse(analyzedAt));
        jdbcTemplate.update(
                """
                insert into block_detail_snapshot (
                    block_id, version, formula_version, dataset_version, status,
                    overall_score, overall_summary, customer_evidence_score, market_score,
                    market_size_relative_score, recent_growth_relative_score,
                    forecast_growth_relative_score, lg_opportunity_score, gap_status, historical_cagr_note,
                    channels, related_products, related_technologies, internal_checks,
                    analyzed_at, created_at, updated_at
                ) values (
                    ?, ?, 'absolute-v2', 'block-list-test', 'READY', cast(? as numeric),
                    '종합 판단', 70.00, 70.00, 70.00, 70.00, 70.00, 70.00, 'CONFIRMED',
                    '비교 가능한 과거 데이터 없음', '[]'::jsonb, '[]'::jsonb, '[]'::jsonb,
                    '{}'::jsonb, ?, ?, ?
                )
                """,
                block.getId(), version, overallScore, timestamp, timestamp, timestamp);
    }

    private void insertUnscoredSnapshot(Block block, int version, String status, String reason) {
        Timestamp timestamp = Timestamp.from(Instant.parse("2026-09-18T00:00:00Z"));
        jdbcTemplate.update(
                """
                insert into block_detail_snapshot (
                    block_id, version, formula_version, dataset_version, status, status_reason,
                    historical_cagr_note, channels, related_products, related_technologies,
                    internal_checks, analyzed_at, created_at, updated_at
                ) values (
                    ?, ?, 'absolute-v2', 'block-list-test', ?, ?,
                    '비교 가능한 과거 데이터 없음', '[]'::jsonb, '[]'::jsonb, '[]'::jsonb,
                    case when ? = 'NOT_COMPARABLE'
                         then '{"competitorComparison":"INCOMPLETE"}'::jsonb
                         else '{}'::jsonb end,
                    ?, ?, ?
                )
                """,
                block.getId(), version, status, reason, status, timestamp, timestamp, timestamp);
    }

    private void insertPartialSnapshotWithScore(Block block, int version, String overallScore, String analyzedAt) {
        Timestamp timestamp = Timestamp.from(Instant.parse(analyzedAt));
        jdbcTemplate.update(
                """
                insert into block_detail_snapshot (
                    block_id, version, formula_version, dataset_version, status,
                    overall_score, overall_summary, customer_evidence_score,
                    historical_cagr_note, channels, related_products, related_technologies,
                    internal_checks, analyzed_at, created_at, updated_at
                ) values (
                    ?, ?, 'absolute-v2', 'block-list-test', 'PARTIAL', cast(? as numeric),
                    '잠정 판단', 42.00,
                    '비교 가능한 과거 데이터 없음', '[]'::jsonb, '[]'::jsonb, '[]'::jsonb,
                    '{}'::jsonb, ?, ?, ?
                )
                """,
                block.getId(), version, overallScore, timestamp, timestamp, timestamp);
    }

    private void assertDetailScore(Block block, double score) throws Exception {
        mockMvc.perform(get("/api/blocks/{blockId}", block.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overall.score").value(score));
    }
}
