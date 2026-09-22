package com.palgam.api.block;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.palgam.TestcontainersConfiguration;
import com.palgam.domain.collection.Block;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.common.BusinessDivision;
import com.palgam.domain.user.Bookmark;
import com.palgam.domain.user.BookmarkRepository;
import com.palgam.domain.user.RecentBlockViewRepository;
import com.palgam.domain.user.User;
import com.palgam.domain.user.UserRepository;
import com.palgam.global.security.JwtProvider;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class BlockDetailContractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private BlockRepository blockRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RecentBlockViewRepository recentBlockViewRepository;

    @Autowired
    private BookmarkRepository bookmarkRepository;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String accessToken;
    private Long userId;

    @BeforeEach
    void seedUser() {
        User user = userRepository.save(new User(
                "block-detail-test-" + System.nanoTime(),
                "블록 상세 테스트",
                null,
                BusinessDivision.LIVING_SOLUTION,
                "hash"));
        userId = user.getId();
        accessToken = jwtProvider.createAccessToken(userId);
    }

    @Test
    @Transactional
    @DisplayName("신규 상세가 없으면 PENDING과 null 섹션을 반환하고 최근 본 기록을 남긴다")
    void returnsPendingWithoutSnapshot() throws Exception {
        Block block = saveBlock("상세 적재 전 블록");

        mockMvc.perform(get("/api/blocks/{blockId}", block.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(block.getId()))
                .andExpect(jsonPath("$.data.name").value("상세 적재 전 블록"))
                .andExpect(jsonPath("$.data.businessType").value("LIVING_SOLUTION"))
                .andExpect(jsonPath("$.data.overall.status").value("PENDING"))
                .andExpect(jsonPath("$.data.bookmarked").value(false))
                .andExpect(jsonPath("$.data.overall.score").value(nullValue()))
                .andExpect(jsonPath("$.data.customerEvidence").value(nullValue()))
                .andExpect(jsonPath("$.data.market").value(nullValue()))
                .andExpect(jsonPath("$.data.lgOpportunity").value(nullValue()));

        assertThat(recentBlockViewRepository.countByUserIdAndBlockId(userId, block.getId())).isOne();
    }

    @Test
    @Transactional
    @DisplayName("최신 READY 상세를 한 응답으로 조립하고 출처와 시계열 순서를 보존한다")
    void returnsLatestReadySnapshot() throws Exception {
        Block block = saveBlock("로봇 신발 관리기");
        long oldSnapshotId = insertSnapshot(block.getId(), 1, "READY", "12.00", null);
        insertAxes(oldSnapshotId);
        long latestSnapshotId = insertSnapshot(block.getId(), 2, "READY", "70.67", null);
        insertAxes(latestSnapshotId);
        insertEvidence(latestSnapshotId);
        insertSeries(latestSnapshotId);
        jdbcTemplate.update(
                "update block_detail_snapshot set gap_status = 'CONFIRMED', competition_gap_score = 0, lg_opportunity_score = 0 where id = ?",
                latestSnapshotId);
        insertV11Observation(latestSnapshotId, "lg-product-1", "LG", null, "PRODUCT", "스타일러");
        jdbcTemplate.update(
                """
                insert into block_lg_opportunity_internal_check (snapshot_id, check_type, check_status, note)
                values (?, 'competitorComparison', 'COMPLETE', 'LG 및 경쟁사 근거를 확인했다')
                """, latestSnapshotId);

        mockMvc.perform(get("/api/blocks/{blockId}", block.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.businessType").value("LIVING_SOLUTION"))
                .andExpect(jsonPath("$.data.overall.score").value(70.67))
                .andExpect(jsonPath("$.data.overall.status").value("READY"))
                .andExpect(jsonPath("$.data.customerEvidence.score").value(70.0))
                .andExpect(jsonPath("$.data.customerEvidence.axes.length()").value(5))
                .andExpect(jsonPath("$.data.customerEvidence.axes[0].name").value("PAIN"))
                .andExpect(jsonPath("$.data.customerEvidence.channels[0]").value("naver_blog"))
                .andExpect(jsonPath("$.data.customerEvidence.evidence[0].date").value("2026-09-01"))
                .andExpect(jsonPath("$.data.customerEvidence.evidence[0].url")
                        .value("https://example.com/evidence"))
                .andExpect(jsonPath("$.data.customerEvidence.evidence[0].sourceType").doesNotExist())
                .andExpect(jsonPath("$.data.customerEvidence.sourceCounts.length()").value(5))
                .andExpect(jsonPath("$.data.customerEvidence.sourceCounts[0].displayGroup").value("COMMUNITY"))
                .andExpect(jsonPath("$.data.customerEvidence.sourceCounts[0].count").value(0))
                .andExpect(jsonPath("$.data.customerEvidence.totalEvidenceCount").value(0))
                .andExpect(jsonPath("$.data.market.historicalCagr").doesNotExist())
                .andExpect(jsonPath("$.data.market.historicalCagrNote")
                        .value("비교 가능한 과거 데이터 없음"))
                .andExpect(jsonPath("$.data.market.series[0].year").value(2024))
                .andExpect(jsonPath("$.data.market.series[1].year").value(2025))
                .andExpect(jsonPath("$.data.market.source.url").value("https://example.com/market"))
                .andExpect(jsonPath("$.data.lgOpportunity.score").value(0))
                .andExpect(jsonPath("$.data.lgOpportunity.gapStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.data.lgOpportunity.relatedProducts[0].name").value("스타일러"))
                .andExpect(jsonPath("$.data.lgOpportunity.relatedProducts[0].status").value("CONFIRMED"))
                .andExpect(jsonPath("$.data.lgOpportunity.relatedTechnologies.length()").value(0))
                .andExpect(jsonPath("$.data.lgOpportunity.internalChecks[0].type").value("competitorComparison"));
    }

    @Test
    @Transactional
    @DisplayName("시장 범위와 성장 변화는 AI 원시값을 보존하고 BE가 표시 계약으로 계산한다")
    void returnsExplicitMarketabilityContract() throws Exception {
        Block block = saveBlock("인접 시장 조사 블록");
        long snapshotId = insertSnapshot(block.getId(), 1, "READY", "70.67", null);
        insertAxes(snapshotId);
        applyMarketResearchContract(snapshotId, "ADJACENT", "PARTIAL");
        jdbcTemplate.update(
                """
                insert into block_market_citation
                    (snapshot_id, display_order, cited_for, source_name, source_url, citation, captured_at)
                values
                    (?, 1, 'SCOPE_MAPPING', '시장 보고서', 'https://example.com/scope',
                        '시드 제품은 상위 시장의 인접 제품군으로 분류된다.', TIMESTAMPTZ '2026-09-20 00:00:00+00'),
                    (?, 2, 'PREVIOUS_SIZE', '시장 보고서', 'https://example.com/previous',
                        '2022년 시장 규모 관측값', TIMESTAMPTZ '2026-09-20 00:00:00+00'),
                    (?, 3, 'CURRENT_SIZE', '시장 보고서', 'https://example.com/current',
                        '2025년 시장 규모 관측값', TIMESTAMPTZ '2026-09-20 00:00:00+00'),
                    (?, 4, 'RECENT_GROWTH', '시장 보고서', 'https://example.com/recent',
                        '최근 성장률 관측값', TIMESTAMPTZ '2026-09-20 00:00:00+00'),
                    (?, 5, 'FORECAST_CAGR', '시장 보고서', 'https://example.com/forecast',
                        '전망 CAGR 관측값', TIMESTAMPTZ '2026-09-20 00:00:00+00')
                """,
                snapshotId, snapshotId, snapshotId, snapshotId, snapshotId);
        jdbcTemplate.queryForObject("select assert_block_market_research_complete()", Object.class);

        mockMvc.perform(get("/api/blocks/{blockId}", block.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.market.scopeType").value("adjacent"))
                .andExpect(jsonPath("$.data.market.scopeLabel").value("인접 시장 참고"))
                .andExpect(jsonPath("$.data.market.researchStatus").value("partial"))
                .andExpect(jsonPath("$.data.market.taxonomy").value("가정용 서비스 로봇 > 로봇청소기"))
                .andExpect(jsonPath("$.data.market.previousSize.year").value(2022))
                .andExpect(jsonPath("$.data.market.growthRateChangePp").value(1.8))
                .andExpect(jsonPath("$.data.market.growthTrend").value("ACCELERATING"))
                .andExpect(jsonPath("$.data.market.growthTrendLabel").value("가속"))
                .andExpect(jsonPath("$.data.market.growthRateChangeUnavailableReason").doesNotExist())
                .andExpect(jsonPath("$.data.market.citations[0].citedFor").value("SCOPE_MAPPING"))
                .andExpect(jsonPath("$.data.market.citations[0].citation")
                        .value("시드 제품은 상위 시장의 인접 제품군으로 분류된다."))
                .andExpect(jsonPath("$.data.market.citations[0].capturedAt")
                        .value("2026-09-20T00:00:00Z"));
    }

    @Test
    @Transactional
    @DisplayName("성장 원시값이 없으면 변화율을 대치하지 않고 계산 불가 사유를 반환한다")
    void preservesMissingGrowthWithoutSubstitution() throws Exception {
        Block block = saveBlock("시장 조사 실패 블록");
        long snapshotId = jdbcTemplate.queryForObject(
                """
                insert into block_detail_snapshot (
                    block_id, version, formula_version, dataset_version, status, status_reason,
                    historical_cagr_note, channels, related_products, related_technologies,
                    internal_checks, analyzed_at, created_at, updated_at
                ) values (
                    ?, 1, 'detail-v2', 'market-failed-fixture-v1', 'PARTIAL', '시장 조사 실패',
                    '동일 범위 3년 실적을 확보하지 못함', '[]'::jsonb, '[]'::jsonb, '[]'::jsonb,
                    '{}'::jsonb, ?, ?, ?
                ) returning id
                """,
                Long.class,
                block.getId(),
                Timestamp.from(Instant.parse("2026-09-18T00:00:00Z")),
                Timestamp.from(Instant.parse("2026-09-18T00:00:00Z")),
                Timestamp.from(Instant.parse("2026-09-18T00:00:00Z")));
        jdbcTemplate.update(
                """
                update block_detail_snapshot set
                    market_taxonomy = null,
                    market_mapping_level = null,
                    market_mapping_rationale = null,
                    market_scope_type = 'UNRESOLVED',
                    market_research_status = 'FAILED',
                    market_research_status_reason = '허용된 출처에서 시장 규모와 성장률을 확인하지 못함',
                    market_context_missing_reason = '조사 실패',
                    previous_size_missing_reason = '조사 실패',
                    current_size_missing_reason = '조사 실패',
                    recent_growth_missing_reason = '조사 실패',
                    forecast_cagr_missing_reason = '조사 실패'
                where id = ?
                """,
                snapshotId);

        mockMvc.perform(get("/api/blocks/{blockId}", block.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.market.scopeType").value("unresolved"))
                .andExpect(jsonPath("$.data.market.scopeLabel").value("시장 범위 확인 중"))
                .andExpect(jsonPath("$.data.market.researchStatus").value("failed"))
                .andExpect(jsonPath("$.data.market.taxonomy").doesNotExist())
                .andExpect(jsonPath("$.data.market.recentGrowth").doesNotExist())
                .andExpect(jsonPath("$.data.market.forecastCagr").doesNotExist())
                .andExpect(jsonPath("$.data.market.growthRateChangePp").doesNotExist())
                .andExpect(jsonPath("$.data.market.growthTrend").doesNotExist())
                .andExpect(jsonPath("$.data.market.growthRateChangeUnavailableReason")
                        .value("RECENT_AND_FORECAST_GROWTH_MISSING"));
    }

    @Test
    @Transactional
    @DisplayName("실적 기간이 3년 미만인 historical CAGR은 DB가 거부한다")
    void rejectsHistoricalCagrWithoutThreeYearPeriod() {
        Block block = saveBlock("과거 CAGR 기간 검증 블록");
        long snapshotId = insertSnapshot(block.getId(), 1, "READY", "70.67", null);
        applyMarketResearchContract(snapshotId, "DIRECT", "COMPLETE");

        assertThatThrownBy(() -> jdbcTemplate.update(
                """
                update block_detail_snapshot
                set historical_cagr = 7.25, historical_cagr_note = null, historical_cagr_period_years = 2
                where id = ?
                """,
                snapshotId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @Transactional
    @DisplayName("NOT_COMPARABLE은 실제 0점과 구분해 기회도와 Overall을 null로 보존한다")
    void preservesNotComparableNulls() throws Exception {
        Block block = saveBlock("비교 불가 블록");
        long snapshotId = insertSnapshot(block.getId(), 1, "NOT_COMPARABLE", null, "경쟁 비교 근거 부족");
        insertAxes(snapshotId);

        mockMvc.perform(get("/api/blocks/{blockId}", block.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overall.status").value("NOT_COMPARABLE"))
                .andExpect(jsonPath("$.data.overall.score").doesNotExist())
                .andExpect(jsonPath("$.data.overall.summary").value("경쟁 비교 근거 부족"))
                .andExpect(jsonPath("$.data.customerEvidence.score").value(70.0))
                .andExpect(jsonPath("$.data.market.score").value(77.5))
                .andExpect(jsonPath("$.data.lgOpportunity.score").doesNotExist())
                .andExpect(jsonPath("$.data.lgOpportunity.internalChecks.length()").value(0));
    }

    @Test
    @Transactional
    @DisplayName("실제 0점은 결측이 아니라 PARTIAL의 측정값으로 반환한다")
    void preservesMeasuredZero() throws Exception {
        Block block = saveBlock("0점이 측정된 블록");
        long snapshotId = jdbcTemplate.queryForObject(
                """
                insert into block_detail_snapshot (
                    block_id, version, formula_version, dataset_version, status, status_reason,
                    customer_evidence_score, historical_cagr_note,
                    channels, related_products, related_technologies,
                    internal_checks, analyzed_at, created_at, updated_at
                ) values (
                    ?, 1, 'detail-v1', 'zero-fixture-v1', 'PARTIAL', '시장·경쟁 비교 미완료',
                    0.00, '시장 데이터 미적재',
                    '[]'::jsonb, '[]'::jsonb, '[]'::jsonb, '{}'::jsonb, ?, ?, ?
                ) returning id
                """,
                Long.class,
                block.getId(),
                Timestamp.from(Instant.parse("2026-09-18T00:00:00Z")),
                Timestamp.from(Instant.parse("2026-09-18T00:00:00Z")),
                Timestamp.from(Instant.parse("2026-09-18T00:00:00Z")));
        jdbcTemplate.update(
                """
                insert into block_customer_evidence_axis
                    (snapshot_id, display_order, name, score, reason, tone)
                values (?, 1, 'PAIN', 0.00, '측정 결과 없음', 'NEUTRAL')
                """,
                snapshotId);

        mockMvc.perform(get("/api/blocks/{blockId}", block.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overall.status").value("PARTIAL"))
                .andExpect(jsonPath("$.data.overall.score").doesNotExist())
                .andExpect(jsonPath("$.data.customerEvidence.score").value(0.0))
                .andExpect(jsonPath("$.data.customerEvidence.axes[0].score").value(0.0));
    }

    @Test
    @Transactional
    @DisplayName("PARTIAL 상세는 측정된 구성요소만으로 산출한 Overall을 반환한다")
    void returnsPartialOverallFromMeasuredComponents() throws Exception {
        Block block = saveBlock("일부 입력만 있는 블록");
        long snapshotId = jdbcTemplate.queryForObject(
                """
                insert into block_detail_snapshot (
                    block_id, version, formula_version, dataset_version, status, status_reason,
                    overall_score, customer_evidence_score, market_size_relative_score, historical_cagr_note,
                    channels, related_products, related_technologies, internal_checks,
                    analyzed_at, created_at, updated_at
                ) values (
                    ?, 1, 'detail-v1', 'partial-fixture-v1', 'PARTIAL', '시장 성장 입력 미완료',
                    42.00, 42.00, 55.00, '비교 가능한 과거 데이터 없음',
                    '[]'::jsonb, '[]'::jsonb, '[]'::jsonb, '{}'::jsonb,
                    ?, ?, ?
                ) returning id
                """,
                Long.class,
                block.getId(),
                Timestamp.from(Instant.parse("2026-09-18T00:00:00Z")),
                Timestamp.from(Instant.parse("2026-09-18T00:00:00Z")),
                Timestamp.from(Instant.parse("2026-09-18T00:00:00Z")));
        insertAxis(snapshotId, 1, "PAIN");

        mockMvc.perform(get("/api/blocks/{blockId}", block.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overall.status").value("PARTIAL"))
                .andExpect(jsonPath("$.data.overall.score").value(42.0))
                .andExpect(jsonPath("$.data.customerEvidence.score").value(42.0))
                .andExpect(jsonPath("$.data.market.score").doesNotExist())
                .andExpect(jsonPath("$.data.market.historicalCagr").doesNotExist())
                .andExpect(jsonPath("$.data.market.historicalCagrNote")
                        .value("비교 가능한 과거 데이터 없음"))
                .andExpect(jsonPath("$.data.lgOpportunity").doesNotExist());
    }

    @Test
    @Transactional
    @DisplayName("NOT_COMPARABLE에 Overall 숫자를 저장하면 DB가 거부한다")
    void rejectsScoreForNotComparable() {
        Block block = saveBlock("잘못된 비교 불가 스냅샷");

        assertThatThrownBy(() -> insertSnapshot(
                block.getId(), 1, "NOT_COMPARABLE", "0.00", "경쟁 비교 근거 부족"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @Transactional
    @DisplayName("READY 스냅샷의 고객 근거 축이 5개가 아니면 적재 검증 함수가 거부한다")
    void rejectsIncompleteReadyAxes() {
        Block block = saveBlock("축이 부족한 스냅샷");
        long snapshotId = insertSnapshot(block.getId(), 1, "READY", "70.67", null);
        insertAxis(snapshotId, 1, "PAIN");

        assertThatThrownBy(() -> jdbcTemplate.queryForObject(
                "select assert_block_detail_snapshot_complete()", Object.class))
                .isInstanceOf(UncategorizedSQLException.class)
                .hasMessageContaining("고객 근거 5축이 완결되지 않은 READY 상세 스냅샷");
    }

    @Test
    @Transactional
    @DisplayName("같은 Block version의 중복 스냅샷 적재를 DB가 거부한다")
    void rejectsDuplicateSnapshotIdempotencyKey() {
        Block block = saveBlock("멱등 적재 검증 블록");
        insertSnapshot(block.getId(), 1, "READY", "70.67", null);

        assertThatThrownBy(() -> insertSnapshot(block.getId(), 1, "READY", "70.67", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @Transactional
    @DisplayName("V11 UNKNOWN은 경쟁 공백과 공개 O를 null로 강제하고 UNKNOWN 관측 상태를 반환한다")
    void rejectsUnknownGapWithScores() throws Exception {
        Block block = saveBlock("V11 UNKNOWN 검증 블록");
        long snapshotId = jdbcTemplate.queryForObject(
                """
                insert into block_detail_snapshot (
                    block_id, version, formula_version, dataset_version, status, status_reason,
                    historical_cagr_note, channels, related_products, related_technologies,
                    internal_checks, analyzed_at, created_at, updated_at
                ) values (?, 1, 'detail-v11', 'unknown-fixture', 'PARTIAL', '조사 미완료',
                    '시장 데이터 미적재', '[]'::jsonb, '[]'::jsonb, '[]'::jsonb, '{}'::jsonb, ?, ?, ?)
                returning id
                """, Long.class, block.getId(), Timestamp.from(Instant.now()), Timestamp.from(Instant.now()), Timestamp.from(Instant.now()));
        jdbcTemplate.update("update block_detail_snapshot set gap_status = 'UNKNOWN' where id = ?", snapshotId);
        insertV11UnknownObservation(snapshotId, "lg-unknown", "LG", null, "PRODUCT", "확인 중 LG 제품");

        mockMvc.perform(get("/api/blocks/{blockId}", block.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lgOpportunity.gapStatus").value("UNKNOWN"))
                .andExpect(jsonPath("$.data.lgOpportunity.relatedProducts[0].status").value("UNKNOWN"));

        assertThatThrownBy(() -> jdbcTemplate.update(
                "update block_detail_snapshot set competition_gap_score = 0 where id = ?", snapshotId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @Transactional
    @DisplayName("V11 provenance assertion은 잠정 공백의 정확한 패턴과 CONFIRMED 공개 O를 검증한다")
    void validatesV11GapCoverage() {
        Block block = saveBlock("V11 관측 검증 블록");
        long snapshotId = jdbcTemplate.queryForObject(
                """
                insert into block_detail_snapshot (
                    block_id, version, formula_version, dataset_version, status, status_reason,
                    competition_gap_score, lg_opportunity_score, gap_status, historical_cagr_note, channels, related_products,
                    related_technologies, internal_checks, analyzed_at, created_at, updated_at
                ) values (?, 1, 'detail-v11', 'v11-fixture', 'PARTIAL', 'Overall 미산출',
                    100.00, 100.00, 'PROVISIONAL_GAP', '시장 데이터 미적재', '[]'::jsonb, '[]'::jsonb, '[]'::jsonb, '{}'::jsonb, ?, ?, ?)
                returning id
                """, Long.class, block.getId(), Timestamp.from(Instant.now()), Timestamp.from(Instant.now()), Timestamp.from(Instant.now()));
        insertV11Observation(snapshotId, "lg-1", "LG", null, "PRODUCT", "스타일러", false);
        for (int slot = 1; slot <= 4; slot++) {
            insertV11Observation(snapshotId, "competitor-" + slot, "COMPETITOR", slot, "PRODUCT", "경쟁 제품 " + slot, true);
        }
        jdbcTemplate.queryForObject("select assert_block_lg_opportunity_provenance_complete()", Object.class);
        jdbcTemplate.update(
                """
                update block_detail_snapshot set gap_status = 'CONFIRMED', competition_gap_score = 0, lg_opportunity_score = 100.00
                where id = ?
                """, snapshotId);
        jdbcTemplate.queryForObject("select assert_block_lg_opportunity_provenance_complete()", Object.class);
        jdbcTemplate.update("update block_detail_snapshot set lg_opportunity_score = 75 where id = ?", snapshotId);
        assertThatThrownBy(() -> jdbcTemplate.queryForObject(
                "select assert_block_lg_opportunity_provenance_complete()", Object.class))
                .isInstanceOf(UncategorizedSQLException.class);
    }

    @Test
    @Transactional
    @DisplayName("V11 READY는 E/M/O/Overall을 요구하지만 retired F 입력은 요구하지 않는다")
    void acceptsV11ReadyWithoutLegacyFit() {
        Block block = saveBlock("V11 E M O READY 블록");
        long snapshotId = jdbcTemplate.queryForObject(
                """
                insert into block_detail_snapshot (
                    block_id, version, formula_version, dataset_version, status,
                    customer_evidence_score, market_score, market_size_relative_score,
                    recent_growth_relative_score, forecast_growth_relative_score,
                    competition_gap_score, lg_opportunity_score, overall_score, gap_status,
                    historical_cagr_note, channels, related_products, related_technologies,
                    internal_checks, analyzed_at, created_at, updated_at
                ) values (?, 1, 'detail-v11', 'v11-emo', 'READY',
                    60, 75, 75, 75, 75, 0, 0, 45, 'CONFIRMED',
                    '시장 데이터 미적재', '[]'::jsonb, '[]'::jsonb, '[]'::jsonb, '{}'::jsonb, ?, ?, ?)
                returning id
                """, Long.class, block.getId(), Timestamp.from(Instant.now()), Timestamp.from(Instant.now()), Timestamp.from(Instant.now()));
        assertThat(jdbcTemplate.queryForObject(
                "select fit_score is null and technology_fit_score is null and customer_channel_fit_score is null and portfolio_fit_score is null from block_detail_snapshot where id = ?",
                Boolean.class, snapshotId)).isTrue();
    }

    @Test
    @Transactional
    @DisplayName("CONFIRMED는 LG 불일치와 부분 경쟁사 coverage의 공개 O를 그대로 허용한다")
    void acceptsConfirmedPartialCompetitorCoverage() {
        Block block = saveBlock("V11 부분 경쟁사 coverage 블록");
        long snapshotId = jdbcTemplate.queryForObject(
                """
                insert into block_detail_snapshot (
                    block_id, version, formula_version, dataset_version, status, status_reason,
                    competition_gap_score, lg_opportunity_score, gap_status, historical_cagr_note,
                    channels, related_products, related_technologies, internal_checks, analyzed_at, created_at, updated_at
                ) values (?, 1, 'detail-v11', 'v11-partial-coverage', 'PARTIAL', 'Overall 미산출',
                    0, 50, 'CONFIRMED', '시장 데이터 미적재',
                    '[]'::jsonb, '[]'::jsonb, '[]'::jsonb, '{}'::jsonb, ?, ?, ?) returning id
                """, Long.class, block.getId(), Timestamp.from(Instant.now()), Timestamp.from(Instant.now()), Timestamp.from(Instant.now()));
        insertV11Observation(snapshotId, "lg", "LG", null, "PRODUCT", "LG 제품", false);
        insertV11Observation(snapshotId, "c1", "COMPETITOR", 1, "PRODUCT", "경쟁사 1", true);
        insertV11Observation(snapshotId, "c2", "COMPETITOR", 2, "PRODUCT", "경쟁사 2", true);
        insertV11Observation(snapshotId, "c3", "COMPETITOR", 3, "PRODUCT", "경쟁사 3", false);
        insertV11Observation(snapshotId, "c4", "COMPETITOR", 4, "PRODUCT", "경쟁사 4", false);

        jdbcTemplate.queryForObject("select assert_block_lg_opportunity_provenance_complete()", Object.class);
    }

    @Test
    @Transactional
    @DisplayName("V11 입력 번들은 exact replay를 식별하고 충돌은 행 변경 전에 거부한다")
    void verifiesImmutableV11InputBundle() {
        Block block = saveBlock("V11 번들 검증 블록");
        String bundle = "a".repeat(64);
        String content = "b".repeat(64);
        long snapshotId = jdbcTemplate.queryForObject(
                """
                insert into block_detail_snapshot (
                    block_id, version, formula_version, dataset_version, status, status_reason,
                    historical_cagr_note, input_bundle_sha256, canonical_content_sha256,
                    channels, related_products, related_technologies, internal_checks, analyzed_at, created_at, updated_at
                ) values (?, 1, 'detail-v11', 'v11-fixture', 'PARTIAL', '입력 미완료', '시장 데이터 미적재', ?, ?,
                    '[]'::jsonb, '[]'::jsonb, '[]'::jsonb, '{}'::jsonb, ?, ?, ?) returning id
                """, Long.class, block.getId(), bundle, content, Timestamp.from(Instant.now()), Timestamp.from(Instant.now()), Timestamp.from(Instant.now()));
        assertThat(jdbcTemplate.queryForObject(
                "select verify_block_detail_snapshot_input_bundle(?, ?, ?)", Long.class, block.getId(), bundle, content))
                .isEqualTo(snapshotId);
        assertThatThrownBy(() -> jdbcTemplate.queryForObject(
                "select verify_block_detail_snapshot_input_bundle(?, ?, ?)", Long.class, block.getId(), bundle, "c".repeat(64)))
                .isInstanceOf(UncategorizedSQLException.class);
    }

    @Test
    @Transactional
    @DisplayName("고객 근거는 12종 출처를 5개 그룹으로 매핑하고 THIRD_PARTY canonical 근거만 센다")
    void aggregatesCustomerEvidenceSources() throws Exception {
        Block block = saveBlock("고객 근거 출처 집계 블록");
        long snapshotId = insertSnapshot(block.getId(), 1, "READY", "70.67", null);
        insertAxes(snapshotId);
        String[] types = {
                "COMMUNITY_POST", "QA_POST", "BLOG_POST",
                "BLOG_REVIEW", "MARKETPLACE_REVIEW", "VIDEO_REVIEW",
                "NEWS_ARTICLE", "OFFICIAL_PRODUCT",
                "RESEARCH_PAPER", "CODE_REPOSITORY", "PATENT", "MARKET_REPORT"
        };
        for (int index = 0; index < types.length; index++) {
            insertClassifiedEvidence(snapshotId, index + 1, types[index], "THIRD_PARTY", "canonical-" + index);
        }
        insertClassifiedEvidence(snapshotId, 13, "COMMUNITY_POST", "THIRD_PARTY", "canonical-0");
        insertClassifiedEvidence(snapshotId, 14, "OFFICIAL_PRODUCT", "INTERESTED", "interested-official");
        insertClassifiedEvidence(snapshotId, 15, "NEWS_ARTICLE", "DISCOVERY", "discovery-news");
        jdbcTemplate.queryForObject("select assert_block_customer_evidence_classification_complete()", Object.class);

        mockMvc.perform(get("/api/blocks/{blockId}", block.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.customerEvidence.sourceCounts.length()").value(5))
                .andExpect(jsonPath("$.data.customerEvidence.sourceCounts[0].displayGroup").value("COMMUNITY"))
                .andExpect(jsonPath("$.data.customerEvidence.sourceCounts[0].label").value("커뮤니티"))
                .andExpect(jsonPath("$.data.customerEvidence.sourceCounts[0].count").value(3))
                .andExpect(jsonPath("$.data.customerEvidence.sourceCounts[1].count").value(3))
                .andExpect(jsonPath("$.data.customerEvidence.sourceCounts[2].count").value(2))
                .andExpect(jsonPath("$.data.customerEvidence.sourceCounts[3].count").value(3))
                .andExpect(jsonPath("$.data.customerEvidence.sourceCounts[4].count").value(1))
                .andExpect(jsonPath("$.data.customerEvidence.totalEvidenceCount").value(12))
                .andExpect(jsonPath("$.data.customerEvidence.evidence[0].sourceType").value("COMMUNITY_POST"))
                .andExpect(jsonPath("$.data.customerEvidence.evidence[0].displayGroup").value("COMMUNITY"))
                .andExpect(jsonPath("$.data.customerEvidence.evidence[8].displayGroup").value("TECHNICAL"))
                .andExpect(jsonPath("$.data.customerEvidence.evidence[11].displayGroup").value("MARKET"));
    }

    @Test
    @Transactional
    @DisplayName("알 수 없는 고객 근거 출처 유형을 거부한다")
    void rejectsUnknownCustomerEvidenceSourceType() {
        Block block = saveBlock("고객 근거 분류 제약 블록");
        long snapshotId = insertSnapshot(block.getId(), 1, "READY", "70.67", null);

        assertThatThrownBy(() -> insertClassifiedEvidence(
                snapshotId, 1, "UNKNOWN_SOURCE", "THIRD_PARTY", "unknown"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @Transactional
    @DisplayName("같은 canonical 고객 근거의 서로 다른 유형을 거부한다")
    void rejectsConflictingCanonicalCustomerEvidenceSourceTypes() {
        Block block = saveBlock("고객 근거 canonical 분류 제약 블록");
        long snapshotId = insertSnapshot(block.getId(), 1, "READY", "70.67", null);

        insertClassifiedEvidence(snapshotId, 2, "BLOG_POST", "THIRD_PARTY", "same-document");
        insertClassifiedEvidence(snapshotId, 3, "BLOG_REVIEW", "THIRD_PARTY", "same-document");
        assertThatThrownBy(() -> jdbcTemplate.queryForObject(
                "select assert_block_customer_evidence_classification_complete()", Object.class))
                .isInstanceOf(UncategorizedSQLException.class);
    }

    private void insertV11Observation(long snapshotId, String observationId, String role, Integer slot, String kind, String name) {
        insertV11Observation(snapshotId, observationId, role, slot, kind, name, true);
    }

    private void insertV11Observation(long snapshotId, String observationId, String role, Integer slot, String kind, String name, boolean capabilityMatch) {
        jdbcTemplate.update(
                """
                insert into block_lg_opportunity_observation (
                    snapshot_id, observation_id, capability_taxonomy, company, subject_kind, name,
                    observation_status, capability_match, url, retrieved_at, document_sha256,
                    review_version, quote, source_role, competitor_slot
                ) values (?, ?, 'cleaning', ?, ?, ?, 'CONFIRMED', ?, 'https://example.com/' || ?, ?, ?, 'v1', '원문 인용', ?, ?)
                """,
                snapshotId, observationId, role.equals("LG") ? "LG" : "경쟁사", kind, name, capabilityMatch,
                observationId, Timestamp.from(Instant.now()), "d".repeat(64), role, slot);
    }

    private void insertV11UnknownObservation(long snapshotId, String observationId, String role, Integer slot, String kind, String name) {
        jdbcTemplate.update(
                """
                insert into block_lg_opportunity_observation (
                    snapshot_id, observation_id, capability_taxonomy, company, subject_kind, name,
                    observation_status, capability_match, url, retrieved_at, document_sha256,
                    review_version, quote, source_role, competitor_slot
                ) values (?, ?, 'cleaning', ?, ?, ?, 'UNKNOWN', null, 'https://example.com/' || ?, ?, null, 'v1', null, ?, ?)
                """,
                snapshotId, observationId, role.equals("LG") ? "LG" : "경쟁사", kind, name, observationId,
                Timestamp.from(Instant.now()), role, slot);
    }

    @Test
    @Transactional
    @DisplayName("같은 스냅샷의 자식 표시 순서 중복을 DB가 거부한다")
    void rejectsDuplicateChildDisplayOrder() {
        Block block = saveBlock("자식 멱등 적재 검증 블록");
        long snapshotId = insertSnapshot(block.getId(), 1, "READY", "70.67", null);

        insertAxis(snapshotId, 1, "PAIN");
        assertThatThrownBy(() -> insertAxis(snapshotId, 1, "ATTENTION"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @Transactional
    @DisplayName("상세 JSON 목록에 객체를 저장하면 DB가 거부한다")
    void rejectsInvalidDetailJsonShape() {
        Block block = saveBlock("JSON 형태 검증 블록");

        assertThatThrownBy(() -> insertMinimalPartialSnapshot(
                block.getId(), "{}", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @Transactional
    @DisplayName("상세 점수가 0에서 100 범위를 벗어나면 DB가 거부한다")
    void rejectsOutOfRangeDetailScore() {
        Block block = saveBlock("점수 범위 검증 블록");

        assertThatThrownBy(() -> insertMinimalPartialSnapshot(
                block.getId(), "[]", new BigDecimal("100.01")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @Transactional
    @DisplayName("존재하지 않는 Block의 상세 스냅샷은 FK가 거부한다")
    void rejectsUnknownSnapshotBlock() {
        assertThatThrownBy(() -> insertMinimalPartialSnapshot(
                999_999_999L, "[]", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("OpenAPI에 신규 단일 상세 응답 예시를 노출한다")
    void exposesNewDetailExampleInOpenApi() throws Exception {
        String body = mockMvc.perform(get("/v3/api-docs")
                        .header("X-Forwarded-Proto", "https")
                        .header("X-Forwarded-Host", "palgam.kr"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(body)
                .contains("\"url\":\"https://palgam.kr\"")
                .contains("READY 상세")
                .contains("businessType")
                .contains("LIVING_SOLUTION")
                .contains("customerEvidence")
                .contains("lgOpportunity");
    }

    @Test
    @Transactional
    @DisplayName("프로토타입 fixture는 비교 가능 14개와 NOT_COMPARABLE 3개다")
    void preservesPrototypeSeedStatusDistribution() {
        for (int index = 1; index <= 17; index++) {
            Block block = saveBlock("프로토타입 시드 " + index);
            boolean comparable = index <= 14;
            long snapshotId = insertSnapshot(
                    block.getId(),
                    1,
                    comparable ? "READY" : "NOT_COMPARABLE",
                    comparable ? "70.67" : null,
                    comparable ? null : "경쟁 비교 근거 부족");
            insertAxes(snapshotId);
        }

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from block_detail_snapshot where dataset_version = 'prototype-17-v1' and status = 'READY'",
                Integer.class)).isEqualTo(14);
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from block_detail_snapshot where dataset_version = 'prototype-17-v1' and status = 'NOT_COMPARABLE'",
                Integer.class)).isEqualTo(3);
        jdbcTemplate.queryForObject("select assert_block_detail_snapshot_complete()", Object.class);
    }

    @Test
    @Transactional
    @DisplayName("저장된 산식 입력과 E5·M·F·O·Overall이 합의된 계산식과 일치한다")
    void storedScoresMatchFormula() {
        Block block = saveBlock("산식 검증 스냅샷");
        long snapshotId = insertSnapshot(block.getId(), 1, "READY", "70.67", null);
        insertAxes(snapshotId);

        var values = jdbcTemplate.queryForMap(
                """
                select customer_evidence_score, market_score, market_size_relative_score,
                       recent_growth_relative_score, forecast_growth_relative_score,
                       fit_score, competition_gap_score, lg_opportunity_score, overall_score
                from block_detail_snapshot where id = ?
                """,
                snapshotId);

        BigDecimal e5 = decimal(values, "customer_evidence_score");
        BigDecimal market = decimal(values, "market_size_relative_score").multiply(new BigDecimal("0.50"))
                .add(decimal(values, "recent_growth_relative_score").multiply(new BigDecimal("0.25")))
                .add(decimal(values, "forecast_growth_relative_score").multiply(new BigDecimal("0.25")));
        BigDecimal fit = new BigDecimal("80").add(new BigDecimal("70")).add(new BigDecimal("65"))
                .divide(new BigDecimal("3"), 6, RoundingMode.HALF_UP);
        BigDecimal opportunity = fit.multiply(decimal(values, "competition_gap_score"))
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        BigDecimal overall = e5.add(market).add(opportunity)
                .divide(new BigDecimal("3"), 2, RoundingMode.HALF_UP);

        assertThat(decimal(values, "market_score")).isEqualByComparingTo(market);
        assertThat(decimal(values, "fit_score")).isEqualByComparingTo(fit);
        assertThat(decimal(values, "lg_opportunity_score")).isEqualByComparingTo(opportunity);
        assertThat(decimal(values, "overall_score")).isEqualByComparingTo(overall);
    }

    @Test
    @Transactional
    @DisplayName("상세 응답은 상세 스냅샷 유무와 무관하게 로그인 사용자의 북마크 여부를 반환한다")
    void returnsBookmarkedForLoginUser() throws Exception {
        Block withoutSnapshot = saveBlock("북마크한 상세 없는 블록");
        Block withSnapshot = saveBlock("북마크한 상세 있는 블록");
        insertSnapshot(withSnapshot.getId(), 1, "READY", "70.67", null);
        User user = userRepository.findById(userId).orElseThrow();
        bookmarkRepository.save(new Bookmark(user, withoutSnapshot));
        bookmarkRepository.save(new Bookmark(user, withSnapshot));

        mockMvc.perform(get("/api/blocks/{blockId}", withoutSnapshot.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.overall.status").value("PENDING"))
                .andExpect(jsonPath("$.data.bookmarked").value(true));

        mockMvc.perform(get("/api/blocks/{blockId}", withSnapshot.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookmarked").value(true));
    }

    @Test
    @Transactional
    @DisplayName("다른 사용자의 북마크는 상세의 bookmarked에 반영되지 않는다")
    void doesNotReflectOtherUsersBookmark() throws Exception {
        Block block = saveBlock("다른 사용자가 북마크한 블록");
        User otherUser = userRepository.save(new User(
                "block-detail-other-" + System.nanoTime(),
                "다른 사용자",
                null,
                BusinessDivision.LIVING_SOLUTION,
                "hash"));
        bookmarkRepository.save(new Bookmark(otherUser, block));

        mockMvc.perform(get("/api/blocks/{blockId}", block.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookmarked").value(false));
    }

    private Block saveBlock(String title) {
        return blockRepository.save(new Block(
                title,
                "상세 조회 fixture",
                BusinessDivision.LIVING_SOLUTION,
                JsonNodeFactory.instance.arrayNode().add("로봇").add("신발")));
    }

    private void insertMinimalPartialSnapshot(Long blockId, String channelsJson, BigDecimal customerScore) {
        jdbcTemplate.update(
                """
                insert into block_detail_snapshot (
                    block_id, version, formula_version, dataset_version, status, status_reason,
                    customer_evidence_score, historical_cagr_note,
                    channels, related_products, related_technologies, internal_checks,
                    analyzed_at, created_at, updated_at
                ) values (
                    ?, 1, 'detail-v1', 'constraint-fixture-v1', 'PARTIAL', '입력 미완료',
                    ?, '시장 데이터 미적재', cast(? as jsonb), '[]'::jsonb, '[]'::jsonb, '{}'::jsonb,
                    ?, ?, ?
                )
                """,
                blockId,
                customerScore,
                channelsJson,
                Timestamp.from(Instant.parse("2026-09-18T00:00:00Z")),
                Timestamp.from(Instant.parse("2026-09-18T00:00:00Z")),
                Timestamp.from(Instant.parse("2026-09-18T00:00:00Z")));
    }

    private void applyMarketResearchContract(long snapshotId, String scopeType, String researchStatus) {
        jdbcTemplate.update(
                """
                update block_detail_snapshot set
                    market_taxonomy = '가정용 서비스 로봇 > 로봇청소기',
                    market_mapping_level = 'product_family',
                    market_mapping_rationale = '시드 제품과 같은 제품군 또는 상위 제품군 시장을 명시적으로 매핑했다.',
                    market_scope_type = ?,
                    market_research_status = ?,
                    market_research_status_reason = case when ? = 'PARTIAL' then '이전 시장 규모 출처가 1건뿐임' else null end,
                    market_geography = '글로벌',
                    market_currency = 'USD',
                    market_base_year = 2025,
                    previous_size_year = 2022,
                    previous_size_value = 100.00,
                    previous_size_unit = 'USD_MILLION',
                    previous_size_missing_reason = null,
                    current_size_missing_reason = null,
                    recent_growth_missing_reason = null,
                    forecast_cagr_missing_reason = null
                where id = ?
                """,
                scopeType,
                researchStatus,
                researchStatus,
                snapshotId);
    }

    private long insertSnapshot(Long blockId, int version, String status, String overallScore, String reason) {
        return jdbcTemplate.queryForObject(
                """
                insert into block_detail_snapshot (
                    block_id, version, formula_version, dataset_version, status, status_reason,
                    overall_score, overall_summary, customer_evidence_score, market_score,
                    market_size_relative_score, recent_growth_relative_score, forecast_growth_relative_score,
                    fit_score, competition_gap_score, lg_opportunity_score,
                    technology_fit_score, customer_channel_fit_score, portfolio_fit_score,
                    market_name, market_scope, current_size_year, current_size_value, current_size_unit,
                    historical_cagr, historical_cagr_note, recent_growth, recent_growth_period, forecast_cagr,
                    market_source_name, market_source_url, judgment, business, customer_task,
                    product_gap, competitor_activity, channels, related_products, related_technologies,
                    internal_checks, analyzed_at, created_at, updated_at
                ) values (
                    ?, ?, 'detail-v1', 'prototype-17-v1', ?, ?, cast(? as numeric), '종합 판단',
                    70.00, 77.50, 80.000000, 70.000000, 80.000000, 71.666667,
                    case when ? = 'NOT_COMPARABLE' then null else 90.00 end,
                    case when ? = 'NOT_COMPARABLE' then null else 64.50 end,
                    80.00, 70.00, 65.00, '신발 관리 시장', '글로벌', 2025, 123.45, 'USD_MILLION',
                    null, '비교 가능한 과거 데이터 없음', 8.4, '2024-2025', 10.2,
                    '시장 보고서', 'https://example.com/market', '시장 진입 검토', '생활가전', '신발 관리',
                    '전용 제품 없음', '경쟁 제품 출시 증가', '[\"naver_blog\"]'::jsonb,
                    '[\"스타일러\"]'::jsonb, '[\"히트펌프\"]'::jsonb,
                    case when ? = 'NOT_COMPARABLE'
                         then '{\"competitorComparison\":\"INCOMPLETE\"}'::jsonb
                         else '{\"competitorComparison\":\"COMPLETE\"}'::jsonb end,
                    ?, ?, ?
                ) returning id
                """,
                Long.class,
                blockId,
                version,
                status,
                reason,
                overallScore,
                status,
                status,
                status,
                Timestamp.from(Instant.parse("2026-09-18T00:00:00Z")),
                Timestamp.from(Instant.parse("2026-09-18T00:00:00Z")),
                Timestamp.from(Instant.parse("2026-09-18T00:00:00Z")));
    }

    private void insertAxes(long snapshotId) {
        String[] names = {"PAIN", "ATTENTION", "PRODUCT", "TECHNOLOGY", "COMMITMENT"};
        for (int index = 0; index < names.length; index++) {
            insertAxis(snapshotId, index + 1, names[index]);
        }
    }

    private void insertAxis(long snapshotId, int order, String name) {
        jdbcTemplate.update(
                """
                insert into block_customer_evidence_axis
                    (snapshot_id, display_order, name, score, reason, tone)
                values (?, ?, ?, 70.00, '반복 근거 확인', 'POSITIVE')
                """,
                snapshotId,
                order,
                name);
    }

    private void insertEvidence(long snapshotId) {
        jdbcTemplate.update(
                """
                insert into block_customer_evidence
                    (snapshot_id, display_order, title, evidence_date, summary, url)
                values (?, 1, '사용자 불편 근거', ?, '신발 건조 불편이 반복된다.', 'https://example.com/evidence')
                """,
                snapshotId,
                Date.valueOf(LocalDate.of(2026, 9, 1)));
    }

    private void insertClassifiedEvidence(
            long snapshotId,
            int displayOrder,
            String sourceType,
            String sourceRole,
            String canonicalKey
    ) {
        jdbcTemplate.update(
                """
                insert into block_customer_evidence (
                    snapshot_id, display_order, title, evidence_date, summary, url,
                    source_type, source_role, channel, canonical_key, duplicate_of_canonical_key
                ) values (?, ?, ?, DATE '2026-09-01', '근거 요약', ?, ?, ?, 'fixture-channel', ?, null)
                """,
                snapshotId,
                displayOrder,
                sourceType + " 근거",
                "https://example.com/evidence/" + displayOrder,
                sourceType,
                sourceRole,
                canonicalKey);
    }

    private void insertSeries(long snapshotId) {
        jdbcTemplate.update(
                """
                insert into block_market_series (snapshot_id, display_order, series_year, value, unit)
                values (?, 1, 2024, 110.00, 'USD_MILLION'), (?, 2, 2025, 123.45, 'USD_MILLION')
                """,
                snapshotId,
                snapshotId);
    }

    private String bearer() {
        return "Bearer " + accessToken;
    }

    private BigDecimal decimal(java.util.Map<String, Object> values, String key) {
        return new BigDecimal(values.get(key).toString());
    }
}
